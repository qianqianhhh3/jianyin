package com.qian.jianyin

import android.app.Application
import android.util.Log
import com.qian.jianyin.netease.api.NeteaseApiService
import com.qian.jianyin.sync.PlaylistChangeSync
import com.tencent.bugly.crashreport.CrashReport

class JianYinApplication : Application() {
    
    companion object {
        private const val TAG = "JianYinApplication"
        private const val BUGLY_APP_ID = "81f8233059"
    }
    
    override fun onCreate() {
        super.onCreate()
        initBugly()
        // 歌单加歌/删歌同步回网易云账号：先初始化 cookie，再注册监听
        NeteaseApiService.init(this)
        PlaylistChangeSync.install(this)
    }
    
    private fun initBugly() {
        try {
            CrashReport.initCrashReport(
                applicationContext,
                BUGLY_APP_ID,
                BuildConfig.DEBUG
            )
            Log.d(TAG, "Bugly 初始化成功")
        } catch (e: Exception) {
            Log.e(TAG, "Bugly 初始化失败", e)
        }
    }
}
