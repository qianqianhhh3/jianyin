package com.qian.jianyin.resolver

import android.content.Context
import com.qian.jianyin.DownloadSettingsStore
import com.qian.jianyin.resolver.lx.LxUserSourceStore
import java.security.MessageDigest
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

internal const val ResolverUrlTtlMs = 120_000L
internal const val ResolverTestSongId = 22676167L

internal enum class ResolverKind(val label: String, val preferencesName: String) {
    Meting("Meting", "jianyin_meting_api"),
    Chksz("CHKSZ", "jianyin_chksz_api"),
    Unm("UNM", "jianyin_unm_api"),
}

internal data class ResolverSettings(
    val kind: ResolverKind,
    val endpoint: String = "",
    val credential: String = "",
    val servers: String = "kuwo,kugou,bilibili",
    val enabled: Boolean = false,
) {
    val configured: Boolean
        get() = enabled && validResolverEndpoint(endpoint) &&
            (kind != ResolverKind.Chksz || credential.isNotBlank())

    fun cacheIdentity(): String {
        if (!configured) return "${kind.name}:disabled"
        val fields = listOf(endpoint, credential, servers).joinToString("\u0000")
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(fields.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 0xff) }
        return "${kind.name}:$digest"
    }
}

internal fun validResolverEndpoint(value: String): Boolean =
    value.trim().toHttpUrlOrNull()?.let {
        it.username.isEmpty() && it.password.isEmpty() && it.fragment == null
    } == true

internal object ResolverSettingsStore {
    private const val KEY_BASE_URL = "baseurl"
    private const val KEY_AUTH = "auth"
    private const val KEY_API_KEY = "apikey"
    private const val KEY_SERVERS = "servers"
    private const val KEY_ENABLED = "enabled"

    fun read(context: Context, kind: ResolverKind): ResolverSettings {
        val app = context.applicationContext
        if (kind == ResolverKind.Meting) migrateLegacyBackupApi(app)
        val prefs = app.getSharedPreferences(kind.preferencesName, Context.MODE_PRIVATE)
        val endpoint = prefs.getString(KEY_BASE_URL, "").orEmpty().trim().ifEmpty {
            if (kind == ResolverKind.Chksz) "https://api.chksz.com" else ""
        }
        val credential = prefs.getString(
            if (kind == ResolverKind.Chksz) KEY_API_KEY else KEY_AUTH,
            "",
        ).orEmpty().trim()
        val enabled = if (prefs.contains(KEY_ENABLED)) {
            prefs.getBoolean(KEY_ENABLED, false)
        } else if (kind == ResolverKind.Chksz) {
            credential.isNotEmpty()
        } else {
            endpoint.isNotEmpty()
        }
        return ResolverSettings(
            kind = kind,
            endpoint = endpoint,
            credential = credential,
            servers = prefs.getString(KEY_SERVERS, "kuwo,kugou,bilibili").orEmpty()
                .ifBlank { "kuwo,kugou,bilibili" },
            enabled = enabled,
        )
    }

    fun write(context: Context, settings: ResolverSettings) {
        require(settings.endpoint.isBlank() || validResolverEndpoint(settings.endpoint)) {
            "Invalid HTTP(S) endpoint"
        }
        val app = context.applicationContext
        app.getSharedPreferences(settings.kind.preferencesName, Context.MODE_PRIVATE).edit()
            .putString(KEY_BASE_URL, settings.endpoint.trim())
            .putString(
                if (settings.kind == ResolverKind.Chksz) KEY_API_KEY else KEY_AUTH,
                settings.credential.trim(),
            )
            .putString(KEY_SERVERS, settings.servers.trim())
            .putBoolean(KEY_ENABLED, settings.enabled)
            .apply()
        if (settings.kind == ResolverKind.Meting) {
            DownloadSettingsStore.setBackupAudioApiUrl(app, "")
        }
    }

    fun clear(context: Context, kind: ResolverKind) {
        val app = context.applicationContext
        app.getSharedPreferences(kind.preferencesName, Context.MODE_PRIVATE).edit()
            .remove(KEY_BASE_URL)
            .remove(KEY_AUTH)
            .remove(KEY_API_KEY)
            .remove(KEY_SERVERS)
            .putBoolean(KEY_ENABLED, false)
            .apply()
        if (kind == ResolverKind.Meting) {
            DownloadSettingsStore.setBackupAudioApiUrl(app, "")
        }
    }

    fun summary(context: Context): String {
        val count = ResolverKind.entries.count { read(context, it).configured }
        val lxCount = LxUserSourceStore.enabledCount(context)
        return when {
            count == 0 && lxCount == 0 -> "未配置"
            lxCount == 0 -> "已启用 $count 项"
            count == 0 -> "LX 脚本 $lxCount 个"
            else -> "已启用 $count 项 · LX $lxCount 个"
        }
    }

    private fun migrateLegacyBackupApi(context: Context) {
        val prefs = context.getSharedPreferences(
            ResolverKind.Meting.preferencesName,
            Context.MODE_PRIVATE,
        )
        if (prefs.contains(KEY_BASE_URL)) return
        val legacy = DownloadSettingsStore.getBackupAudioApiUrl(context).trim()
        if (legacy.isBlank()) return
        prefs.edit()
            .putString(KEY_BASE_URL, legacy)
            .putBoolean(KEY_ENABLED, true)
            .apply()
        DownloadSettingsStore.setBackupAudioApiUrl(context, "")
    }
}
