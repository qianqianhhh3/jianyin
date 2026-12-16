package com.qian.jianyin.resolver.lx

import com.qian.jianyin.Song
import java.util.Locale

/** Builds the flat musicInfo object that LX Music user scripts receive. */
internal fun buildLxMusicInfo(
    song: Song,
    sourceCode: String?,
    quality: String,
): Map<String, Any?> {
    val songId = song.id
    val qualityEntry = listOf(mapOf("type" to quality, "size" to null))
    val qualityMap = mapOf(quality to mapOf<String, Any?>("size" to null))
    val nestedMeta = buildMap {
        put("songId", songId)
        put("albumName", song.album)
        put("picUrl", song.pic)
        put("qualitys", qualityEntry)
        put("_qualitys", qualityMap)
        put("albumId", "")
    }

    return mapOf(
        "name" to song.name,
        "singer" to song.artist,
        "source" to sourceCode,
        "songmid" to songId,
        "interval" to "",
        "albumName" to song.album,
        "img" to song.pic,
        "typeUrl" to emptyMap<String, Any?>(),
        "albumId" to "",
        "types" to qualityEntry,
        "_types" to qualityMap,
        "id" to songId,
        "mid" to songId,
        "artist" to song.artist,
        "title" to song.name,
        "duration" to null,
        "durationMs" to null,
        "quality" to quality,
        "meta" to nestedMeta,
    )
}

/** Lower-cased header names with comma-joined values, matching LX's fetch shape. */
internal fun flattenLxResponseHeaders(headers: Map<String, List<String>>): Map<String, String> {
    val flattened = LinkedHashMap<String, String>()
    headers.forEach { (name, values) ->
        if (values.isEmpty()) return@forEach
        val key = name.lowercase(Locale.ROOT)
        val joined = values.joinToString(", ")
        flattened[key] = flattened[key]?.let { "$it, $joined" } ?: joined
    }
    return flattened
}
