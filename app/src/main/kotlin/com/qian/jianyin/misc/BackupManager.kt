package com.qian.jianyin

import android.content.Context
import android.os.Environment
import android.util.Log
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.reflect.TypeToken
import com.qian.jianyin.resolver.ResolverKind
import com.qian.jianyin.resolver.ResolverSettings
import com.qian.jianyin.resolver.ResolverSettingsStore
import com.qian.jianyin.resolver.lx.LxUserSourceSnapshot
import com.qian.jianyin.resolver.lx.LxUserSourceStore
import com.qian.jianyin.resolver.validResolverEndpoint
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileReader
import java.io.FileOutputStream
import java.lang.reflect.Type
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.math.roundToInt

/**
 * 备份管理类
 *
 * 备份范围：播放次数、设置（不含账号）、播放记录、自定义歌单（喜欢的歌曲 + 自建歌单）、
 * 第三方音源配置（Meting / CHKSZ / UNM）与 LX 用户脚本。
 * 不备份：平台自动同步的歌单（B站 bili_*、网易云在线歌单），这些可通过联网同步恢复。
 * 注意：音源凭证与 LX 脚本正文会明文写入备份文件。
 */
class BackupManager(private val context: Context) {
    companion object {
        private const val BACKUP_DIR = "download/jianyin/backup"
        private const val TAG = "BackupManager"
        private const val FAVORITES_PLAYLIST_ID = "jianyin_favorites_playlist"
        private const val MUSIC_PLAYER_PREFS = "music_player_prefs"
        private const val KEY_PROGRESS_BAR_STYLE = "progress_bar_style"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val BACKUP_FORMAT_VERSION = 3
        private const val ZIP_FORMAT_NAME = "jianyin-backup"
        private const val ENTRY_MANIFEST = "manifest.json"
        private const val ENTRY_SETTINGS = "app/settings.json"
        private const val ENTRY_RESOLVERS = "app/resolvers.json"
        private const val ENTRY_LX_SOURCES = "app/lx_sources.json"
        private const val DIR_LX_SCRIPTS = "app/lx_scripts"
        private const val ENTRY_PLAYLISTS = "data/playlists.json"
        private const val ENTRY_PLAY_COUNTS = "data/play_counts.json"
        private const val ENTRY_HISTORY = "data/history.json"
        private const val MAX_JSON_ENTRY_BYTES = 64L * 1024 * 1024
        private val SafeArchiveFileName = Regex("^[A-Za-z0-9_-]{1,100}$")
        private val SafeLxScriptEntry = Regex("^app/lx_scripts/[A-Za-z0-9_-]{1,120}\\.js$")
    }

    /** 是否为自定义歌单（喜欢的歌曲 或 用户自建） */
    private fun isCustomPlaylist(p: UserSyncedPlaylist): Boolean =
        p.id == FAVORITES_PLAYLIST_ID || p.isLocalPlaylist || p.id.startsWith("local_")

    // ── 备份 ──────────────────────────────────────────────────

    fun backupData(): String {
        try {
            val backupDir = getBackupDirectory()
            if (!backupDir.exists()) backupDir.mkdirs()

            val dateFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.CHINA)
            val fileName = "jianyin_backup_${dateFormat.format(Date())}.zip"
            val backupFile = File(backupDir, fileName)
            val tempFile = File(backupDir, "$fileName.tmp")
            try {
                writeZipBackup(tempFile, collectBackupData())
                if (!tempFile.renameTo(backupFile)) {
                    tempFile.copyTo(backupFile, overwrite = true)
                    tempFile.delete()
                }
            } catch (e: Exception) {
                tempFile.delete()
                throw e
            }
            return backupFile.absolutePath
        } catch (e: Exception) {
            Log.e(TAG, "备份失败", e)
            throw e
        }
    }

    private fun writeZipBackup(target: File, data: BackupData) {
        val gson = GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create()
        val usedFileNames = mutableSetOf<String>()
        val lxEntries = data.sources?.lxSources.orEmpty().map { source ->
            val fileName = uniqueArchiveFileName(source.id.orEmpty(), usedFileNames)
            val path = "$DIR_LX_SCRIPTS/$fileName"
            source.copy(file = path, script = null) to source.script.orEmpty()
        }

        ZipOutputStream(BufferedOutputStream(FileOutputStream(target))).use { zip ->
            fun writeText(entryName: String, text: String) {
                zip.putNextEntry(ZipEntry(entryName))
                zip.write(text.toByteArray(Charsets.UTF_8))
                zip.closeEntry()
            }

            fun writeJson(entryName: String, value: Any) {
                writeText(entryName, gson.toJson(value) + "\n")
            }

            writeJson(
                ENTRY_MANIFEST,
                BackupManifest(
                    format = ZIP_FORMAT_NAME,
                    version = BACKUP_FORMAT_VERSION,
                    createdAtMillis = System.currentTimeMillis(),
                    appVersion = BuildConfig.VERSION_NAME,
                ),
            )
            writeJson(ENTRY_SETTINGS, data.settings.orEmpty())
            writeJson(ENTRY_RESOLVERS, data.sources?.resolvers.orEmpty())
            writeJson(ENTRY_LX_SOURCES, lxEntries.map { it.first })
            lxEntries.forEach { (entry, script) ->
                writeText(entry.file ?: error("LX 脚本路径缺失"), script)
            }
            writeJson(ENTRY_PLAYLISTS, data.customPlaylists.orEmpty())
            writeJson(ENTRY_PLAY_COUNTS, data.playCounts.orEmpty())
            writeJson(ENTRY_HISTORY, data.history.orEmpty())
        }
    }

    private fun uniqueArchiveFileName(candidate: String, used: MutableSet<String>): String {
        val base = candidate.takeIf { SafeArchiveFileName.matches(it) }
            ?: "lx_source_${System.currentTimeMillis()}"
        var name = base
        var suffix = 1
        while (!used.add(name)) {
            name = "${base}_${suffix++}"
        }
        return "$name.js"
    }

    private fun collectBackupData(): BackupData {
        val allPlaylists = PlaylistDataStore.getAll(context)
        // 只保留自定义歌单（喜欢的歌曲 + 用户自建），排除平台同步歌单
        val customPlaylists = allPlaylists.filter { isCustomPlaylist(it) }

        return BackupData(
            version = BACKUP_FORMAT_VERSION,
            customPlaylists = customPlaylists,
            playCounts = MusicStatsManager.getPlayCounts(context),
            history = MusicViewModel.getHistoryList(context),
            settings = collectSettings(),
            sources = collectSources(),
        )
    }

    private fun collectSettings(): Map<String, Any> {
        val playerPrefs = context.getSharedPreferences(MUSIC_PLAYER_PREFS, Context.MODE_PRIVATE)
        return mapOf(
            "playQuality" to DownloadSettingsStore.getPlayQuality(context),
            "downloadQuality" to DownloadSettingsStore.getDownloadQuality(context),
            "lyricSource" to DownloadSettingsStore.getLyricSource(context),
            "darkMode" to DownloadSettingsStore.getDarkMode(context),
            "fadeEnabled" to DownloadSettingsStore.isFadeEnabled(context),
            "fadeDuration" to DownloadSettingsStore.getFadeDuration(context),
            "fadeCurve" to DownloadSettingsStore.getFadeCurve(context),
            "autoCacheEnabled" to DownloadSettingsStore.isAutoCacheEnabled(context),
            "defaultOpener" to DownloadSettingsStore.isDefaultMusicOpenerEnabled(context),
            "keepPlaylistOnExit" to DownloadSettingsStore.isKeepPlaylistOnExitEnabled(context),
            "autoPlayOnStart" to DownloadSettingsStore.isAutoPlayOnStartEnabled(context),
            "useCustomPath" to DownloadSettingsStore.isUsingCustomPath(context),
            "customUri" to (DownloadSettingsStore.getCustomUri(context)?.toString() ?: ""),
            "themeSource" to DownloadSettingsStore.getThemeSource(context),
            "seedColor" to DownloadSettingsStore.getSeedColor(context),
            "uiFontScale" to DownloadSettingsStore.getUiFontScale(context),
            "vibrationEnabled" to DownloadSettingsStore.isVibrationEnabled(context),
            "hazeEffectEnabled" to DownloadSettingsStore.isHazeEffectEnabled(context),
            "lyricFontSize" to PlaybackSettingsStore.getLyricFontSize(context),
            "keepScreenOn" to PlaybackSettingsStore.isKeepScreenOnEnabled(context),
            "gradientBrightness" to PlaybackSettingsStore.getGradientBrightnessMultiplier(context),
            "playButtonRotate" to PlaybackSettingsStore.isPlayButtonRotateEnabled(context),
            "playButtonShape" to PlaybackSettingsStore.getPlayButtonShape(context),
            "progressBarStyle" to (
                playerPrefs.getString(KEY_PROGRESS_BAR_STYLE, ProgressBarStyle.AUDIO.name)
                    ?: ProgressBarStyle.AUDIO.name
                ),
            "playbackSpeed" to playerPrefs.getFloat(KEY_PLAYBACK_SPEED, 1.0f),
        )
    }

    private fun collectSources(): SourcesBackup = SourcesBackup(
        resolvers = ResolverKind.entries.map { kind ->
            val settings = ResolverSettingsStore.read(context, kind)
            ResolverBackup(
                kind = kind.name,
                endpoint = settings.endpoint,
                credential = settings.credential,
                servers = settings.servers,
                enabled = settings.enabled,
            )
        },
        lxSources = LxUserSourceStore.snapshotAll(context).map { snapshot ->
            LxSourceBackup(
                id = snapshot.id,
                name = snapshot.metadata?.name,
                version = snapshot.metadata?.version,
                author = snapshot.metadata?.author,
                description = snapshot.metadata?.description,
                homepage = snapshot.metadata?.homepage,
                expirationTime = snapshot.metadata?.expirationTime,
                enabled = snapshot.enabled,
                script = snapshot.script,
            )
        },
    )

    // ── 恢复 ──────────────────────────────────────────────────

    fun restoreData(backupFile: File): Boolean {
        return try {
            when (backupFile.extension.lowercase(Locale.ROOT)) {
                "zip" -> {
                    restoreZipBackup(backupFile)
                    true
                }
                "json" -> {
                    restoreJsonBackup(backupFile)
                    true
                }
                else -> {
                    Log.w(TAG, "不支持的备份文件类型: ${backupFile.name}")
                    false
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "恢复失败", e)
            false
        }
    }

    private fun restoreJsonBackup(backupFile: File) {
        val gson = Gson()
        val json = FileReader(backupFile).use { it.readText() }
        val type = object : TypeToken<BackupData>() {}.type
        val backupData = gson.fromJson<BackupData>(json, type)
        if (backupData?.customPlaylists != null) {
            restoreCustomPlaylists(backupData.customPlaylists)
            restorePlayCountData(backupData.playCounts.orEmpty())
            restoreHistoryData(backupData.history.orEmpty())
            restoreSettingsData(backupData.settings.orEmpty())
            backupData.sources?.let(::restoreSourcesData)
        } else {
            // 兼容旧版本 JSON 备份格式
            restoreLegacyFormat(gson, json)
        }
    }

    private fun restoreZipBackup(backupFile: File) {
        val gson = Gson()
        ZipFile(backupFile).use { zip ->
            val manifest = parseZipJson<BackupManifest>(
                zip,
                gson,
                ENTRY_MANIFEST,
                BackupManifest::class.java,
            )
            require(manifest.format == ZIP_FORMAT_NAME) { "不是简音备份压缩包" }
            val version = manifest.version ?: 0
            require(version in 1..BACKUP_FORMAT_VERSION) { "不支持的备份版本: $version" }

            val settings = parseZipJson<Map<String, Any>>(
                zip,
                gson,
                ENTRY_SETTINGS,
                object : TypeToken<Map<String, Any>>() {}.type,
            )
            val resolvers = parseZipJson<List<ResolverBackup>>(
                zip,
                gson,
                ENTRY_RESOLVERS,
                object : TypeToken<List<ResolverBackup>>() {}.type,
            )
            val lxEntries = parseZipJson<List<LxSourceBackup>>(
                zip,
                gson,
                ENTRY_LX_SOURCES,
                object : TypeToken<List<LxSourceBackup>>() {}.type,
            )
            val lxSnapshots = lxEntries.map { entry ->
                val path = entry.file
                require(path != null && SafeLxScriptEntry.matches(path)) { "备份中的 LX 脚本路径无效" }
                val script = readZipText(zip, path, LxUserSourceStore.MaxScriptBytes)
                    ?: throw IllegalArgumentException("备份缺少 LX 脚本：$path")
                LxUserSourceSnapshot(
                    id = entry.id.orEmpty(),
                    enabled = entry.enabled ?: true,
                    script = script,
                )
            }
            LxUserSourceStore.validateSnapshots(lxSnapshots)

            val playlists = parseZipJson<List<UserSyncedPlaylist>>(
                zip,
                gson,
                ENTRY_PLAYLISTS,
                object : TypeToken<List<UserSyncedPlaylist>>() {}.type,
            )
            val playCounts = parseZipJson<Map<String, Int>>(
                zip,
                gson,
                ENTRY_PLAY_COUNTS,
                object : TypeToken<Map<String, Int>>() {}.type,
            )
            val history = parseZipJson<List<Song>>(
                zip,
                gson,
                ENTRY_HISTORY,
                object : TypeToken<List<Song>>() {}.type,
            )

            restoreCustomPlaylists(playlists)
            restorePlayCountData(playCounts)
            restoreHistoryData(history)
            restoreSettingsData(settings)
            restoreResolvers(resolvers)
            LxUserSourceStore.restoreSnapshots(context, lxSnapshots)
        }
    }

    private fun <T> parseZipJson(
        zip: ZipFile,
        gson: Gson,
        entryName: String,
        type: Type,
        maxBytes: Long = MAX_JSON_ENTRY_BYTES,
    ): T {
        val text = readZipText(zip, entryName, maxBytes)
            ?: throw IllegalArgumentException("备份缺少 $entryName")
        return gson.fromJson<T>(text, type)
            ?: throw IllegalArgumentException("备份项无效：$entryName")
    }

    private fun readZipText(zip: ZipFile, entryName: String, maxBytes: Long): String? {
        val entry = zip.getEntry(entryName) ?: return null
        require(!entry.isDirectory) { "无效的备份项：$entryName" }
        val output = ByteArrayOutputStream()
        zip.getInputStream(entry).use { input ->
            val buffer = ByteArray(8 * 1024)
            var total = 0L
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                total += read
                require(total <= maxBytes) { "备份项过大：$entryName" }
                output.write(buffer, 0, read)
            }
        }
        return output.toString(Charsets.UTF_8.name())
    }

    @Suppress("UNCHECKED_CAST")
    private fun restoreLegacyFormat(gson: Gson, json: String) {
        val oldType = object : TypeToken<Map<String, Any>>() {}.type
        val oldData = gson.fromJson<Map<String, Any>>(json, oldType)

        val oldSongsMapper = { map: Map<String, Any> -> mapToSong(map) }

        // 自定义歌单：旧版中 favorites 字段 + playlists 中的 local 歌单
        val oldPlaylists = (oldData["playlists"] as? List<Map<String, Any>> ?: emptyList()).map {
            UserSyncedPlaylist(
                id = it["id"] as? String ?: "",
                name = it["name"] as? String ?: "",
                coverPic = it["coverPic"] as? String ?: "",
                songs = (it["songs"] as? List<Map<String, Any>> ?: emptyList()).map(oldSongsMapper),
                isLocalPlaylist = it["isLocalPlaylist"] as? Boolean ?: false
            )
        }
        val customPlaylists = oldPlaylists.filter { isCustomPlaylist(it) }

        // 旧版 favorites 可能不在 playlists 中，作为独立歌单恢复
        val oldFavorites = (oldData["favorites"] as? List<Map<String, Any>> ?: emptyList()).map(oldSongsMapper)
        val hasFavPlaylist = customPlaylists.any { it.id == FAVORITES_PLAYLIST_ID }
        if (oldFavorites.isNotEmpty() && !hasFavPlaylist) {
            val favPlaylist = UserSyncedPlaylist(
                id = FAVORITES_PLAYLIST_ID,
                name = "我喜欢的音乐",
                coverPic = oldFavorites.firstOrNull()?.pic ?: "",
                songs = oldFavorites
            )
            restoreCustomPlaylists(customPlaylists + favPlaylist)
        } else {
            restoreCustomPlaylists(customPlaylists)
        }

        val playCounts = (oldData["playCounts"] as? Map<String, Int>) ?: emptyMap()
        restorePlayCountData(playCounts)

        val history = (oldData["history"] as? List<Map<String, Any>> ?: emptyList()).map(oldSongsMapper)
        restoreHistoryData(history)

        val settings = (oldData["settings"] as? Map<String, Any>) ?: emptyMap()
        restoreSettingsData(settings)
    }

    private fun restoreSourcesData(sources: SourcesBackup) {
        restoreResolvers(sources.resolvers.orEmpty())

        sources.lxSources?.let { lxSources ->
            val snapshots = lxSources.map { backup ->
                LxUserSourceSnapshot(
                    id = backup.id.orEmpty(),
                    enabled = backup.enabled ?: true,
                    script = backup.script.orEmpty(),
                )
            }
            LxUserSourceStore.restoreSnapshots(context, snapshots)
        }
    }

    private fun restoreResolvers(resolvers: List<ResolverBackup>) {
        resolvers.forEach { backup ->
            val kind = ResolverKind.entries.firstOrNull { it.name == backup.kind } ?: return@forEach
            val endpoint = backup.endpoint.orEmpty().trim()
            if (endpoint.isNotEmpty() && !validResolverEndpoint(endpoint)) {
                Log.w(TAG, "忽略无效的 ${kind.name} 音源地址")
                return@forEach
            }
            runCatching {
                ResolverSettingsStore.write(
                    context,
                    ResolverSettings(
                        kind = kind,
                        endpoint = endpoint,
                        credential = backup.credential.orEmpty().trim(),
                        servers = backup.servers.orEmpty().trim().ifBlank { "kuwo,kugou,bilibili" },
                        enabled = backup.enabled ?: false,
                    ),
                )
            }.onFailure { Log.w(TAG, "恢复 ${kind.name} 音源失败", it) }
        }
    }

    private fun restoreCustomPlaylists(customPlaylists: List<UserSyncedPlaylist>) {
        // 移除所有自定义歌单，保留平台歌单不动
        val allPlaylists = PlaylistDataStore.getAll(context)
        val platformPlaylists = allPlaylists.filter { !isCustomPlaylist(it) }

        PlaylistDataStore.clearAll(context)
        // 先恢复平台歌单
        platformPlaylists.forEach { PlaylistDataStore.save(context, it) }
        // 再写入自定义歌单
        customPlaylists.forEach { PlaylistDataStore.save(context, it) }
    }

    private fun restorePlayCountData(playCounts: Map<String, Int>) {
        MusicStatsManager.savePlayCounts(context, playCounts)
    }

    private fun restoreHistoryData(history: List<Song>) {
        MusicViewModel.saveHistoryList(context, history)
    }

    private fun restoreSettingsData(settings: Map<String, Any>) {
        with(DownloadSettingsStore) {
            settings["playQuality"]?.toString()?.let { setPlayQuality(context, it) }
            settings["downloadQuality"]?.toString()?.let { setDownloadQuality(context, it) }
            (settings["lyricSource"] as? Number)?.let { setLyricSource(context, it.toInt()) }
            (settings["darkMode"] as? Number)?.let { setDarkMode(context, it.toInt()) }
            (settings["fadeEnabled"] as? Boolean)?.let { setFadeEnabled(context, it) }
            (settings["fadeDuration"] as? Number)?.let { setFadeDuration(context, it.toLong()) }
            (settings["fadeCurve"] as? Number)?.let { setFadeCurve(context, it.toInt()) }
            (settings["autoCacheEnabled"] as? Boolean)?.let { setAutoCacheEnabled(context, it) }
            (settings["defaultOpener"] as? Boolean)?.let { setDefaultMusicOpenerEnabled(context, it) }
            (settings["keepPlaylistOnExit"] as? Boolean)?.let { setKeepPlaylistOnExitEnabled(context, it) }
            (settings["autoPlayOnStart"] as? Boolean)?.let { setAutoPlayOnStartEnabled(context, it) }
            (settings["themeSource"] as? Number)?.let { setThemeSource(context, it.toInt().coerceIn(0, 3)) }
            (settings["seedColor"] as? Number)?.let { setSeedColor(context, it.toLong()) }
            (settings["uiFontScale"] as? Number)?.let { setUiFontScale(context, it.toFloat()) }
            (settings["vibrationEnabled"] as? Boolean)?.let { setVibrationEnabled(context, it) }
            (settings["hazeEffectEnabled"] as? Boolean)?.let { setHazeEffectEnabled(context, it) }
            val useCustomPath = settings["useCustomPath"] as? Boolean ?: false
            val customUriStr = settings["customUri"] as? String ?: ""
            val oldCustomPath = settings["customPath"] as? String ?: ""
            if (useCustomPath && customUriStr.isNotEmpty()) {
                setCustomUri(context, android.net.Uri.parse(customUriStr))
            } else if (!useCustomPath || (customUriStr.isEmpty() && oldCustomPath.isEmpty())) {
                setCustomUri(context, null)
            }
        }

        (settings["lyricFontSize"] as? Number)?.let {
            PlaybackSettingsStore.setLyricFontSize(context, it.toFloat())
        }
        (settings["keepScreenOn"] as? Boolean)?.let {
            PlaybackSettingsStore.setKeepScreenOnEnabled(context, it)
        }
        (settings["gradientBrightness"] as? Number)?.let {
            PlaybackSettingsStore.setGradientBrightnessMultiplier(context, it.toFloat())
        }
        (settings["playButtonRotate"] as? Boolean)?.let {
            PlaybackSettingsStore.setPlayButtonRotateEnabled(context, it)
        }
        (settings["playButtonShape"] as? String)?.takeIf { it.isNotBlank() }?.let {
            PlaybackSettingsStore.setPlayButtonShape(context, it)
        }

        val playerPrefs = context.getSharedPreferences(MUSIC_PLAYER_PREFS, Context.MODE_PRIVATE).edit()
        (settings["progressBarStyle"] as? String)
            ?.let { name -> runCatching { ProgressBarStyle.valueOf(name) }.getOrNull() }
            ?.let { playerPrefs.putString(KEY_PROGRESS_BAR_STYLE, it.name) }
        (settings["playbackSpeed"] as? Number)
            ?.toFloat()
            ?.takeIf { it.isFinite() }
            ?.let { speed ->
                val rounded = (speed.coerceIn(0.25f, 4f) * 10f).roundToInt() / 10f
                playerPrefs.putFloat(KEY_PLAYBACK_SPEED, rounded)
            }
        playerPrefs.apply()
    }

    private fun mapToSong(map: Map<String, Any>): Song = Song(
        id = map["id"] as? String ?: "",
        name = map["name"] as? String ?: "",
        artist = map["artist"] as? String ?: "",
        url = map["url"] as? String ?: "",
        pic = map["pic"] as? String ?: "",
        lrc = map["lrc"] as? String ?: "",
        source = (map["source"] as? String)?.let { try { SongSource.valueOf(it) } catch (_: Exception) { null } } ?: SongSource.NETEASE,
        isLocal = map["isLocal"] as? Boolean ?: false,
        isBiliVideo = map["isBiliVideo"] as? Boolean ?: false,
        bvid = map["bvid"] as? String ?: "",
        cid = (map["cid"] as? Number)?.toLong() ?: 0L
    )

    // ── 文件操作 ──────────────────────────────────────────────

    fun getBackupDirectory(): File =
        File(Environment.getExternalStorageDirectory(), BACKUP_DIR)

    fun getBackupFiles(): List<File> {
        val backupDir = getBackupDirectory()
        if (!backupDir.exists()) return emptyList()
        return backupDir.listFiles {
            it.isFile && (it.name.endsWith(".zip", true) || it.name.endsWith(".json", true))
        }
            ?.sortedByDescending { it.lastModified() } ?: emptyList()
    }

    // ── 数据类 ────────────────────────────────────────────────

    data class BackupManifest(
        val format: String? = null,
        val version: Int? = null,
        val createdAtMillis: Long? = null,
        val appVersion: String? = null,
    )

    data class BackupData(
        val version: Int? = null,
        val customPlaylists: List<UserSyncedPlaylist>? = null,
        val playCounts: Map<String, Int>? = null,
        val history: List<Song>? = null,
        val settings: Map<String, Any>? = null,
        val sources: SourcesBackup? = null,
    )

    data class SourcesBackup(
        val resolvers: List<ResolverBackup>? = null,
        val lxSources: List<LxSourceBackup>? = null,
    )

    data class ResolverBackup(
        val kind: String? = null,
        val endpoint: String? = null,
        val credential: String? = null,
        val servers: String? = null,
        val enabled: Boolean? = null,
    )

    data class LxSourceBackup(
        val id: String? = null,
        val name: String? = null,
        val version: String? = null,
        val author: String? = null,
        val description: String? = null,
        val homepage: String? = null,
        val expirationTime: String? = null,
        val enabled: Boolean? = null,
        val file: String? = null,
        val script: String? = null,
    )
}
