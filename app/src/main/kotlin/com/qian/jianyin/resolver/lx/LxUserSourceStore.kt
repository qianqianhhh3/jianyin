package com.qian.jianyin.resolver.lx

import android.content.Context
import java.io.File
import org.json.JSONArray
import org.json.JSONObject

/** Stores LX user-source metadata separately from the executable script body. */
internal object LxUserSourceStore {
    private const val PreferencesName = "jianyin_lx_user_sources"
    private const val KeyList = "list"
    private const val MaxSources = 20
    internal const val MaxScriptBytes = 9_000_000L
    private val SafeSourceId = Regex("^[A-Za-z0-9_-]{1,100}$")

    fun list(context: Context): List<LxUserSourceRecord> {
        val raw = context.applicationContext
            .getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .getString(KeyList, null) ?: return emptyList()
        val json = runCatching { JSONArray(raw) }.getOrNull() ?: return emptyList()
        return buildList {
            for (index in 0 until json.length()) {
                val item = json.optJSONObject(index) ?: continue
                val id = item.optString("id")
                if (id.isBlank()) continue
                add(
                    LxUserSourceRecord(
                        id = id,
                        metadata = LxUserScriptMetadata(
                            name = item.optString("name").takeIf(String::isNotBlank),
                            version = item.optString("version").takeIf(String::isNotBlank),
                            author = item.optString("author").takeIf(String::isNotBlank),
                            description = item.optString("description").takeIf(String::isNotBlank),
                            homepage = item.optString("homepage").takeIf(String::isNotBlank),
                            expirationTime = item.optString("expirationTime").takeIf(String::isNotBlank),
                        ),
                        enabled = item.optBoolean("enabled", true),
                    ),
                )
            }
        }
    }

    fun import(context: Context, script: String): LxUserSourceRecord {
        val normalizedScript = script.removePrefix("\uFEFF")
        require(normalizedScript.toByteArray(Charsets.UTF_8).size <= MaxScriptBytes) {
            "音乐源脚本过大（最大 9 MB）"
        }
        require(looksLikeLxMusicSource(normalizedScript)) {
            "不是有效的 LX Music 音乐源脚本"
        }
        val app = context.applicationContext
        val existing = list(app)
        require(existing.size < MaxSources) { "最多保存 $MaxSources 个音乐源脚本" }
        val metadata = LxUserScriptMetadata.parse(normalizedScript)
        val id = "user_api_${System.currentTimeMillis()}_${(100..999).random()}"
        val record = LxUserSourceRecord(id, metadata, enabled = true)
        val dir = File(app.filesDir, "lx-user-sources").apply { mkdirs() }
        File(dir, "$id.js").writeText(normalizedScript, Charsets.UTF_8)
        LxUserRuntime.evict(id)
        saveList(app, existing + record)
        return record
    }

    fun script(context: Context, id: String): String? =
        File(File(context.applicationContext.filesDir, "lx-user-sources"), "$id.js")
            .takeIf(File::isFile)?.readText(Charsets.UTF_8)

    fun setEnabled(context: Context, id: String, enabled: Boolean): Boolean {
        val app = context.applicationContext
        val records = list(app)
        val index = records.indexOfFirst { it.id == id }
        if (index < 0) return false
        val updated = records.toMutableList().also {
            it[index] = it[index].copy(enabled = enabled)
        }
        saveList(app, updated)
        if (!enabled) LxUserRuntime.evict(id)
        return true
    }

    fun remove(context: Context, id: String) {
        val app = context.applicationContext
        File(File(app.filesDir, "lx-user-sources"), "$id.js").delete()
        LxUserRuntime.evict(id)
        saveList(app, list(app).filterNot { it.id == id })
    }

    fun snapshotAll(context: Context): List<LxUserSourceSnapshot> =
        list(context).mapNotNull { record ->
            val script = script(context, record.id) ?: return@mapNotNull null
            LxUserSourceSnapshot(record.id, record.enabled, script, record.metadata)
        }

    fun validateSnapshots(snapshots: List<LxUserSourceSnapshot>) {
        normalizeSnapshots(snapshots)
    }

    fun restoreSnapshots(context: Context, snapshots: List<LxUserSourceSnapshot>) {
        val normalized = normalizeSnapshots(snapshots)

        val app = context.applicationContext
        val dir = File(app.filesDir, "lx-user-sources").apply { mkdirs() }
        LxUserRuntime.evictAll()
        dir.listFiles { file -> file.isFile && file.name.endsWith(".js") }?.forEach { it.delete() }

        val usedIds = mutableSetOf<String>()
        val records = normalized.map { snapshot ->
            val id = uniqueSourceId(snapshot.id, usedIds)
            File(dir, "$id.js").writeText(snapshot.script, Charsets.UTF_8)
            LxUserSourceRecord(
                id = id,
                metadata = LxUserScriptMetadata.parse(snapshot.script),
                enabled = snapshot.enabled,
            )
        }
        saveList(app, records)
    }

    fun enabledCount(context: Context): Int = list(context).count { it.enabled }

    private fun normalizeSnapshots(snapshots: List<LxUserSourceSnapshot>): List<LxUserSourceSnapshot> {
        require(snapshots.size <= MaxSources) { "最多保存 $MaxSources 个音乐源脚本" }
        return snapshots.map { snapshot ->
            val script = snapshot.script.removePrefix("\uFEFF")
            require(script.toByteArray(Charsets.UTF_8).size <= MaxScriptBytes) {
                "音乐源脚本过大（最大 9 MB）"
            }
            require(looksLikeLxMusicSource(script)) {
                "不是有效的 LX Music 音乐源脚本"
            }
            snapshot.copy(script = script)
        }
    }

    private fun uniqueSourceId(candidate: String, usedIds: MutableSet<String>): String {
        val base = candidate.takeIf { SafeSourceId.matches(it) }
            ?: "user_api_${System.currentTimeMillis()}_${(100..999).random()}"
        var id = base
        var suffix = 1
        while (!usedIds.add(id)) {
            id = "${base}_${suffix++}"
        }
        return id
    }

    private fun saveList(context: Context, records: List<LxUserSourceRecord>) {
        val json = JSONArray().apply {
            records.forEach { record ->
                put(JSONObject().apply {
                    put("id", record.id)
                    put("name", record.metadata.name.orEmpty())
                    put("version", record.metadata.version.orEmpty())
                    put("author", record.metadata.author.orEmpty())
                    put("description", record.metadata.description.orEmpty())
                    put("homepage", record.metadata.homepage.orEmpty())
                    put("expirationTime", record.metadata.expirationTime.orEmpty())
                    put("enabled", record.enabled)
                })
            }
        }
        context.getSharedPreferences(PreferencesName, Context.MODE_PRIVATE)
            .edit().putString(KeyList, json.toString()).apply()
    }

    /** LX v5 sources are often obfuscated and encode public names as Unicode escapes. */
    internal fun looksLikeLxMusicSource(script: String): Boolean {
        val decoded = EscapedUnicode.replace(script) { match ->
            match.groupValues[1].toInt(16).toChar().toString()
        }
        val hasMetadata = decoded.contains("@name") && decoded.contains("@version")
        val hasRuntimeMarker = decoded.contains("globalThis") && (
            decoded.contains("lx") || decoded.contains("musicUrl") || decoded.contains("apiUrl")
        )
        return hasMetadata && hasRuntimeMarker
    }

    private val EscapedUnicode = Regex("\\\\u([0-9a-fA-F]{4})")
}

internal data class LxUserSourceRecord(
    val id: String,
    val metadata: LxUserScriptMetadata,
    val enabled: Boolean = true,
)

internal data class LxUserSourceSnapshot(
    val id: String,
    val enabled: Boolean = true,
    val script: String,
    val metadata: LxUserScriptMetadata? = null,
)
