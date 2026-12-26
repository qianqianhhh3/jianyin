package com.qian.jianyin.playback

import android.content.Context
import android.os.SystemClock
import android.util.Log
import com.qian.jianyin.CacheManager
import com.qian.jianyin.Song
import com.qian.jianyin.SongSource
import com.qian.jianyin.bili.BiliApi
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import okhttp3.OkHttpClient
import okhttp3.Request
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import kotlin.math.abs

/**
 * 全屏播放器「音频波形图」样式的数据源。
 *
 * 尽量拿到整首歌的真实波形：
 *  - 本地文件 / 已缓存音频：MediaCodec 离线解码；
 *  - 未缓存网络歌曲：后台下载到临时文件后解码，解码完立即删临时音频，只留下波形缓存；
 *  - 下载/解码失败时，播放器音频管线里的 WaveformAudioProcessor 边播边采 PCM 兜底。
 *
 * 进度条只读 [state]，31 个桶的值为归一化 RMS 振幅，-1 表示该时间段还没采到。
 */
object WaveformStore {
    data class Snapshot(
        val key: String = "",
        val bars: FloatArray? = null,
        val complete: Boolean = false,
        val durationMs: Long = 0L
    )

    private const val FORMAT_VERSION = "v2"
    private const val SNAPSHOT_INTERVAL_MS = 80L
    private const val WAVEFORM_DIR = "waveform_v2"
    private const val MAX_WAVEFORM_DOWNLOAD_BYTES = 256L * 1024L * 1024L
    private const val DOWNLOAD_USER_AGENT =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"
    private const val DOWNLOAD_REFERER = "https://www.bilibili.com"

    private val _state = MutableStateFlow(Snapshot())
    val state: StateFlow<Snapshot> = _state.asStateFlow()

    private val lock = Any()
    private val loadMutex = Mutex()
    private val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val fullBarsInMemory = ConcurrentHashMap<String, FloatArray>()
    private val loadingKeys = ConcurrentHashMap.newKeySet<String>()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var appContext: Context? = null
    private var sessionKey = ""
    private var durationMs = 0L
    private var anchorMs = 0L
    private var cursorUs = 0.0
    private var cells = WaveformCells()
    /** 已经拿到的整曲波形（离线解码或本次会话采齐），存在时优先展示。 */
    private var fullBars: FloatArray? = null
    private var sessionCompleteSaved = false
    private var lastSnapshotAtMs = 0L

    /** 歌曲的稳定身份，不能使用会过期的播放地址。 */
    fun stableKey(song: Song): String {
        val identity = when {
            song.isLocal || song.source == SongSource.LOCAL -> song.url
            song.bvid.isNotBlank() || song.isBiliVideo ->
                "${song.bvid.ifBlank { song.id }}#${song.cid}"
            else -> song.id.ifBlank { song.url }
        }
        return "${song.source.name}:$identity"
    }

    /**
     * 切歌时调用：开始一个新会话。
     * 播放器在 prepare 期间会 flush 音频管线，所以锚点从 0 开始即可。
     */
    fun onSongChanged(context: Context?, key: String) {
        synchronized(lock) {
            if (context != null) appContext = context.applicationContext
            if (sessionKey == key) {
                // 同曲重播 / 换源后保留已采到的波形，只把时间轴挪回开头
                anchorMs = 0L
                cursorUs = 0.0
            } else {
                resetSessionLocked(key, anchor = 0L)
            }
        }
    }

    /**
     * 全屏播放器绑定当前歌曲。只在当前会话不是这首歌时重置，
     * 用于恢复上次播放状态——此时可能还没经过 startPlaying。
     */
    fun bindSong(key: String, positionMs: Long, durationMs: Long) {
        synchronized(lock) {
            if (sessionKey != key) {
                resetSessionLocked(key, anchor = positionMs.coerceAtLeast(0L))
            }
            if (durationMs > 0L && this.durationMs != durationMs) {
                this.durationMs = durationMs
                emitSnapshotLocked()
            }
        }
    }

    /** 播放器准备好后拿到真实总时长，把已有时间格子映射到进度条分桶。 */
    fun onDurationChanged(durationMs: Long) {
        if (durationMs <= 0L) return
        synchronized(lock) {
            if (sessionKey.isEmpty() || this.durationMs == durationMs) return
            this.durationMs = durationMs
            emitSnapshotLocked()
        }
    }

    /**
     * seek / 重播等位置跳转时更新音频时间轴锚点。
     */
    fun onPositionDiscontinuity(positionMs: Long) {
        synchronized(lock) {
            if (sessionKey.isEmpty()) return
            anchorMs = positionMs.coerceAtLeast(0L)
            cursorUs = 0.0
        }
    }

    /** 音频处理器在 seek 或重新配置时被 flush，后面的 PCM 从锚点重新计时。 */
    fun onAudioFlush() {
        synchronized(lock) {
            cursorUs = 0.0
        }
    }

    /** 音频管线里的 PCM 回调；只读 buffer 副本。 */
    fun onPcm(buffer: java.nio.ByteBuffer, sampleRate: Int, channelCount: Int, encoding: Int) {
        synchronized(lock) {
            if (sessionKey.isEmpty() || fullBars != null) return
            if (sampleRate <= 0 || channelCount <= 0) return

            val frames = accumulatePcm(
                buffer = buffer,
                sampleRate = sampleRate,
                channelCount = channelCount,
                encoding = encoding,
                cells = cells,
                startTimeUs = anchorMs * 1000.0 + cursorUs
            )
            if (frames <= 0L) return
            cursorUs += frames * 1_000_000.0 / sampleRate

            val now = SystemClock.elapsedRealtime()
            if (now - lastSnapshotAtMs >= SNAPSHOT_INTERVAL_MS) {
                lastSnapshotAtMs = now
                emitSnapshotLocked()
            }
        }
    }

    /**
     * 非挂起的后台准备入口：下载/解码不跟随全屏播放器或样式的生命周期取消，
     * 离开页面后也会把整首歌的波形解出来并缓存，下次直接用。
     */
    fun requestFullWaveform(context: Context, song: Song) {
        val key = stableKey(song)
        if (fullBarsInMemory.containsKey(key)) return
        val current = _state.value
        if (current.key == key && current.complete && current.bars != null) return
        if (!loadingKeys.add(key)) return

        ioScope.launch {
            try {
                ensureFullWaveform(context.applicationContext, song)
            } catch (t: Throwable) {
                Log.w("WaveformStore", "后台准备波形失败: ${song.name}", t)
            } finally {
                loadingKeys.remove(key)
            }
        }
    }

    /**
     * 当前歌曲的完整波形加载入口，只有 AUDIO 样式展示时才会调用。
     * 顺序：内存缓存 → 磁盘缓存 → 本地/已缓存音频离线解码。
     * 在线流解码不了时直接返回，播放器实时采集会继续补波形。
     */
    suspend fun ensureFullWaveform(context: Context, song: Song) {
        val key = stableKey(song)
        val app = context.applicationContext
        synchronized(lock) { appContext = app }

        fullBarsInMemory[key]?.let { cached ->
            publishFull(key, cached)
            return
        }
        val current = _state.value
        if (current.key == key && current.complete && current.bars != null) {
            fullBarsInMemory[key] = current.bars.copyOf()
            return
        }

        loadMutex.withLock {
            fullBarsInMemory[key]?.let { cached ->
                publishFull(key, cached)
                return
            }

            val knownDuration = synchronized(lock) {
                if (sessionKey == key) durationMs else 0L
            }
            val fromDisk = withContext(Dispatchers.IO) {
                readBarsFile(app, key, knownDuration)
            }
            if (fromDisk != null) {
                fullBarsInMemory[key] = fromDisk.copyOf()
                publishFull(key, fromDisk)
                return
            }

            val localPath = withContext(Dispatchers.IO) {
                resolveLocalAudioPath(app, song)
            }
            // 未缓存的网络歌曲下载整首音频做一次离线分析，否则跳进度后中间那段永远是空的。
            // 临时音频文件解码完即删，只保留 31 个桶的波形缓存。
            var tempAudio: File? = null
            try {
                val downloaded = if (localPath == null) {
                    downloadAudioToTemp(app, song, key)?.also { tempAudio = it }
                } else {
                    null
                }
                val sourcePath = localPath ?: downloaded?.absolutePath ?: return
                val decoded = WaveformDecoder.decode(app, sourcePath)
                    ?: return
                withContext(Dispatchers.IO) {
                    runCatching {
                        writeBarsFile(app, key, decoded.durationMs, decoded.bars)
                    }.onFailure {
                        Log.w("WaveformStore", "写入波形缓存失败: ${song.name}", it)
                    }
                }
                fullBarsInMemory[key] = decoded.bars.copyOf()
                publishFull(key, decoded.bars)
            } finally {
                tempAudio?.delete()
            }
        }
    }

    private fun resolveLocalAudioPath(context: Context, song: Song): String? {
        if (song.isLocal || song.source == SongSource.LOCAL) {
            return song.url.takeIf { it.isNotBlank() }
        }
        val check = CacheManager.inspectAudioCacheBlocking(context, song)
        check.usablePath ?: check.fallbackPath?.let { return it }
        val url = song.url
        return url.takeIf {
            it.startsWith("file://") || it.startsWith("content://") || it.startsWith("/")
        }
    }

    /**
     * 为波形分析下载整首网络音频到临时文件。
     * 与播放器使用同一套 UA / Referer，B 站音频额外带上登录 Cookie；
     * 协程取消时立刻 cancel OkHttp 请求并删掉半截文件。
     */
    private suspend fun downloadAudioToTemp(context: Context, song: Song, key: String): File? {
        val url = song.url
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null
        val requestBuilder = Request.Builder()
            .url(url)
            .header("User-Agent", DOWNLOAD_USER_AGENT)
            .header("Referer", DOWNLOAD_REFERER)
        if (song.bvid.isNotBlank() || song.isBiliVideo || song.source == SongSource.BILI) {
            val cookies = runCatching { BiliApi.getInstance(context).getCookies() }.getOrNull()
            if (!cookies.isNullOrEmpty()) {
                requestBuilder.header(
                    "Cookie",
                    cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
                )
            }
        }
        val request = requestBuilder.build()

        return withContext(Dispatchers.IO) {
            val file = File(context.cacheDir, "waveform_src_${sha1(key)}.tmp")
            file.delete()
            val call = httpClient.newCall(request)
            val job = currentCoroutineContext()[Job]
            val cancelHandle = job?.invokeOnCompletion { cause ->
                if (cause != null) call.cancel()
            }
            var completed = false
            try {
                call.execute().use { response ->
                    if (!response.isSuccessful) return@withContext null
                    val body = response.body ?: return@withContext null
                    val declaredSize = body.contentLength()
                    if (declaredSize > MAX_WAVEFORM_DOWNLOAD_BYTES) {
                        Log.w("WaveformStore", "音频过大，跳过波形分析: ${song.name}")
                        return@withContext null
                    }
                    body.byteStream().use { input ->
                        file.outputStream().buffered().use { output ->
                            val buffer = ByteArray(64 * 1024)
                            var total = 0L
                            while (true) {
                                currentCoroutineContext().ensureActive()
                                val read = input.read(buffer)
                                if (read < 0) break
                                total += read
                                if (total > MAX_WAVEFORM_DOWNLOAD_BYTES) {
                                    Log.w("WaveformStore", "音频过大，跳过波形分析: ${song.name}")
                                    return@withContext null
                                }
                                output.write(buffer, 0, read)
                            }
                            if (declaredSize > 0L && total != declaredSize) {
                                Log.w("WaveformStore", "波形音频下载不完整: ${song.name}")
                                return@withContext null
                            }
                        }
                    }
                }
                completed = true
                file
            } catch (e: CancellationException) {
                throw e
            } catch (t: Throwable) {
                Log.w("WaveformStore", "下载音频用于波形分析失败: ${song.name}", t)
                null
            } finally {
                cancelHandle?.dispose()
                if (!completed) file.delete()
            }
        }
    }

    private fun resetSessionLocked(key: String, anchor: Long) {
        sessionKey = key
        durationMs = 0L
        anchorMs = anchor.coerceAtLeast(0L)
        cursorUs = 0.0
        cells = WaveformCells()
        fullBars = fullBarsInMemory[key]?.copyOf()
        sessionCompleteSaved = fullBars != null
        lastSnapshotAtMs = 0L
        val bars = fullBars
        _state.value = Snapshot(
            key = key,
            bars = bars?.copyOf(),
            complete = bars != null,
            durationMs = 0L
        )
    }

    private fun publishFull(key: String, bars: FloatArray) {
        fullBarsInMemory[key] = bars.copyOf()
        synchronized(lock) {
            if (sessionKey != key) return
            fullBars = bars.copyOf()
            sessionCompleteSaved = true
            _state.value = Snapshot(key, bars.copyOf(), complete = true, durationMs = durationMs)
        }
    }

    private fun emitSnapshotLocked() {
        if (sessionKey.isEmpty()) return

        val completeBars = fullBars
        if (completeBars != null) {
            _state.value = Snapshot(sessionKey, completeBars.copyOf(), true, durationMs)
            return
        }
        if (durationMs <= 0L) {
            _state.value = Snapshot(sessionKey, null, false, 0L)
            return
        }

        val bars = barsFromCells(cells, durationMs, WAVEFORM_BUCKETS)
        val knownBars = bars.count { it >= 0f }
        if (knownBars == 0) {
            _state.value = Snapshot(sessionKey, null, false, durationMs)
            return
        }

        val complete = knownBars == bars.size
        if (complete) {
            fullBars = bars.copyOf()
            fullBarsInMemory[sessionKey] = bars.copyOf()
            if (!sessionCompleteSaved) {
                sessionCompleteSaved = true
                val context = appContext
                val key = sessionKey
                val duration = durationMs
                val copy = bars.copyOf()
                if (context != null) {
                    ioScope.launch {
                        runCatching {
                            writeBarsFile(context, key, duration, copy)
                        }.onFailure {
                            Log.w("WaveformStore", "写入实时采集波形失败: $key", it)
                        }
                    }
                }
            }
        }
        _state.value = Snapshot(sessionKey, bars, complete, durationMs)
    }

    private fun barsFile(context: Context, key: String): File {
        val dir = File(context.filesDir, WAVEFORM_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${sha1(key)}.txt")
    }

    private fun writeBarsFile(context: Context, key: String, durationMs: Long, bars: FloatArray) {
        val target = barsFile(context, key)
        val temp = File(target.parentFile, "${target.name}.tmp")
        try {
            temp.writeText(
                buildString {
                    append(FORMAT_VERSION)
                    append('\n')
                    append(durationMs)
                    append('\n')
                    bars.joinTo(this, ",")
                }
            )
            if (target.exists() && !target.delete()) {
                // 覆盖不了就留给下一轮读取时忽略旧文件，避免展陈混合内容
            }
            if (!temp.renameTo(target)) {
                temp.copyTo(target, overwrite = true)
                temp.delete()
            }
        } catch (t: Throwable) {
            temp.delete()
            throw t
        }
    }

    private fun readBarsFile(
        context: Context,
        key: String,
        expectedDurationMs: Long
    ): FloatArray? {
        val file = barsFile(context, key)
        if (!file.isFile) return null
        return try {
            val lines = file.readLines()
            if (lines.size < 3 || lines[0].trim() != FORMAT_VERSION) return null
            val savedDuration = lines[1].trim().toLongOrNull() ?: return null
            if (expectedDurationMs > 0L && savedDuration > 0L) {
                val tolerance = maxOf(3_000L, (expectedDurationMs * 0.05).toLong())
                if (abs(savedDuration - expectedDurationMs) > tolerance) return null
            }
            val parts = lines[2].trim().split(',')
            if (parts.size != WAVEFORM_BUCKETS) return null
            val bars = FloatArray(WAVEFORM_BUCKETS)
            for (i in parts.indices) {
                val value = parts[i].trim().toFloatOrNull() ?: return null
                if (value.isNaN() || value.isInfinite() || value < -1f || value > 1f) return null
                bars[i] = value
            }
            bars
        } catch (t: Throwable) {
            Log.w("WaveformStore", "读取波形缓存失败: $key", t)
            null
        }
    }

    private fun sha1(text: String): String {
        val digest = MessageDigest.getInstance("SHA-1").digest(text.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }
    }
}
