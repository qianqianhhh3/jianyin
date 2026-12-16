package com.qian.jianyin.resolver

import android.content.Context
import android.util.Log
import com.qian.jianyin.Song
import com.qian.jianyin.SongSource
import com.qian.jianyin.resolver.lx.LxUserPlaybackResolver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal data class ResolvedThirdPartyAudio(
    val url: String,
    val sourceLabel: String,
    val sourceQuality: String,
)

internal class ThirdPartyPlaybackResolver(
    context: Context,
    private val apiClient: ResolverApiClient = ResolverApiClient(
        report = { Log.i(TAG, it) },
    ),
) {
    private val app = context.applicationContext
    private val lxResolver = LxUserPlaybackResolver(app)

    suspend fun resolve(song: Song, requestedQuality: String): ResolvedThirdPartyAudio? = withContext(Dispatchers.IO) {
        if (song.source != SongSource.NETEASE || song.id.isBlank()) return@withContext null
        for (kind in SOURCE_ORDER) {
            val settings = ResolverSettingsStore.read(app, kind)
            if (!settings.configured) continue
            for (candidate in resolverQualityFallbacks(requestedQuality)) {
                val url = runCatching { apiClient.resolve(settings, song, candidate) }
                    .onFailure {
                        Log.w(TAG, "${kind.label} resolve failed: ${it.javaClass.simpleName} ${it.message}")
                    }
                    .getOrNull()
                    ?: continue
                Log.i(
                    TAG,
                    "Resolved via ${kind.label} song=${song.id} requested=$requestedQuality sourceQuality=$candidate",
                )
                return@withContext ResolvedThirdPartyAudio(
                    url = url,
                    sourceLabel = kind.label,
                    sourceQuality = candidate,
                )
            }
        }
        val lx = lxResolver.resolve(song, requestedQuality)
        if (lx != null) {
            Log.i(
                TAG,
                "Resolved via LX script=${lx.scriptId} song=${song.id} requested=$requestedQuality " +
                    "sourceQuality=${lx.sourceQuality}",
            )
            return@withContext ResolvedThirdPartyAudio(
                url = lx.url,
                sourceLabel = "LX",
                sourceQuality = lx.sourceQuality,
            )
        }
        null
    }

    private companion object {
        val SOURCE_ORDER = listOf(
            ResolverKind.Meting,
            ResolverKind.Chksz,
            ResolverKind.Unm,
        )
        const val TAG = "JianYinResolver"
    }
}
