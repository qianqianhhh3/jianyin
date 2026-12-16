package com.qian.jianyin.resolver.lx

import android.content.Context
import android.util.Log
import com.qian.jianyin.Song
import com.qian.jianyin.SongSource
import java.util.concurrent.CompletableFuture
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

internal data class LxUserPlaybackResult(
    val scriptId: String,
    val url: String,
    val sourceQuality: String,
)

/** Resolves NetEase songs through locally installed and enabled LX Music scripts. */
internal class LxUserPlaybackResolver(context: Context) {
    private val appContext = context.applicationContext
    private val inFlight = ConcurrentHashMap<String, CompletableFuture<LxUserPlaybackResult?>>()

    fun resolve(song: Song, requestedQuality: String): LxUserPlaybackResult? {
        if (song.source != SongSource.NETEASE || song.id.isBlank()) return null
        val records = LxUserSourceStore.list(appContext).filter { it.enabled }
        if (records.isEmpty()) return null
        val lxQuality = jianYinQualityToLx(requestedQuality)
        val requestKey = "${song.id}:${lxQuality}:${records.joinToString(",") { it.id }}"
        val pending = CompletableFuture<LxUserPlaybackResult?>()
        val existing = inFlight.putIfAbsent(requestKey, pending)
        if (existing != null) {
            return runCatching { existing.get(45L, TimeUnit.SECONDS) }.getOrNull()
        }
        return try {
            val resolved = resolveUncached(song, lxQuality, records)
            pending.complete(resolved)
            resolved
        } catch (error: Throwable) {
            pending.completeExceptionally(error)
            throw error
        } finally {
            inFlight.remove(requestKey, pending)
        }
    }

    private fun resolveUncached(
        song: Song,
        lxQuality: String,
        records: List<LxUserSourceRecord>,
    ): LxUserPlaybackResult? {
        for (record in records) {
            val script = LxUserSourceStore.script(appContext, record.id) ?: continue
            val resolved = runCatching {
                val runtime = LxUserRuntime.session(record.id, script)
                if (!runtime.supportsSource("wy") || !runtime.supportsAction("wy", "musicUrl")) {
                    return@runCatching null
                }
                val qualities = lxQualityFallbacks(lxQuality)
                    .map { runtime.qualityFor("wy", it) }
                    .distinct()
                for (sourceQuality in qualities) {
                    val musicInfo = buildLxMusicInfo(song, "wy", sourceQuality)
                    val value = runCatching {
                        runtime.callAction(
                            "musicUrl",
                            mapOf(
                                "source" to "wy",
                                "type" to sourceQuality,
                                "musicInfo" to musicInfo,
                            ),
                        )
                    }.onFailure { error ->
                        Log.w(
                            TAG,
                            "LX musicUrl failed script=${record.id} source=wy quality=$sourceQuality " +
                                "detail=${error.safeLogMessage()}",
                        )
                    }.getOrNull()
                    val url = urlFromAction(value)
                    if (url != null) {
                        Log.i(
                            TAG,
                            "LX resolved song=${song.id} script=${record.id} requested=$lxQuality sourceQuality=$sourceQuality",
                        )
                        return@runCatching LxUserPlaybackResult(
                            scriptId = record.id,
                            url = url,
                            sourceQuality = sourceQuality,
                        )
                    }
                }
                null
            }.onFailure { error ->
                Log.w(
                    TAG,
                    "LX script failed script=${record.id} song=${song.id} " +
                        "detail=${error.safeLogMessage()}",
                )
            }.getOrNull()
            if (resolved != null) return resolved
        }
        return null
    }

    private fun urlFromAction(value: Any?): String? {
        val raw = when (value) {
            is String -> value
            is Map<*, *> -> value["url"]?.toString()
            else -> null
        }?.trim()
        if (raw.isNullOrBlank()) return null
        if (!raw.startsWith("http://", ignoreCase = true) &&
            !raw.startsWith("https://", ignoreCase = true)
        ) {
            Log.w(TAG, "LX script returned a non-http URL")
            return null
        }
        return raw
    }

    private companion object {
        const val TAG = "JianYinLxResolver"
    }
}

internal fun jianYinQualityToLx(requested: String): String = when (requested.trim().lowercase()) {
    "standard" -> "128k"
    "higher" -> "128k"
    "exhigh" -> "320k"
    "lossless" -> "flac"
    "hires" -> "hires"
    "jyeffect" -> "atmos"
    "sky" -> "atmos_plus"
    "jymaster" -> "master"
    else -> "320k"
}

/** Every LX quality at or below [requested], highest first. */
internal fun lxQualityFallbacks(requested: String): List<String> {
    val index = LX_QUALITY_ORDER.indexOf(requested)
    if (index < 0) return listOf(requested)
    return LX_QUALITY_ORDER.subList(0, index + 1).asReversed()
}

private fun Throwable.safeLogMessage(): String = message.orEmpty()
    .replace(Regex("https?://\\S+"), "<url>")
    .replace(Regex("(?i)(apikey|api_key|token|key)=([^&\\s]+)"), "$1=<redacted>")
    .replace('\n', ' ')
    .take(240)
    .ifBlank { javaClass.simpleName }
