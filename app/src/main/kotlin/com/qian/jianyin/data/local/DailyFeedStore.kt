package com.qian.jianyin

import android.content.Context
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.qian.jianyin.netease.NeteaseSongSearchResult
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * 每天生成一份的推荐内容缓存（个人日推 / 私人雷达）。
 *
 * 网易云的日推和雷达都是一天只生成一份，按自然日缓存可以避免切页、重启、重复刷新时的
 * 多余请求，也让「今天已经拿到的内容」在离线时仍可播放。
 */
object DailyFeedStore {
    const val FEED_DAILY = "daily_recommend"
    const val FEED_RADAR = "private_radar"

    private const val PREFS_NAME = "daily_feed_prefs"

    private val gson = Gson()
    private val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

    data class CachedFeed(
        val date: String,
        val songs: List<NeteaseSongSearchResult>
    )

    fun today(): String = dayFormat.format(Date())

    private fun dateKey(feed: String) = "${feed}_date"
    private fun songsKey(feed: String) = "${feed}_songs"

    /** 读取缓存，非当天或解析失败时返回 null */
    fun load(context: Context, feed: String): CachedFeed? {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val date = prefs.getString(dateKey(feed), null)?.takeIf { it.isNotBlank() } ?: return null
        if (date != today()) return null
        val json = prefs.getString(songsKey(feed), null)?.takeIf { it.isNotBlank() } ?: return null
        return try {
            val type = object : TypeToken<List<NeteaseSongSearchResult>>() {}.type
            val songs: List<NeteaseSongSearchResult> = gson.fromJson(json, type) ?: return null
            if (songs.isEmpty()) null else CachedFeed(date, songs)
        } catch (_: Exception) {
            null
        }
    }

    fun save(context: Context, feed: String, date: String, songs: List<NeteaseSongSearchResult>) {
        if (songs.isEmpty()) return
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(dateKey(feed), date)
            .putString(songsKey(feed), gson.toJson(songs))
            .apply()
    }

    fun clear(context: Context, feed: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit()
            .remove(dateKey(feed))
            .remove(songsKey(feed))
            .apply()
    }
}
