package com.qian.jianyin

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.os.Environment
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.nio.ByteBuffer
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties
import java.util.concurrent.ConcurrentHashMap
import java.util.zip.CRC32
import com.qian.jianyin.bili.BiliApi

/**
 * 缓存管理类
 * 负责歌曲播放时的自动缓存（保存mp3、封面、歌词到应用私有目录）
 */
object CacheManager {
    private val client = OkHttpClient()

    private const val AUDIO_META_SUFFIX = ".meta"
    private const val AUDIO_META_VERSION = 1
    private const val MIN_AUDIO_BYTES = 512L

    private data class AudioMeta(
        val version: Int,
        val quality: String?,
        val size: Long,
        val crc32: Long
    )

    private data class ValidatedAudio(
        val length: Long,
        val lastModified: Long,
        val valid: Boolean,
        val quality: String?
    )

    private data class AudioProbe(
        val valid: Boolean,
        val mime: String? = null,
        val bitrate: Long? = null
    )

    data class AudioCacheCheck(
        val exists: Boolean,
        val valid: Boolean,
        val usablePath: String?,
        val fallbackPath: String?,
        val quality: String?,
        val needsRebuild: Boolean,
        val qualityUpgradeNeeded: Boolean,
        val reason: String
    )

    private val validationCache = ConcurrentHashMap<String, ValidatedAudio>()
    private val cacheLocks = ConcurrentHashMap<String, Mutex>()

    /** 私有缓存目录名（位于 filesDir 下，卸载应用时一并清除） */
    private const val PRIVATE_CACHE_DIR = "cache"

    /** 旧版缓存目录（公共下载目录，仅用于一次性迁移） */
    private const val LEGACY_CACHE_DIR = "jianyin/cache"

    @Volatile
    private var legacyMigrationDone = false

    /**
     * 获取缓存目录（应用私有目录，不再写入公共下载目录）
     */
    fun getCacheDirectory(context: Context): File {
        val cacheDir = File(context.filesDir, PRIVATE_CACHE_DIR)
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        return cacheDir
    }

    /**
     * 将旧版公共下载目录中的缓存迁移到私有目录
     * 仅在进程内首次调用时执行一次，失败时静默保留旧缓存
     */
    suspend fun migrateLegacyCache(context: Context) = withContext(Dispatchers.IO) {
        if (legacyMigrationDone) return@withContext
        legacyMigrationDone = true

        try {
            val legacyDir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                LEGACY_CACHE_DIR
            )
            if (!legacyDir.isDirectory) return@withContext

            val targetDir = getCacheDirectory(context)
            val legacyFiles = legacyDir.listFiles() ?: return@withContext

            var moved = 0
            for (src in legacyFiles) {
                if (!src.isFile) continue
                val dst = File(targetDir, src.name)
                if (dst.exists()) {
                    src.delete()
                    continue
                }
                try {
                    src.copyTo(dst, overwrite = false)
                    if (dst.length() == src.length()) {
                        src.delete()
                        moved++
                    } else {
                        dst.delete()
                    }
                } catch (e: Exception) {
                    Log.w("CacheManager", "迁移缓存失败: ${src.name}: ${e.message}")
                }
            }

            if (legacyDir.listFiles()?.isEmpty() == true) {
                legacyDir.delete()
            }
            if (moved > 0) {
                Log.d("CacheManager", "已迁移 $moved 个旧缓存文件到私有目录")
            }
            validationCache.clear()
        } catch (e: Exception) {
            Log.w("CacheManager", "迁移旧缓存目录失败: ${e.message}")
        }
    }

    /**
     * 获取缓存文件名（不含扩展名）
     * 格式：歌曲名-歌手
     */
    private fun getCacheFileName(song: Song): String {
        return "${sanitizeFileName(song.name)}-${sanitizeFileName(song.artist)}"
    }

    private fun lockFor(fileName: String): Mutex {
        return cacheLocks.computeIfAbsent(fileName) { Mutex() }
    }

    private fun validationRecordFor(file: File): ValidatedAudio? {
        return validationCache[file.absolutePath]?.takeIf {
            it.length == file.length() && it.lastModified == file.lastModified()
        }
    }

    /**
     * 播放前校验音频缓存：文件缺失、字节损坏或音质低于当前播放音质都返回明确的处理结果。
     */
    suspend fun inspectAudioCache(
        context: Context,
        song: Song,
        requiredQuality: String? = null,
        forceRecheck: Boolean = false
    ): AudioCacheCheck = withContext(Dispatchers.IO) {
        inspectAudioCacheInternal(context, song, requiredQuality, forceRecheck)
    }

    /**
     * 同步校验入口：调用方已完成异步预检时直接复用内存结果，避免重复读盘。
     */
    fun inspectAudioCacheBlocking(
        context: Context,
        song: Song,
        requiredQuality: String? = null
    ): AudioCacheCheck {
        return inspectAudioCacheInternal(context, song, requiredQuality, forceRecheck = false)
    }

    /**
     * 缓存文件存在且当前进程还没有校验记录时返回 true，
     * 调用方应切到 IO 线程先做 [inspectAudioCache]，避免在主线程计算校验和。
     */
    fun needsDiskValidation(context: Context, song: Song): Boolean {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val audioFile = File(cacheDir, "$fileName.mp3")
        return audioFile.isFile && validationRecordFor(audioFile) == null
    }

    private fun inspectAudioCacheInternal(
        context: Context,
        song: Song,
        requiredQuality: String?,
        forceRecheck: Boolean
    ): AudioCacheCheck {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val audioFile = File(cacheDir, "$fileName.mp3")
        if (!audioFile.isFile) {
            validationCache.remove(audioFile.absolutePath)
            return AudioCacheCheck(
                exists = false,
                valid = false,
                usablePath = null,
                fallbackPath = null,
                quality = null,
                needsRebuild = false,
                qualityUpgradeNeeded = false,
                reason = "missing"
            )
        }

        val path = audioFile.absolutePath
        val validation = (if (!forceRecheck) validationRecordFor(audioFile) else null)
            ?: validateAudioFile(audioFile, cacheDir, fileName)
        validationCache[path] = validation
        if (!validation.valid) {
            return AudioCacheCheck(
                exists = true,
                valid = false,
                usablePath = null,
                fallbackPath = null,
                quality = null,
                needsRebuild = true,
                qualityUpgradeNeeded = false,
                reason = "corrupt"
            )
        }

        val required = requiredQuality ?: if (song.source == SongSource.NETEASE) {
            DownloadSettingsStore.getPlayQuality(context)
        } else {
            null
        }
        if (isQualityBelow(validation.quality, required)) {
            return AudioCacheCheck(
                exists = true,
                valid = true,
                usablePath = null,
                fallbackPath = path,
                quality = validation.quality,
                needsRebuild = true,
                qualityUpgradeNeeded = true,
                reason = "quality:${validation.quality ?: "unknown"}<${required}"
            )
        }

        return AudioCacheCheck(
            exists = true,
            valid = true,
            usablePath = path,
            fallbackPath = path,
            quality = validation.quality,
            needsRebuild = false,
            qualityUpgradeNeeded = false,
            reason = "ok"
        )
    }

    private fun validateAudioFile(file: File, cacheDir: File, fileName: String): ValidatedAudio {
        val length = file.length()
        val lastModified = file.lastModified()
        if (length < MIN_AUDIO_BYTES) {
            return ValidatedAudio(length, lastModified, valid = false, quality = null)
        }

        val metaFile = File(cacheDir, "$fileName$AUDIO_META_SUFFIX")
        val meta = readAudioMeta(metaFile)
        if (meta != null) {
            if (meta.size != length) {
                Log.w("CacheManager", "音频缓存大小不匹配: ${file.name}, expected=${meta.size}, actual=$length")
                return ValidatedAudio(length, lastModified, valid = false, quality = null)
            }
            val actualCrc = computeCrc32(file)
            if (actualCrc != meta.crc32) {
                Log.w("CacheManager", "音频缓存校验和不匹配: ${file.name}")
                return ValidatedAudio(length, lastModified, valid = false, quality = null)
            }
            return ValidatedAudio(length, lastModified, valid = true, quality = meta.quality)
        }

        // 旧缓存没有元数据，完整扫一遍音频帧，避免半截文件被误判为有效
        val probe = probeAudioFile(file, verifyComplete = true)
        if (!probe.valid) {
            Log.w("CacheManager", "音频缓存无法解析: ${file.name}")
            return ValidatedAudio(length, lastModified, valid = false, quality = null)
        }
        val estimatedQuality = estimateQuality(probe.mime, probe.bitrate)
        runCatching {
            writeAudioMeta(
                metaFile,
                AudioMeta(
                    version = AUDIO_META_VERSION,
                    quality = estimatedQuality ?: "unknown",
                    size = length,
                    crc32 = computeCrc32(file)
                )
            )
        }.onFailure {
            Log.w("CacheManager", "补写缓存元数据失败: ${file.name}: ${it.message}")
        }
        return ValidatedAudio(length, lastModified, valid = true, quality = estimatedQuality)
    }

    private fun probeAudioFile(file: File, verifyComplete: Boolean = false): AudioProbe {
        if (!file.isFile || file.length() < MIN_AUDIO_BYTES) return AudioProbe(false)
        val extractor = MediaExtractor()
        return try {
            extractor.setDataSource(file.absolutePath)
            var audioTrack = -1
            var mime: String? = null
            var bitrate: Long? = null
            for (index in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(index)
                val trackMime = format.getString(MediaFormat.KEY_MIME).orEmpty()
                if (trackMime.startsWith("audio/")) {
                    audioTrack = index
                    mime = trackMime
                    if (format.containsKey(MediaFormat.KEY_BIT_RATE)) {
                        bitrate = format.getInteger(MediaFormat.KEY_BIT_RATE).toLong()
                    }
                    break
                }
            }
            if (audioTrack < 0) return AudioProbe(false)
            extractor.selectTrack(audioTrack)
            val buffer = ByteBuffer.allocate(64 * 1024)
            val sampleSize = extractor.readSampleData(buffer, 0)
            if (sampleSize <= 0) return AudioProbe(false)
            if (verifyComplete) {
                while (extractor.advance()) {
                    if (extractor.readSampleData(buffer, 0) < 0) return AudioProbe(false)
                }
            }
            AudioProbe(valid = true, mime = mime, bitrate = bitrate)
        } catch (e: Throwable) {
            Log.w("CacheManager", "音频缓存探测失败: ${file.name}: ${e.message}")
            AudioProbe(false)
        } finally {
            runCatching { extractor.release() }
        }
    }

    private fun estimateQuality(mime: String?, bitrate: Long?): String? {
        val lowerMime = mime?.lowercase().orEmpty()
        if (lowerMime.contains("flac") || lowerMime.contains("alac") ||
            lowerMime.contains("raw") || lowerMime.contains("dsd") || lowerMime.contains("ape")
        ) {
            return "lossless"
        }
        val b = bitrate ?: return null
        return when {
            b >= 900_000L -> "lossless"
            b >= 280_000L -> "exhigh"
            b >= 170_000L -> "higher"
            b > 0L -> "standard"
            else -> null
        }
    }

    private fun qualityRank(quality: String?): Int {
        if (quality.isNullOrBlank()) return Int.MAX_VALUE
        val index = DownloadSettingsStore.NETEASE_QUALITY_FALLBACK_ORDER.indexOf(quality.lowercase())
        return if (index >= 0) index else Int.MAX_VALUE
    }

    private fun isQualityBelow(cachedQuality: String?, requiredQuality: String?): Boolean {
        if (requiredQuality.isNullOrBlank()) return false
        val requiredRank = qualityRank(requiredQuality)
        if (requiredRank == Int.MAX_VALUE) return false
        return qualityRank(cachedQuality) > requiredRank
    }

    private fun readAudioMeta(file: File): AudioMeta? {
        if (!file.isFile) return null
        return try {
            val props = Properties()
            FileInputStream(file).use { props.load(it) }
            val version = props.getProperty("version")?.toIntOrNull() ?: return null
            if (version != AUDIO_META_VERSION) return null
            val size = props.getProperty("size")?.toLongOrNull() ?: return null
            val crc32 = props.getProperty("crc32")?.toLongOrNull() ?: return null
            AudioMeta(version, props.getProperty("quality"), size, crc32)
        } catch (e: Exception) {
            Log.w("CacheManager", "读取缓存元数据失败: ${file.name}: ${e.message}")
            null
        }
    }

    private fun writeAudioMeta(file: File, meta: AudioMeta) {
        val props = Properties()
        props.setProperty("version", meta.version.toString())
        props.setProperty("quality", meta.quality ?: "unknown")
        props.setProperty("size", meta.size.toString())
        props.setProperty("crc32", meta.crc32.toString())
        val temp = File(file.parentFile, "${file.name}.tmp")
        try {
            FileOutputStream(temp).use { props.store(it, null) }
            replaceFile(temp, file)
        } catch (e: Exception) {
            temp.delete()
            throw e
        }
    }

    private fun computeCrc32(file: File): Long {
        val crc = CRC32()
        FileInputStream(file).buffered(64 * 1024).use { input ->
            val buffer = ByteArray(64 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                crc.update(buffer, 0, read)
            }
        }
        return crc.value
    }

    private fun replaceFile(source: File, target: File) {
        target.parentFile?.mkdirs()
        try {
            Files.move(
                source.toPath(),
                target.toPath(),
                StandardCopyOption.REPLACE_EXISTING,
                StandardCopyOption.ATOMIC_MOVE
            )
        } catch (_: Exception) {
            Files.move(source.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    /**
     * 检查歌曲是否已缓存
     */
    fun isCached(context: Context, song: Song): Boolean {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val mp3File = File(cacheDir, "$fileName.mp3")
        return mp3File.exists()
    }

    /**
     * 获取缓存的mp3文件路径
     */
    fun getCachedMp3Path(context: Context, song: Song): String? {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val mp3File = File(cacheDir, "$fileName.mp3")
        return if (mp3File.exists()) mp3File.absolutePath else null
    }

    /**
     * 获取缓存的封面文件路径
     */
    fun getCachedCoverPath(context: Context, song: Song): String? {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val coverFile = File(cacheDir, "$fileName.jpg")
        return if (coverFile.exists()) coverFile.absolutePath else null
    }

    /**
     * 获取缓存的歌词文件路径
     */
    fun getCachedLrcPath(context: Context, song: Song): String? {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val lrcFile = File(cacheDir, "$fileName.lrc")
        return if (lrcFile.exists()) lrcFile.absolutePath else null
    }

    /**
     * 读取缓存的歌词内容
     */
    fun readCachedLyrics(context: Context, song: Song): String? {
        val lrcPath = getCachedLrcPath(context, song)
        if (lrcPath != null) {
            try {
                return File(lrcPath).readText()
            } catch (e: Exception) {
                Log.e("CacheManager", "读取缓存歌词失败: ${e.message}")
            }
        }
        return null
    }

    /**
     * 读取缓存的双语歌词（原文 + 翻译）
     * @return Pair(原文歌词, 翻译歌词)，任一为null表示不存在
     */
    fun readCachedLyricsBilingual(context: Context, song: Song): Pair<String?, String?> {
        val combined = readCachedLyrics(context, song) ?: return null to null
        val separator = "\n[TRANSLATED]\n"
        val idx = combined.indexOf(separator)
        return if (idx == -1) {
            combined to null
        } else {
            combined.substring(0, idx) to combined.substring(idx + separator.length)
        }
    }

    /**
     * 缓存歌曲（mp3、封面、歌词）
     * @param context 上下文
     * @param song 歌曲对象
     * @param mp3Url mp3下载URL（可为null，为null时使用song.url）
     * @param coverUrl 封面URL（可为null，为null时使用song.pic）
     * @param lrcContent 歌词内容（可为null）
     * @param progressCallback 进度回调
     * @return 缓存结果
     */
    suspend fun cacheSong(
        context: Context,
        song: Song,
        mp3Url: String? = null,
        coverUrl: String? = null,
        lrcContent: String? = null,
        progressCallback: ((Float) -> Unit)? = null,
        quality: String? = null,
        force: Boolean = false
    ): Result<String> {
        val cacheDir = getCacheDirectory(context)
        val fileName = getCacheFileName(song)
        val targetQuality = quality ?: when {
            song.source == SongSource.NETEASE -> DownloadSettingsStore.getPlayQuality(context)
            song.isBiliVideo || song.source == SongSource.BILI -> "bili"
            else -> null
        }

        return lockFor(fileName).withLock {
            try {
                if (!force) {
                    val requiredForCheck = if (song.source == SongSource.NETEASE) targetQuality else null
                    val existing = inspectAudioCacheInternal(context, song, requiredForCheck, forceRecheck = true)
                    if (existing.usablePath != null) {
                        Log.d("CacheManager", "歌曲已缓存且有效: ${song.name}")
                        return@withLock Result.success("已缓存")
                    }
                }

                val results = mutableListOf<String>()

                // 1. 缓存mp3文件：先写临时文件并校验，再原子替换，避免中断留下半截缓存
                val finalMp3Url = mp3Url ?: song.url
                if (finalMp3Url.startsWith("http://") || finalMp3Url.startsWith("https://")) {
                    val mp3File = File(cacheDir, "$fileName.mp3")
                    val metaFile = File(cacheDir, "$fileName$AUDIO_META_SUFFIX")
                    val tempMp3File = File(cacheDir, "$fileName.mp3.part")
                    tempMp3File.delete()
                    try {
                        downloadFile(finalMp3Url, tempMp3File, song.isBiliVideo, context, progressCallback)
                        if (!probeAudioFile(tempMp3File).valid) {
                            throw Exception("下载内容不是有效音频")
                        }
                        val size = tempMp3File.length()
                        val crc32 = computeCrc32(tempMp3File)
                        replaceFile(tempMp3File, mp3File)
                        try {
                            writeAudioMeta(
                                metaFile,
                                AudioMeta(
                                    version = AUDIO_META_VERSION,
                                    quality = targetQuality ?: "unknown",
                                    size = size,
                                    crc32 = crc32
                                )
                            )
                        } catch (e: Exception) {
                            // 旧元数据不能和新音频混用，删掉后下次播放会重新探测并补写
                            metaFile.delete()
                            Log.w("CacheManager", "写入缓存元数据失败: ${song.name}: ${e.message}")
                        }
                        validationCache[mp3File.absolutePath] = ValidatedAudio(
                            length = mp3File.length(),
                            lastModified = mp3File.lastModified(),
                            valid = true,
                            quality = targetQuality
                        )
                        results.add("mp3")
                    } finally {
                        if (tempMp3File.exists()) tempMp3File.delete()
                    }
                } else if (finalMp3Url.isNotBlank()) {
                    Log.w("CacheManager", "跳过非网络音频地址缓存: ${song.name}, url=$finalMp3Url")
                }

                // 2. 缓存封面文件
                val finalCoverUrl = coverUrl ?: song.pic
                if (finalCoverUrl.isNotBlank()) {
                    try {
                        val coverFile = File(cacheDir, "$fileName.jpg")
                        val tempCoverFile = File(cacheDir, "$fileName.jpg.part")
                        tempCoverFile.delete()
                        try {
                            downloadFile(finalCoverUrl, tempCoverFile, false, context, null)
                            replaceFile(tempCoverFile, coverFile)
                            results.add("封面")
                        } finally {
                            if (tempCoverFile.exists()) tempCoverFile.delete()
                        }
                    } catch (e: Exception) {
                        Log.e("CacheManager", "缓存封面失败: ${e.message}")
                    }
                }

                // 3. 缓存歌词文件
                if (lrcContent != null && lrcContent.isNotBlank()) {
                    try {
                        val lrcFile = File(cacheDir, "$fileName.lrc")
                        lrcFile.writeText(lrcContent)
                        results.add("歌词")
                    } catch (e: Exception) {
                        Log.e("CacheManager", "缓存歌词失败: ${e.message}")
                    }
                }

                Log.d("CacheManager", "缓存完成: ${song.name}, 内容: ${results.joinToString(", ")}")
                Result.success("缓存完成: ${results.joinToString(", ")}")
            } catch (e: Exception) {
                Log.e("CacheManager", "缓存失败: ${song.name}", e)
                Result.failure(e)
            }
        }
    }

    /**
     * 下载文件到本地
     */
    private suspend fun downloadFile(
        url: String,
        targetFile: File,
        isBiliStream: Boolean,
        context: Context,
        progressCallback: ((Float) -> Unit)?
    ) {
        val requestBuilder = Request.Builder().url(url)

        // 为B站音频流添加必要的headers
        if (isBiliStream) {
            val biliApi = BiliApi.getInstance(context)
            val cookies = biliApi.getCookies()
            val cookieString = if (cookies.isNotEmpty()) {
                cookies.entries.joinToString("; ") { "${it.key}=${it.value}" }
            } else ""

            requestBuilder
                .header("Referer", "https://www.bilibili.com")
                .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
            if (cookieString.isNotEmpty()) {
                requestBuilder.header("Cookie", cookieString)
            }
        }

        val request = requestBuilder.build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw Exception("下载失败: ${response.code}")

            val totalSize = response.body?.contentLength() ?: 0
            var downloadedSize = 0L

            response.body?.byteStream()?.use { input ->
                FileOutputStream(targetFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedSize += bytesRead
                        if (totalSize > 0 && progressCallback != null) {
                            val progress = downloadedSize.toFloat() / totalSize
                            progressCallback.invoke(progress)
                        }
                    }
                }
            }
            if (totalSize > 0 && downloadedSize != totalSize) {
                throw Exception("下载不完整: $downloadedSize/$totalSize")
            }
        }
    }

    /**
     * 清理文件名中的非法字符
     */
    private fun sanitizeFileName(name: String): String {
        val invalidChars = charArrayOf('\\', '/', ':', '*', '?', '"', '<', '>', '|')
        var sanitized = name
        for (char in invalidChars) {
            sanitized = sanitized.replace(char, '_')
        }
        return sanitized.trim()
    }

    /**
     * 获取缓存目录大小（MB）
     */
    fun getCacheSize(context: Context): Long {
        val cacheDir = getCacheDirectory(context)
        if (!cacheDir.exists()) return 0

        var totalSize = 0L
        cacheDir.walk().filter { it.isFile }.forEach { file ->
            totalSize += file.length()
        }
        return totalSize / (1024 * 1024) // 转换为MB
    }

    /**
     * 清空缓存目录
     */
    fun clearCache(context: Context): Boolean {
        val cacheDir = getCacheDirectory(context)
        if (!cacheDir.exists()) return true

        try {
            cacheDir.walk().filter { it.isFile }.forEach { file ->
                file.delete()
            }
            validationCache.clear()
            Log.d("CacheManager", "缓存已清空")
            return true
        } catch (e: Exception) {
            Log.e("CacheManager", "清空缓存失败: ${e.message}")
            return false
        }
    }
}
