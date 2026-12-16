package com.qian.jianyin.resolver

import com.qian.jianyin.Song
import com.qian.jianyin.SongSource
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import org.json.JSONArray
import org.json.JSONObject
import org.json.JSONTokener

private val resolverQualityOrder = listOf(
    "jymaster",
    "sky",
    "jyeffect",
    "hires",
    "lossless",
    "exhigh",
    "higher",
    "standard",
)

internal fun resolverQualityFallbacks(requested: String): List<String> {
    val key = requested.trim().lowercase()
    val index = resolverQualityOrder.indexOf(key)
    return if (index >= 0) {
        resolverQualityOrder.drop(index)
    } else {
        listOf("exhigh", "higher", "standard")
    }
}

internal fun resolverRequestUrl(settings: ResolverSettings, song: Song, quality: String): HttpUrl? {
    if (!settings.configured) return null
    if (song.source != SongSource.NETEASE) return null
    val id = song.id.trim()
    if (id.isBlank()) return null
    val base = settings.endpoint.trim().toHttpUrlOrNull() ?: return null
    val candidate = quality.trim().lowercase().ifBlank { "exhigh" }
    val builder = base.newBuilder()
    val bitrate = when (candidate) {
        "standard" -> "128"
        "higher" -> "192"
        "exhigh" -> "320"
        else -> "999"
    }
    when (settings.kind) {
        ResolverKind.Meting -> {
            builder.setQueryParameter("server", "netease")
                .setQueryParameter("type", "url")
                .setQueryParameter("id", id)
                .setQueryParameter("br", bitrate)
                .setQueryParameter("level", candidate)
            if (settings.credential.isNotBlank()) {
                builder.setQueryParameter("auth", settings.credential)
            }
        }
        ResolverKind.Chksz -> {
            val path = base.encodedPath.trimEnd('/')
            builder.encodedPath("$path${if (path.endsWith("/api")) "" else "/api"}/163_music")
                .setQueryParameter("id", id)
                .setQueryParameter("level", candidate)
                .setQueryParameter("type", "json")
                .setQueryParameter("apikey", settings.credential)
        }
        ResolverKind.Unm -> {
            val path = base.encodedPath.trimEnd('/')
            builder.encodedPath(if (path.endsWith("/match")) path else "$path/match")
                .setQueryParameter("id", id)
                .setQueryParameter(
                    "server",
                    settings.servers.trim().ifBlank { "kuwo,kugou,bilibili" },
                )
        }
    }
    return builder.build()
}

internal object ResolverAudioUrl {
    private val audioFields = listOf(
        "url",
        "playUrl",
        "play_url",
        "audioUrl",
        "audio_url",
        "proxyUrl",
        "downloadUrl",
    )
    private val containers = listOf(
        "data",
        "result",
        "song",
        "songs",
        "track",
        "tracks",
        "music",
        "items",
    )
    private val nonAudioExtensions = setOf(
        "jpg",
        "jpeg",
        "png",
        "webp",
        "gif",
        "svg",
        "bmp",
        "lrc",
        "html",
        "json",
    )

    fun valid(value: String): String? = value.trim().toHttpUrlOrNull()?.takeIf {
        it.username.isEmpty() && it.password.isEmpty() &&
            it.encodedPath.substringAfterLast('.', "").lowercase() !in nonAudioExtensions
    }?.toString()

    fun parse(body: String): String? {
        val text = body.trim()
        valid(text)?.let { return it }
        var depth = 0
        var quoted = false
        var escaped = false
        for (character in text) {
            if (quoted) {
                if (escaped) escaped = false else if (character == '\\') escaped = true
                else if (character == '"') quoted = false
            } else when (character) {
                '"' -> quoted = true
                '{', '[' -> if (++depth > 16) return null
                '}', ']' -> if (--depth < 0) return null
            }
        }
        if (quoted || depth != 0) return null
        return runCatching { extract(JSONTokener(text).nextValue()) }.getOrNull()
    }

    private fun extract(value: Any?, depth: Int = 0): String? {
        if (depth > 8) return null
        return when (value) {
            is JSONObject -> {
                if (value.opt("success") == false) return null
                val code = value.opt("code")
                if (code is Number && code.toInt() !in setOf(0, 1, 200, 206)) return null
                audioFields.asSequence()
                    .mapNotNull { value.opt(it) as? String }
                    .mapNotNull(::valid)
                    .firstOrNull()
                    ?: containers.asSequence()
                        .mapNotNull { extract(value.opt(it), depth + 1) }
                        .firstOrNull()
            }
            is JSONArray -> (0 until minOf(value.length(), 100)).asSequence()
                .mapNotNull { extract(value.opt(it), depth + 1) }
                .firstOrNull()
            is String -> valid(value)
            else -> null
        }
    }
}
