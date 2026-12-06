package com.qian.jianyin

import android.os.Bundle
import android.net.Uri
import android.provider.Settings
import android.view.View
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Shape
import com.qian.jianyin.ui.CollectionDetailPage
import com.qian.jianyin.ui.CollectionTarget
import com.qian.jianyin.ui.components.MorphingPlayPauseButton
import com.qian.jianyin.ui.shapes.PlayButtonShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material.icons.outlined.*
import androidx.compose.material3.*
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.ButtonDefaults
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.*
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.*
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import coil.compose.rememberAsyncImagePainter
import coil.request.ImageRequest
import coil.ImageLoader
import coil.request.SuccessResult
import coil.decode.GifDecoder
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.LocalIndication
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import com.qian.jianyin.SongSource
import com.qian.jianyin.netease.NeteaseAlbumDetail
import com.qian.jianyin.netease.NeteaseArtistDetail
import com.qian.jianyin.netease.NeteaseSongSearchResult
import com.qian.jianyin.netease.api.NeteaseApiService
import com.qian.jianyin.ProgressBarStyle
import com.qian.jianyin.PlaylistQueueItem
import com.qian.jianyin.PlaylistDataStore
import com.qian.jianyin.UserSyncedPlaylist
import com.qian.jianyin.PlaylistSyncManager
import com.qian.jianyin.HomePlaylistInfo
import kotlin.math.cos
import kotlin.math.sin
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.BackEventCompat
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import com.qian.jianyin.ui.view.ShaderBackground
import android.util.Log
import android.app.Activity
import android.view.Window
import android.graphics.Color as AndroidColor
import android.graphics.drawable.BitmapDrawable
import android.widget.Toast
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import android.content.Intent
import android.content.Context
import java.io.File
import com.qian.jianyin.OnboardingManager
import com.qian.jianyin.OnboardingScreen
import com.qian.jianyin.playback.AudioPlaybackService
import com.qian.jianyin.HitokotoManager
import com.qian.jianyin.PermissionManager
import com.qian.jianyin.PermissionCheck
import com.qian.jianyin.VersionChecker
import com.qian.jianyin.VersionUpdate
import com.qian.jianyin.VersionUpdateDialog
import com.qian.jianyin.FirstDayDialog
import com.qian.jianyin.DownloadSettingsStore
import com.qian.jianyin.CacheManager
import com.qian.jianyin.PlaybackSettingsStore
import com.qian.jianyin.util.VibrationManager
import com.qian.jianyin.ui.JianYinTheme
import com.qian.jianyin.playback.DesktopLyricService
import com.qian.jianyin.playback.DesktopLyricSettings
import com.qian.jianyin.bili.BiliWebLoginHelper
import androidx.media3.common.util.UnstableApi
import dev.chrisbanes.haze.ExperimentalHazeApi
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.HazeStyle
import dev.chrisbanes.haze.HazeTint
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.hazeSource
import com.qian.jianyin.R
import androidx.compose.ui.res.painterResource

private fun getRandomPlaceholderId(): Int {
    val ids = listOf(R.drawable.miku_1, R.drawable.miku_2, R.drawable.miku_3, R.drawable.miku_4, R.drawable.miku_5, R.drawable.miku_6, R.drawable.miku_7, R.drawable.miku_8, R.drawable.miku_9)
    return ids.random()
}

@UnstableApi

/**
 * 导航项数据类
 * 用于底部导航栏的导航项
 * @property label 导航项标签
 * @property selectedIcon 选中状态的图标
 * @property unselectedIcon 未选中状态的图标
 */
data class NavItem(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
)

/**
 * 启动统一的音频播放服务
 * 不再需要单独的保活 Worker —— 前台服务本身就提供了保活能力
 * @param context 上下文
 */
private fun startAudioPlaybackService(context: Context) {
    try {
        val intent = Intent(context, AudioPlaybackService::class.java)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            context.startForegroundService(intent)
        } else {
            context.startService(intent)
        }
        Log.d("MainActivity", "音频播放服务已启动")
    } catch (e: Exception) {
        Log.e("MainActivity", "启动音频播放服务失败", e)
    }
}

/**
 * 主活动类
 * 应用的入口点，负责初始化和 UI 渲染
 */
class MainActivity : ComponentActivity() {
    // 用于存储文件夹选择的结果
    var folderUriCallback: ((Uri) -> Unit)? = null
    // 用于存储下载路径选择的结果（SAF授权）
    var downloadPathCallback: ((Uri) -> Unit)? = null
    // 用于存储 ViewModel 引用，以便在 onActivityResult 中使用
    private var viewModel: MusicViewModel? = null
    // 待处理的音频 URI（viewModel 初始化前收到）
    private var pendingAudioUri: Uri? = null
    // 用于 B 站登录的 ActivityResultLauncher
    private lateinit var biliLoginLauncher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>
    // 用于网易云登录的 ActivityResultLauncher
    private lateinit var neteaseLoginLauncher: androidx.activity.result.ActivityResultLauncher<android.content.Intent>

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleIntent(intent)
    }

    private fun handleIntent(intent: android.content.Intent) {
        if (intent.action == android.content.Intent.ACTION_VIEW) {
            val uri = intent.data
            if (uri != null) {
                Log.d("MainActivity", "handleIntent: 收到音频文件 intent: $uri")
                // 无论是否设置为默认播放器，都处理外部打开请求
                // 用户从文件管理器选择用本应用打开，就应该播放
                if (viewModel != null) {
                    viewModel?.playExternalAudio(uri)
                } else {
                    pendingAudioUri = uri
                }
            }
        }
    }
    
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // 记录应用启动（用户统计）
        val userStats = UserStatsManager(this)
        userStats.recordAppOpen()
        val isFirstDay = userStats.isFirstDay() && !userStats.isMilestoneShown("first_day")
        val consecutiveDays = userStats.getConsecutiveDays()
        val isWeekMilestone = consecutiveDays == 7 && !userStats.isMilestoneShown("week")
        val isMonthMilestone = consecutiveDays == 30 && !userStats.isMilestoneShown("month")
        val isYearMilestone = consecutiveDays == 365 && !userStats.isMilestoneShown("year")
        
        // 初始化网易云 API
        com.qian.jianyin.netease.api.NeteaseApiService.init(this)
        
        // 初始化 B 站登录的 ActivityResultLauncher
        biliLoginLauncher = registerForActivityResult(
            object : androidx.activity.result.contract.ActivityResultContract<android.content.Intent, String?>() {
                override fun createIntent(context: android.content.Context, input: android.content.Intent): android.content.Intent {
                    return input
                }

                override fun parseResult(resultCode: Int, intent: android.content.Intent?): String? {
                    if (resultCode == android.app.Activity.RESULT_OK) {
                        val cookieJson = intent?.getStringExtra(com.qian.jianyin.bili.BiliWebLoginHelper.Companion.RESULT_COOKIE)
                        Log.d("BiliLogin", "parseResult: 收到Cookie JSON: $cookieJson")
                        return cookieJson
                    }
                    Log.d("BiliLogin", "parseResult: 登录失败，resultCode: $resultCode")
                    return null
                }
            }
        ) { json ->
            Log.d("BiliLogin", "回调: 收到JSON: $json")
            if (json != null) {
                try {
                    val biliApi = com.qian.jianyin.bili.BiliApi.getInstance(this)
                    Log.d("BiliLogin", "回调: 调用saveCookiesFromJson")
                    val saved = biliApi.saveCookiesFromJson(json)
                    Log.d("BiliLogin", "回调: saveCookiesFromJson结果: $saved")
                    if (saved) {
                            android.widget.Toast.makeText(
                                this,
                                "登录成功",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                            lifecycleScope.launch {
                                Log.d("BiliLogin", "回调: 验证登录状态")
                                val loginValid = viewModel?.validateBiliLogin()
                                if (loginValid == true) {
                                    Log.d("BiliLogin", "回调: 开始同步 B 站歌单")
                                    val playlists = viewModel?.syncBiliPlaylists()
                                    if (playlists != null && playlists.isNotEmpty()) {
                                        Log.d("BiliLogin", "回调: 同步到 ${playlists.size} 个 B 站收藏")
                                        android.widget.Toast.makeText(
                                            this@MainActivity,
                                            "已获取到 ${playlists.size} 个收藏",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                        // 触发歌单更新，通知 UI 刷新
                                        viewModel?.playlistUpdateTrigger?.intValue = (viewModel?.playlistUpdateTrigger?.intValue ?: 0) + 1
                                    } else {
                                        Log.d("BiliLogin", "回调: 未同步到 B 站收藏")
                                        android.widget.Toast.makeText(
                                            this@MainActivity,
                                            "未获取到收藏",
                                            android.widget.Toast.LENGTH_SHORT
                                        ).show()
                                    }
                                }
                            }
                        } else {
                            android.widget.Toast.makeText(
                                this,
                                "保存登录信息失败",
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                } catch (e: Exception) {
                    Log.e("BiliLogin", "回调: 保存Cookie时发生异常", e)
                    android.widget.Toast.makeText(
                        this,
                        "保存登录信息失败: ${e.message}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                Log.d("BiliLogin", "回调: 收到null JSON")
            }
        }

        // 初始化网易云登录的 ActivityResultLauncher
        neteaseLoginLauncher = registerForActivityResult(
            object : androidx.activity.result.contract.ActivityResultContract<android.content.Intent, String?>() {
                override fun createIntent(context: android.content.Context, input: android.content.Intent): android.content.Intent {
                    return input
                }

                override fun parseResult(resultCode: Int, intent: android.content.Intent?): String? {
                    if (resultCode == android.app.Activity.RESULT_OK) {
                        val cookieJson = intent?.getStringExtra(com.qian.jianyin.netease.NeteaseWebLoginActivity.RESULT_COOKIE_MAP_JSON)
                        Log.d("NeteaseLogin", "parseResult: 收到Cookie JSON: $cookieJson")
                        return cookieJson
                    }
                    Log.d("NeteaseLogin", "parseResult: 登录失败，resultCode: $resultCode")
                    return null
                }
            }
        ) { json ->
            Log.d("NeteaseLogin", "回调: 收到JSON: $json")
            if (json != null) {
                try {
                    val cookieMap = org.json.JSONObject(json)
                    val cookies = mutableMapOf<String, String>()
                    val keys = cookieMap.keys()
                    while (keys.hasNext()) {
                        val key = keys.next()
                        cookies[key] = cookieMap.getString(key)
                    }
                    val ok = com.qian.jianyin.netease.api.NeteaseApiService.setCookies(cookies)
                    if (ok) {
                        android.widget.Toast.makeText(this, "网易云登录成功", android.widget.Toast.LENGTH_SHORT).show()
                        lifecycleScope.launch {
                            Log.d("NeteaseLogin", "开始同步网易云歌单")
                            val synced = viewModel?.syncNeteaseUserPlaylists()
                            val merged = viewModel?.lastFavoritesMergeCount?.intValue ?: 0
                            val msg = when {
                                synced == null -> "同步失败"
                                merged > 0 -> "已同步 ${merged} 首"
                                else -> "同步完成"
                            }
                            android.widget.Toast.makeText(
                                this@MainActivity,
                                msg,
                                android.widget.Toast.LENGTH_SHORT
                            ).show()
                        }
                    } else {
                        android.widget.Toast.makeText(this, "Cookie 验证失败，请重新登录", android.widget.Toast.LENGTH_SHORT).show()
                    }
                } catch (e: Exception) {
                    Log.e("NeteaseLogin", "回调: 保存Cookie时发生异常", e)
                    android.widget.Toast.makeText(
                        this,
                        "保存登录信息失败: ${e.message}",
                        android.widget.Toast.LENGTH_SHORT
                    ).show()
                }
            } else {
                Log.d("NeteaseLogin", "回调: 收到null JSON")
            }
        }
        
        // 初始化 Coil ImageLoader 以支持 GIF
        val imageLoader = coil.ImageLoader.Builder(this)
            .components {
                add(coil.decode.GifDecoder.Factory())
            }
            .build()
        coil.Coil.setImageLoader(imageLoader)
        
        // MediaSessionManager 由 MusicViewModel 初始化，回调在 setContent 内部设置
        startAudioPlaybackService(this)
        
        // 启动时获取一言
        lifecycleScope.launch {
            HitokotoManager.getHitokotoAndShow(this@MainActivity)
        }

        // 旧版公共下载目录缓存迁移到应用私有目录（内部已切 IO 线程）
        lifecycleScope.launch {
            CacheManager.migrateLegacyCache(this@MainActivity)
        }

        handleIntent(intent)

        setContent {
            val context = LocalContext.current
            DownloadSettingsStore.initDarkMode(context)
            DownloadSettingsStore.initFadeEnabled(context)
            DownloadSettingsStore.initFadeCurve(context)
            DownloadSettingsStore.initThemeSource(context)
            DownloadSettingsStore.initSeedColor(context)
            DownloadSettingsStore.initVibrationEnabled(context)
            val onboardingManager = remember { OnboardingManager(context) }
            val isFirstLaunch = remember { mutableStateOf(onboardingManager.isFirstLaunch()) }
            
            // 版本更新相关状态
            val showVersionUpdateDialog = remember { mutableStateOf(false) }
            val versionUpdate = remember { mutableStateOf<VersionUpdate?>(null) }
            
            // 第一天弹窗状态
            val showFirstDayDialog = remember { mutableStateOf(isFirstDay) }
            
            // 连续一周弹窗状态
            val showWeekDialog = remember { mutableStateOf(isWeekMilestone) }
            
            // 连续一月弹窗状态
            val showMonthDialog = remember { mutableStateOf(isMonthMilestone) }
            
            // 连续一年弹窗状态
            val showYearDialog = remember { mutableStateOf(isYearMilestone) }
            
            JianYinTheme {
                if (isFirstLaunch.value) {
                    OnboardingScreen(onComplete = {
                        onboardingManager.markAsCompleted()
                        isFirstLaunch.value = false
                    })
                } else {
                    val vm: MusicViewModel = viewModel() // 获取 ViewModel 实例
                    // 保存 ViewModel 引用到成员变量
                    viewModel = vm

    // 处理待播放的音频 URI
                    LaunchedEffect(Unit) {
                        pendingAudioUri?.let { uri ->
                            Log.d("MainActivity", "处理待播放音频: $uri")
                            vm.playExternalAudio(uri)
                            pendingAudioUri = null
                        }
                    }

                    // 在这里设置 MediaSessionManager 的回调
                    val mediaSessionManager = remember { MediaSessionManager.getInstance(context) }
                    
                    DisposableEffect(vm) {
                        val token = mediaSessionManager.attachControlCallback(object : MediaSessionManager.MediaControlCallback {
                            override fun onPlay() {
                                Log.d("MediaSession", "回调: 播放")
                                vm.play()
                            }
                            override fun onPause() {
                                Log.d("MediaSession", "回调: 暂停")
                                vm.pause()
                            }
                            override fun onNext() {
                                Log.d("MediaSession", "回调: 下一首")
                                vm.nextSong()
                            }
                            override fun onPrevious() {
                                Log.d("MediaSession", "回调: 上一首")
                                vm.previousSong()
                            }
                            override fun onStop() {
                                Log.d("MediaSession", "回调: 停止")
                                vm.pause()
                            }
                            override fun onSeekTo(position: Long) {
                                Log.d("MediaSession", "回调: 跳转到 $position")
                                vm.seekTo(position)
                            }
                        })
                        onDispose {
                            mediaSessionManager.detachControlCallback(token)
                        }
                    }
                    
                    // 版本检查
                    LaunchedEffect(Unit) {
                        val versionChecker = VersionChecker(context)
                        val update = versionChecker.checkForUpdates()
                        if (update != null) {
                            versionUpdate.value = update
                            showVersionUpdateDialog.value = true
                        }
                    }
                    
                    MainScreenFramework(vm)
                    
                    // 版本更新弹窗
                    VersionUpdateDialog(
                        isVisible = showVersionUpdateDialog.value,
                        versionUpdate = versionUpdate.value,
                        onDismissRequest = {
                            showVersionUpdateDialog.value = false
                        }
                    )
                    
                    // 第一天弹窗
                    FirstDayDialog(
                        isVisible = showFirstDayDialog.value,
                        onDismissRequest = {
                            showFirstDayDialog.value = false
                            userStats.markMilestoneShown("first_day")
                        }
                    )
                    
                    // 连续一周弹窗
                    FirstDayDialog(
                        isVisible = showWeekDialog.value,
                        title = "连续启动一周",
                        content = "你已经连续启动一周了！good",
                        onDismissRequest = {
                            showWeekDialog.value = false
                            userStats.markMilestoneShown("week")
                        }
                    )
                    
                    // 连续一月弹窗
                    FirstDayDialog(
                        isVisible = showMonthDialog.value,
                        title = "连续启动一个月",
                        content = "你已经连续启动一个月了！坚持就是胜利",
                        onDismissRequest = {
                            showMonthDialog.value = false
                            userStats.markMilestoneShown("month")
                        }
                    )
                    
                    // 连续一年弹窗
                    FirstDayDialog(
                        isVisible = showYearDialog.value,
                        title = "连续启动一年",
                        content = "你已经连续启动一年了！太强了",
                        onDismissRequest = {
                            showYearDialog.value = false
                            userStats.markMilestoneShown("year")
                        }
                    )
                }
            }
        }
    }
    
    // 处理活动结果，特别是文件夹选择器的结果
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 1001 && resultCode == RESULT_OK) {
            data?.data?.let {
                folderUriCallback?.invoke(it)
            }
        } else if (requestCode == 1002 && resultCode == RESULT_OK) {
            data?.data?.let {lrcUri ->
                // 读取 LRC 文件内容
                contentResolver.openInputStream(lrcUri)?.use {inputStream ->
                    val lrcContent = inputStream.bufferedReader().use { it.readText() }
                    // 将 LRC 内容传递给音乐播放器
                    viewModel?.setLyrics(lrcContent)
                    // 持久化保存歌词
                    viewModel?.currentSong?.value?.url?.let { songUrl ->
                        SongCustomDataStore.saveLyrics(this, songUrl, lrcContent)
                    }
                    Toast.makeText(this, "已加载歌词文件", Toast.LENGTH_SHORT).show()
                }
            }
        } else if (requestCode == 1003 && resultCode == RESULT_OK) {
            data?.data?.let {coverUri ->
                // 方案B：拷贝文件到App私有目录（更稳妥）
                val contentResolver = applicationContext.contentResolver
                val inputStream = contentResolver.openInputStream(coverUri)
                if (inputStream != null) {
                    try {
                        // 创建封面存储目录
                        val coverDir = File(filesDir, "custom_covers")
                        if (!coverDir.exists()) {
                            coverDir.mkdirs()
                        }
                        // 生成唯一的文件名
                        val songUrl = viewModel?.currentSong?.value?.url ?: ""
                        val fileName = "cover_${songUrl.hashCode()}_${System.currentTimeMillis()}.jpg"
                        val coverFile = File(coverDir, fileName)
                        // 拷贝文件
                        inputStream.use { input ->
                            coverFile.outputStream().use { output ->
                                input.copyTo(output)
                            }
                        }
                        val finalPath = coverFile.absolutePath
                        // 保存并更新
                        viewModel?.currentSong?.value?.url?.let { songUrl ->
                            SongCustomDataStore.saveCover(this, songUrl, finalPath)
                        }
                        viewModel?.setCover(finalPath)
                        Toast.makeText(this, "已加载封面", Toast.LENGTH_SHORT).show()
                    } catch (e: Exception) {
                        Log.e("MainActivity", "保存封面失败", e)
                        Toast.makeText(this, "保存封面失败", Toast.LENGTH_SHORT).show()
                    } finally {
                        inputStream.close()
                    }
                }
            }
        } else if (requestCode == 1004 && resultCode == RESULT_OK) {
            // SAF下载路径选择
            data?.data?.let {uri ->
                // 持久化授权
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
                downloadPathCallback?.invoke(uri)
            }
        }
    }
    
    // 启动 B 站登录
    fun startBiliLogin() {
        BiliWebLoginHelper.startLoginWithExistingLauncher(this, biliLoginLauncher)
    }

    // 启动网易云登录
    fun startNeteaseLogin() {
        val intent = android.content.Intent(this, com.qian.jianyin.netease.NeteaseWebLoginActivity::class.java)
        neteaseLoginLauncher.launch(intent)
    }
    
    private val requestOverlayPermissionLauncher = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult()
    ) {
        val granted = checkOverlayPermission()
        Log.d("DesktopLyric", "requestOverlayPermission result: isGranted=$granted")
        if (granted) {
            Log.d("DesktopLyric", "Permission granted, starting lyric service")
            startDesktopLyricService()
            overlayPermissionCallback?.invoke(true)
        } else {
            Log.d("DesktopLyric", "Permission denied")
            overlayPermissionCallback?.invoke(false)
        }
    }
    
    // 悬浮窗权限请求回调
    private var overlayPermissionCallback: ((Boolean) -> Unit)? = null
    
    /**
     * 请求悬浮窗权限（带回调）
     */
    fun requestOverlayPermission(callback: (Boolean) -> Unit) {
        overlayPermissionCallback = callback
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            if (!checkOverlayPermission()) {
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    Uri.parse("package:$packageName")
                )
                requestOverlayPermissionLauncher.launch(intent)
            } else {
                callback(true)
            }
        } else {
            callback(true)
        }
    }
    
    /**
     * 启动桌面歌词服务
     */
    fun startDesktopLyricService() {
        Log.d("DesktopLyric", "startDesktopLyricService called")
        try {
            startService(Intent(this, DesktopLyricService::class.java))
            Log.d("DesktopLyric", "Service started successfully")
            
            // 立即更新歌词
            val lyrics = viewModel?.currentLrc
            val index = viewModel?.currentLineIndex?.intValue ?: 0
            Log.d("DesktopLyric", "Updating lyric: lyrics.size=${lyrics?.size ?: 0}, index=$index")
            lyrics?.let {
                DesktopLyricService.updateLyric(it, index)
            }
        } catch (e: Exception) {
            Log.e("DesktopLyric", "启动桌面歌词服务失败", e)
            Toast.makeText(this, "启动桌面歌词失败", Toast.LENGTH_SHORT).show()
        }
    }
    
    /**
     * 停止桌面歌词服务
     */
    fun stopDesktopLyricService() {
        try {
            stopService(Intent(this, DesktopLyricService::class.java))
        } catch (e: Exception) {
            Log.e("MainActivity", "停止桌面歌词服务失败", e)
        }
    }
    
    /**
     * 检查悬浮窗权限
     */
    fun checkOverlayPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            android.provider.Settings.canDrawOverlays(this)
        } else {
            true
        }
    }

    /**
     * 返回键：不拦截，让系统播放回家的预见式返回动画后回到后台
     * 前提：无其他 OnBackPressedCallback 启用时才会走到这里
     */
    override fun onBackPressed() {
        moveTaskToBack(true)
    }
}

/**
 * 切换桌面歌词开关
 */
fun toggleDesktopLyric(
    context: Context,
    vm: MusicViewModel,
    isEnabled: androidx.compose.runtime.MutableState<Boolean>
) {
    Log.d("DesktopLyric", "toggleDesktopLyric called, current state: ${isEnabled.value}")
    
    if (isEnabled.value) {
        // 关闭桌面歌词
        Log.d("DesktopLyric", "Closing desktop lyric")
        (context as? MainActivity)?.stopDesktopLyricService()
        isEnabled.value = false
        Toast.makeText(context, "已关闭桌面歌词", Toast.LENGTH_SHORT).show()
        Log.d("DesktopLyric", "Desktop lyric closed")
    } else {
        // 开启桌面歌词
        Log.d("DesktopLyric", "Opening desktop lyric")
        if (context is MainActivity) {
            Log.d("DesktopLyric", "Checking overlay permission...")
            context.requestOverlayPermission { granted ->
                Log.d("DesktopLyric", "Permission result: $granted")
                if (granted) {
                    context.startDesktopLyricService()
                    isEnabled.value = true
                    // 立即更新歌词
                    DesktopLyricService.updateLyric(vm.currentLrc, vm.currentLineIndex.intValue)
                    Toast.makeText(context, "已开启桌面歌词", Toast.LENGTH_SHORT).show()
                    Log.d("DesktopLyric", "Desktop lyric opened successfully")
                } else {
                    Log.d("DesktopLyric", "Permission denied, cannot open lyric")
                }
            }
        } else {
            Log.d("DesktopLyric", "Context is not MainActivity")
        }
    }
}

/**
 * 音乐进度滑块
 * 用于显示和控制音乐播放进度
 * @param vm 音乐视图模型
 * @param style 样式参数，默认为 0
 */
@Composable
fun MusicSlider(vm: MusicViewModel) {
    val pos = vm.currentPosition.longValue.toFloat()
    val total = vm.totalDuration.longValue.coerceAtLeast(1L).toFloat()
    val colorScheme = MaterialTheme.colorScheme
    val primaryColor = colorScheme.primary
    val progress = (pos / total).coerceIn(0f, 1f)
    
    when (vm.progressBarStyle.value) {
        ProgressBarStyle.DEFAULT -> {
            // 默认样式
            Slider(
                value = pos.coerceIn(0f, total),
                onValueChange = { vm.seekTo(it.toLong()) },
                valueRange = 0f..total,
                colors = SliderDefaults.colors(
                    thumbColor = primaryColor,
                    activeTrackColor = primaryColor,
                    inactiveTrackColor = primaryColor.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth()
            )
        }
        ProgressBarStyle.ROUND -> {
            // 圆条样式
            Slider(
                value = pos.coerceIn(0f, total),
                onValueChange = { vm.seekTo(it.toLong()) },
                valueRange = 0f..total,
                colors = SliderDefaults.colors(
                    thumbColor = primaryColor,
                    activeTrackColor = primaryColor,
                    inactiveTrackColor = primaryColor.copy(alpha = 0.3f)
                ),
                modifier = Modifier.fillMaxWidth().height(8.dp)
            )
        }
        ProgressBarStyle.WAVY -> {
            // 流动波浪样式：已播放段是一条向前滚动的波浪，暂停/拖动时收平
            WavyProgressSlider(vm)
        }
        ProgressBarStyle.AUDIO -> {
            // 音频波形图样式 - 固定波形高度
            Box(modifier = Modifier.fillMaxWidth().height(24.dp)) {
                // 生成固定的波形高度数组
                val waveHeights = remember {
                    List(31) { (4 + (Math.random() * 16)).dp }
                }
                
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                    for (i in 0..30) {
                        val barHeight = if (i / 30f < progress) {
                            // 使用固定的波形高度
                            waveHeights[i]
                        } else {
                            4.dp
                        }
                        Box(
                            modifier = Modifier
                                .width(2.dp)
                                .height(barHeight)
                                .clip(RoundedCornerShape(1.dp))
                                .background(if (i / 30f < progress) primaryColor else primaryColor.copy(alpha = 0.3f))
                                .align(Alignment.CenterVertically)
                        )
                    }
                }
                // 优化点击和拖动事件，实现点击和拖动跳转进度
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(Unit) {
                            detectTapGestures {
                                val width = size.width
                                val clickProgress = (it.x / width).coerceIn(0f, 1f)
                                val newPosition = (clickProgress * total).toLong()
                                vm.seekTo(newPosition)
                            }
                        }
                        .pointerInput(Unit) {
                            detectDragGestures {change, _ ->
                                val width = size.width
                                val dragProgress = (change.position.x / width).coerceIn(0f, 1f)
                                val newPosition = (dragProgress * total).toLong()
                                vm.seekTo(newPosition)
                            }
                        }
                )
            }
        }
    }
}

/**
 * 进度条样式选项行
 * 左侧样式预览、中间名称、右侧单选指示，选中时用主色容器高亮
 */
@Composable
private fun ProgressStyleOption(
    title: String,
    style: ProgressBarStyle,
    selected: Boolean,
    onSelect: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onSelect)
            .background(
                if (selected) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.6f)
                else Color.Transparent
            )
            .heightIn(min = 56.dp)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        ProgressStylePreview(style = style, selected = selected)
        Text(
            text = title,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary,
                unselectedColor = MaterialTheme.colorScheme.onSurfaceVariant
            )
        )
    }
}

/**
 * 播放列表页
 * 参考 Cirro 的队列面板：分「播放历史」与「继续播放」两段，当前曲的封面右下角叠播放跳动条，
 * 不显示序号；整页只占据播放器的歌词位置，背景与底部控件保持原样
 */
@Composable
private fun QueuePage(vm: MusicViewModel) {
    val queue = vm.playQueue
    val current = vm.currentSong.value
    val currentIndex = remember(queue, current) {
        if (current == null) -1 else queue.indexOfFirst { it == current }
    }
    val listState = rememberLazyListState()
    LaunchedEffect(currentIndex, queue.size) {
        if (currentIndex > 0 && queue.isNotEmpty()) {
            runCatching { listState.scrollToItem(currentIndex) }
        }
    }

    // 历史按倒序展示，最近播过的排在最上面
    val history = remember(queue, currentIndex) {
        if (currentIndex <= 0) emptyList() else queue.take(currentIndex).reversed()
    }
    val upcoming = remember(queue, currentIndex) {
        if (currentIndex < 0) queue else queue.drop(currentIndex)
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(top = 8.dp, bottom = 4.dp)
    ) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                // 与歌词页同一款上下边缘渐隐
                .verticalEdgeFade(fadeHeight = 72.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            contentPadding = PaddingValues(top = 20.dp, bottom = 20.dp)
        ) {
            if (history.isNotEmpty()) {
                item(key = "header_history") {
                    QueueSectionHeader("播放历史", "${history.size} 首")
                }
                itemsIndexed(history, key = { index, s -> "history_${index}_${s.id.ifBlank { s.url }}" }) { _, s ->
                    QueuePageRow(
                        song = s,
                        isCurrent = false,
                        onClick = { playQueueSong(vm, s) },
                        onRemove = { vm.removeFromQueue(s) }
                    )
                }
            }
            item(key = "header_upcoming") {
                QueueSectionHeader("继续播放", "${upcoming.size} 首")
            }
            itemsIndexed(upcoming, key = { index, s -> "queue_${index}_${s.id.ifBlank { s.url }}" }) { _, s ->
                val isPlayingRow = s == current
                QueuePageRow(
                    song = s,
                    isCurrent = isPlayingRow,
                    onClick = { playQueueSong(vm, s) },
                    onRemove = { vm.removeFromQueue(s) }
                )
            }
        }
    }
}

/**
 * 拦截整层的指针事件
 * 覆盖层显示时用它把点击、滑动、多指手势都挡住，避免穿透到底下的页面
 */
private fun Modifier.consumePointerEvents(): Modifier = this.pointerInput(Unit) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
            event.changes.forEach { change -> change.consume() }
        }
    }
}

/** 队列里点歌：按音源分派，网络歌曲先解析可用链接 */
private fun playQueueSong(vm: MusicViewModel, song: Song) {
    if (song.source == SongSource.NETEASE) {
        vm.playNeteaseSong(song)
    } else {
        vm.playSong(song)
    }
}

/** 队列分段标题 */
@Composable
private fun QueueSectionHeader(title: String, subtitle: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 4.dp, top = 14.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = title,
            color = MaterialTheme.colorScheme.onSurface,
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.weight(1f))
        Text(
            text = subtitle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            fontSize = 12.sp
        )
    }
}

/** 队列单行：封面 + 歌名/歌手，当前曲在封面角上显示跳动条 */
@Composable
private fun QueuePageRow(
    song: Song,
    isCurrent: Boolean,
    onClick: () -> Unit,
    onRemove: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isCurrent) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .heightIn(min = 60.dp)
            .padding(start = 8.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
        ) {
            AsyncImage(
                model = song.pic,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
                error = painterResource(id = getRandomPlaceholderId())
            )
            if (isCurrent) {
                // 播放跳动条叠加在封面右下角
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(3.dp)
                        .size(16.dp)
                        .clip(RoundedCornerShape(6.dp))
                        .background(Color.Black.copy(alpha = 0.45f)),
                    contentAlignment = Alignment.Center
                ) {
                    PlayingBars(
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.width(9.dp).height(9.dp)
                    )
                }
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = song.name,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontSize = 15.sp,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = song.artist,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        CompactIconButton(size = 34.dp, onClick = onRemove) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = "移出播放列表",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

/** 三根起伏的小竖条，用作当前曲的播放指示 */
@Composable
private fun PlayingBars(color: Color, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "queuePlayingBars")
    val weights = (0 until 3).map { index ->
        transition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 420 + index * 120, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "bar$index"
        )
    }
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        weights.forEach { value ->
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight(value.value)
                    .clip(RoundedCornerShape(1.dp))
                    .background(color)
            )
        }
    }
}

/**
 * 进度条样式的小预览
 * 与播放器里的实际绘制保持一致，作为样式选择卡的视觉说明
 */
@Composable
private fun ProgressStylePreview(style: ProgressBarStyle, selected: Boolean) {
    val active = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
    val track = active.copy(alpha = 0.28f)
    Canvas(modifier = Modifier.width(56.dp).height(20.dp)) {
        val w = size.width
        val mid = size.height / 2f
        when (style) {
            ProgressBarStyle.DEFAULT -> {
                drawLine(track, Offset(0f, mid), Offset(w, mid), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawLine(active, Offset(0f, mid), Offset(w * 0.55f, mid), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
                drawCircle(active, radius = 4.5.dp.toPx(), center = Offset(w * 0.55f, mid))
            }
            ProgressBarStyle.ROUND -> {
                val h = 6.dp.toPx()
                val r = CornerRadius(h / 2f, h / 2f)
                drawRoundRect(track, topLeft = Offset(0f, mid - h / 2f), size = Size(w, h), cornerRadius = r)
                drawRoundRect(active, topLeft = Offset(0f, mid - h / 2f), size = Size(w * 0.55f, h), cornerRadius = r)
            }
            ProgressBarStyle.AUDIO -> {
                val count = 9
                val step = w / count
                repeat(count) { i ->
                    val played = i / count.toFloat() < 0.55f
                    val barHeight = (4f + (i % 3) * 3f).dp.toPx()
                    drawRoundRect(
                        color = if (played) active else track,
                        topLeft = Offset(i * step + step / 4f, mid - barHeight / 2f),
                        size = Size(2.5.dp.toPx(), barHeight),
                        cornerRadius = CornerRadius(1.25.dp.toPx(), 1.25.dp.toPx())
                    )
                }
            }
            ProgressBarStyle.WAVY -> {
                val path = Path()
                var x = 0f
                val amp = 3.dp.toPx()
                val wavelength = 16.dp.toPx()
                var first = true
                while (x <= w * 0.55f) {
                    val y = mid + sin((x / wavelength) * 2f * Math.PI.toFloat()) * amp
                    if (first) { path.moveTo(x, y); first = false } else path.lineTo(x, y)
                    x += 1.5.dp.toPx()
                }
                drawPath(path, active, style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
                drawLine(track, Offset(w * 0.55f, mid), Offset(w, mid), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
            }
        }
    }
}

/**
 * 流动波浪进度条
 * 参考 Cirro 的 WavyLinearProgress：已播放部分是向前滚动的波浪，暂停或拖动时收成直线，
 * 未播放部分保持细直线，位置头是一根圆角竖条
 * @param vm 音乐视图模型
 */
@Composable
private fun WavyProgressSlider(vm: MusicViewModel) {
    val pos = vm.currentPosition.longValue.toFloat()
    val total = vm.totalDuration.longValue.coerceAtLeast(1L).toFloat()
    val progress = (pos / total).coerceIn(0f, 1f)
    val isPlaying = vm.isPlaying.value
    val activeColor = MaterialTheme.colorScheme.primary
    val trackColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
    val headColor = MaterialTheme.colorScheme.primary

    // 波浪相位只在绘制阶段读写，避免每帧重组
    val phase = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (!isPlaying) return@LaunchedEffect
        var previous = 0L
        while (true) {
            withFrameNanos { now ->
                if (previous != 0L) {
                    val seconds = (now - previous) / 1_000_000_000f
                    phase.floatValue += seconds * 2.2f
                }
                previous = now
            }
        }
    }

    // 暂停/拖动时波幅收平
    val amplitudeScale by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing),
        label = "wavyAmplitude"
    )

    Canvas(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .pointerInput(total) {
                detectTapGestures { offset ->
                    val fraction = (offset.x / size.width).coerceIn(0f, 1f)
                    vm.seekTo((fraction * total).toLong())
                }
            }
            .pointerInput(total) {
                detectDragGestures { change, _ ->
                    val fraction = (change.position.x / size.width).coerceIn(0f, 1f)
                    vm.seekTo((fraction * total).toLong())
                }
            }
    ) {
        val stroke = 4.dp.toPx()
        val cap = stroke / 2f
        val left = cap
        val right = (size.width - cap).coerceAtLeast(left)
        val head = left + progress * (right - left)
        val midY = size.height / 2f
        val amplitude = 4.5.dp.toPx() * amplitudeScale
        val wavelength = 40.dp.toPx()

        // 轨道：细直线
        drawLine(
            color = trackColor,
            start = Offset(head, midY),
            end = Offset(right, midY),
            strokeWidth = stroke,
            cap = StrokeCap.Round
        )

        // 已播放段：正弦波浪
        if (head > left + 0.5f) {
            val path = Path()
            val step = 2.dp.toPx()
            var x = left
            var first = true
            while (x < head) {
                val angle = (x / wavelength) * 2f * Math.PI.toFloat() + phase.floatValue
                val y = midY + sin(angle) * amplitude
                if (first) {
                    path.moveTo(x, y)
                    first = false
                } else {
                    path.lineTo(x, y)
                }
                x += step
            }
            val endAngle = (head / wavelength) * 2f * Math.PI.toFloat() + phase.floatValue
            path.lineTo(head, midY + sin(endAngle) * amplitude)
            drawPath(
                path = path,
                color = activeColor,
                style = Stroke(width = stroke, cap = StrokeCap.Round)
            )
        }

        // 位置头：圆角竖条
        drawRoundRect(
            color = headColor,
            topLeft = Offset(head - 2.dp.toPx(), midY - 10.dp.toPx()),
            size = Size(width = 4.dp.toPx(), height = 20.dp.toPx()),
            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
        )
    }
}

/**
 * 直线波浪进度条组件
 * 基于默认样式，播放后的部分显示波浪效果
 * @param progress 进度值 (0f-1f)
 * @param modifier 修饰符
 * @param waveColor 波浪颜色
 * @param trackColor 轨道颜色
 * @param waveStrokeWidth 波浪笔触宽度
 * @param trackStrokeWidth 轨道笔触宽度
 */
@Composable
fun LinearWavyProgressIndicator(
    progress: Float,
    modifier: Modifier = Modifier,
    waveColor: Color = MaterialTheme.colorScheme.primary,
    trackColor: Color = MaterialTheme.colorScheme.secondaryContainer,
    waveStrokeWidth: Dp = 4.dp,
    trackStrokeWidth: Dp = 4.dp
) {
    // 复用 Path 对象，避免重组时的重建导致内存抖动
    val wavePath = remember { Path() }

    val density = LocalDensity.current
    // 将 Dp 转为 Px
    val waveStrokeWidthPx = with(density) { waveStrokeWidth.toPx() }

    Box(modifier = modifier) {
        // 基础进度条（轨道）
        LinearProgressIndicator(
            progress = { 1f },
            color = trackColor,
            trackColor = trackColor,
            modifier = Modifier.fillMaxWidth().height(4.dp)
        )
        
        // 波浪效果（播放后的部分）
        Canvas(modifier = Modifier.fillMaxWidth().height(8.dp)) {
            val width = size.width
            val height = size.height
            val centerY = height / 2f
            
            // 波浪参数
            val waveHeight = 3.dp.toPx()
            val waveLength = 15.dp.toPx()
            
            // --- 绘制波浪 --- 
            wavePath.rewind()
            val waveEndX = width * progress
            
            // 生成波浪路径
            for (x in 0..waveEndX.toInt() step 2) {
                val y = centerY + waveHeight * sin((x / waveLength) * 2 * Math.PI).toFloat()
                if (x == 0) {
                    wavePath.moveTo(x.toFloat(), y)
                } else {
                    wavePath.lineTo(x.toFloat(), y)
                }
            }
            drawPath(
                path = wavePath,
                color = waveColor,
                style = Stroke(width = waveStrokeWidthPx, cap = StrokeCap.Round)
            )
        }
    }
}

/**
 * 单选按钮行组件
 * 用于在弹窗中显示单选选项
 * @param text 选项文本
 * @param selected 是否选中
 * @param onSelect 选中回调
 */
@Composable
fun RadioButtonRow(text: String, selected: Boolean, onSelect: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onSelect() }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(
            selected = selected,
            onClick = onSelect,
            colors = RadioButtonDefaults.colors(
                selectedColor = MaterialTheme.colorScheme.primary
            )
        )
        Spacer(Modifier.width(12.dp))
        Text(
            text = text,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}

/**
 * 主界面框架
 * 包含底部导航栏和页面切换逻辑
 * @param vm 音乐视图模型
 */
@OptIn(androidx.compose.animation.ExperimentalAnimationApi::class)
@Composable
fun MainScreenFramework(vm: MusicViewModel = viewModel()) {
    // 专辑 / 歌手页的层级栈：歌手页里点专辑会继续入栈，返回逐层退出
    val collectionStack = remember { mutableStateListOf<CollectionTarget>() }

    var selectedItem by remember { mutableIntStateOf(0) }
    var refreshPlaylistTrigger by remember { mutableIntStateOf(0) }
    
    // 根级不拦截返回 — 动画由覆写 onBackPressed() 配合系统自然播回家动画
    
    val navItems = listOf(
        NavItem("首页", Icons.Filled.Home, Icons.Outlined.Home),
        NavItem("搜索", Icons.Filled.Search, Icons.Outlined.Search),
        NavItem("我的", Icons.Filled.LibraryMusic, Icons.Outlined.LibraryMusic)
    )

    // 创建 HazeState
    val hazeState = remember { HazeState() }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        bottomBar = {
            AnimatedVisibility(
                visible = !vm.isPlayerSheetVisible.value,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
            ) {
                Column(modifier = Modifier
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                    .then(
                        @OptIn(ExperimentalHazeApi::class)
                        Modifier.hazeEffect(
                            state = hazeState,
                            style = HazeStyle(
                                backgroundColor = MaterialTheme.colorScheme.surface,
                                tint = HazeTint(MaterialTheme.colorScheme.surface.copy(alpha = 0.85f))
                            )
                        )
                    )
                ) {
                    val isPlaying by remember { vm.isPlaying }
                    val currentSong by remember { vm.currentSong }
                    AnimatedVisibility(
                        visible = currentSong != null,
                        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
                    ) {
                        MiniPlayerBar(vm)
                    }
                    
                    NavigationBar(
                        windowInsets = NavigationBarDefaults.windowInsets,
                        containerColor = Color.Transparent
                    ) {
                        navItems.forEachIndexed { index, item ->
                            val isSelected = selectedItem == index
                            NavigationBarItem(
                                icon = { 
                                    Icon(
                                        imageVector = if (isSelected) item.selectedIcon else item.unselectedIcon, 
                                        contentDescription = item.label
                                    )
                                },
                                label = { 
                                    Text(item.label)
                                },
                                selected = isSelected,
                                onClick = { selectedItem = index },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.primary,
                                    selectedTextColor = MaterialTheme.colorScheme.primary,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                ),
                                alwaysShowLabel = false
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        // 关键：这里不再使用 .padding(innerPadding)，让内容可以穿透到导航栏下方
        Box(Modifier
            .fillMaxSize()
            .then(
                @OptIn(ExperimentalHazeApi::class)
                Modifier.hazeSource(state = hazeState)
            )
        ) {
            // 将页面切换放入 AnimatedContent
            AnimatedContent(
                targetState = selectedItem,
                modifier = Modifier.fillMaxSize(),
                transitionSpec = {
                    if (targetState > initialState) {
                        slideInHorizontally(initialOffsetX = { it }) + fadeIn(animationSpec = tween(durationMillis = 300)) with
                            slideOutHorizontally(targetOffsetX = { -it }) + fadeOut(animationSpec = tween(durationMillis = 200))
                    } else {
                        slideInHorizontally(initialOffsetX = { -it }) + fadeIn(animationSpec = tween(durationMillis = 300)) with
                            slideOutHorizontally(targetOffsetX = { it }) + fadeOut(animationSpec = tween(durationMillis = 200))
                    }
                }
            ) {
                when (it) {
                    // 关键：把 innerPadding 传给子页面
                    0 -> HomeScreen(vm, innerPadding)
                    1 -> SearchScreen(vm, innerPadding)
                    2 -> MyMusicScreenV2(vm, innerPadding, refreshPlaylistTrigger)
                }
            }
        }
    }

    // 使用AnimatedVisibility实现大播放器的滑入滑出动画
    AnimatedVisibility(
        visible = vm.isPlayerSheetVisible.value,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing)
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) { /* 播放器层独占指针，避免落到下层页面 */ }
        ) {
            FullPlayerScreen(
                vm = vm,
                refreshPlaylistTrigger = {
                    // 触发歌单数据刷新
                    refreshPlaylistTrigger++
                },
                onOpenCollection = {
                    collectionStack.clear()
                    collectionStack.add(it)
                }
            )
        }
    }
    
    // 播放器覆盖层的返回拦截：必须晚于内层页面注册，返回键才会先关播放器
    BackHandler(vm.isPlayerSheetVisible.value) {
        vm.isPlayerSheetVisible.value = false
    }

    // 页面栈的返回拦截放在播放器之后注册，保证返回键先退页面而不是关播放器
    BackHandler(enabled = collectionStack.isNotEmpty()) {
        if (collectionStack.size > 1) collectionStack.removeAt(collectionStack.lastIndex) else collectionStack.clear()
    }

    // 专辑 / 歌手页：独立整页压在播放器之上，栈内前进/后退各有独立过渡
    AnimatedVisibility(
        visible = collectionStack.isNotEmpty(),
        enter = slideInHorizontally(
            initialOffsetX = { it },
            animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)),
        exit = slideOutHorizontally(
            targetOffsetX = { it },
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))
    ) {
        AnimatedContent(
            targetState = collectionStack.lastOrNull(),
            transitionSpec = {
                (slideInHorizontally(
                    initialOffsetX = { it / 3 },
                    animationSpec = tween(300, easing = FastOutSlowInEasing)
                ) + fadeIn(tween(240, easing = FastOutSlowInEasing))) togetherWith
                    (slideOutHorizontally(
                        targetOffsetX = { -it / 6 },
                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                    ) + fadeOut(tween(160, easing = FastOutSlowInEasing)))
            },
            label = "collectionPage"
        ) { target ->
            if (target != null) {
                CollectionDetailPage(
                    target = target,
                    vm = vm,
                    onBack = {
                        if (collectionStack.size > 1) collectionStack.removeAt(collectionStack.lastIndex)
                        else collectionStack.clear()
                    },
                    onOpenAlbum = { albumId -> collectionStack.add(CollectionTarget.Album(albumId)) }
                )
            }
        }
    }

    // 下载进度弹窗
    DownloadProgressDialog(
        isVisible = DownloadStateManager.isDownloading || DownloadStateManager.errorMessage.isNotEmpty(),
        onDismissRequest = {
            DownloadStateManager.resetState()
        }
    )
    
    // 权限检查
    PermissionCheck()
}

/**
 * 迷你播放器栏
 * 显示在底部导航栏上方的小型播放器控件
 * @param vm 音乐视图模型
 */
@Composable
fun MiniPlayerBar(vm: MusicViewModel) {
    val context = LocalContext.current
    val song = vm.currentSong.value ?: return
    Surface(
        tonalElevation = 8.dp,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable { vm.isPlayerSheetVisible.value = true }
    ) {
        Column {
            LinearProgressIndicator(
                progress = { (vm.currentPosition.longValue.toFloat() / vm.totalDuration.longValue.coerceAtLeast(1L)).coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth().height(2.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = Color.Transparent
            )
            Row(Modifier.padding(8.dp).height(52.dp), verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(
                    model = song.pic, 
                    contentDescription = null, 
                    modifier = Modifier.size(44.dp).clip(RoundedCornerShape(8.dp)), 
                    contentScale = ContentScale.Crop,
                    error = painterResource(id = getRandomPlaceholderId())
                )
                Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                    Text(song.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, fontWeight = FontWeight.Bold)
                    Text(song.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { vm.previousSong(); VibrationManager.mediumTap(context) }) { Icon(Icons.Default.SkipPrevious, null) }
                IconButton(onClick = { vm.togglePlay(); VibrationManager.lightTap(context) }) {
                    Icon(imageVector = if (vm.isPlaying.value) Icons.Default.Pause else Icons.Default.PlayArrow, contentDescription = null)
                }
                IconButton(onClick = { vm.nextSong(); VibrationManager.mediumTap(context) }) { Icon(Icons.Default.SkipNext, null) }
            }
        }
    }
}

/**
 * 紧凑图标按钮
 * 不使用 IconButton 的最小触控区强制扩张，可按像素精确收紧顶部控件的占用空间
 * @param size 按钮容器边长
 * @param onClick 点击回调
 */
@Composable
private fun CompactIconButton(
    size: Dp,
    onClick: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * 圆形色调按钮
 * 在深色/浅色背景上都成立的低干扰容器，用于播放器里的次级操作
 * @param size 容器直径
 * @param onClick 点击回调
 * @param containerColor 容器底色
 */
@Composable
private fun CircleActionButton(
    size: Dp,
    onClick: () -> Unit,
    containerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.10f),
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(containerColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        content()
    }
}

/**
 * 胶囊形次级按钮
 * 用于播放器的上一首/下一首：用横向伸展的形状占据控制行两侧，避免把按钮间距硬拉大
 * @param width 容器宽度
 * @param height 容器高度
 * @param onClick 点击回调
 * @param containerColor 容器底色
 */
@Composable
private fun PillActionButton(
    height: Dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.08f),
    shape: Shape = RoundedCornerShape(percent = 50),
    // 按下时的位移方向：上一首 -1、下一首 +1，0 表示不做位移
    pressDirection: Float = 0f,
    content: @Composable () -> Unit
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    // 按压进度：按下快速顶到位，松手带回弹（参照 Cirro 的 press 弹簧）
    val press by animateFloatAsState(
        targetValue = if (pressed) 1f else 0f,
        animationSpec = if (pressed) {
            spring(dampingRatio = 0.62f, stiffness = 900f)
        } else {
            spring(dampingRatio = 0.42f, stiffness = 620f)
        },
        label = "pillPress"
    )
    val density = LocalDensity.current
    val shiftPx = with(density) { 8.dp.toPx() }
    val iconShiftPx = with(density) { 4.dp.toPx() }

    Box(
        modifier = modifier
            .height(height)
            .graphicsLayer {
                // 静止时外扩 8dp，按下向中心收 8dp；同时轻微放大，形成「按压—回弹」的手感
                translationX = pressDirection * shiftPx * (1f - press)
                val scale = 1f + 0.03f * press
                scaleX = scale
                scaleY = scale
            }
            .clip(shape)
            .background(containerColor)
            .clickable(
                interactionSource = interaction,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier.graphicsLayer {
                translationX = pressDirection * iconShiftPx * press
            }
        ) {
            content()
        }
    }
}

/**
 * 更多选项面板的列表行
 * 参考 Cirro 的菜单行：56dp 行高、24dp 图标、主文本 + 可选副文本，无硬分隔线
 */
@Composable
private fun MusicMenuRow(
    title: String,
    onClick: () -> Unit,
    icon: ImageVector? = null,
    painter: Painter? = null,
    leading: (@Composable () -> Unit)? = null,
    titleColor: Color = MaterialTheme.colorScheme.onSurface,
    subtitle: String? = null,
    enabled: Boolean = true,
    trailing: (@Composable () -> Unit)? = null
) {
    val contentAlpha = if (enabled) 1f else 0.38f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        when {
            leading != null -> leading()
            painter != null -> Icon(
                painter = painter,
                contentDescription = null,
                tint = titleColor.copy(alpha = contentAlpha),
                modifier = Modifier.size(24.dp)
            )
            icon != null -> Icon(
                imageVector = icon,
                contentDescription = null,
                tint = titleColor.copy(alpha = contentAlpha),
                modifier = Modifier.size(24.dp)
            )
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = title,
                color = titleColor.copy(alpha = contentAlpha),
                style = MaterialTheme.typography.bodyLarge
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = contentAlpha),
                    style = MaterialTheme.typography.bodySmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        trailing?.invoke()
    }
}

/** 菜单分组之间的细分隔线 */
@Composable
private fun MusicMenuDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
    )
}

/**
 * 全屏播放器界面
 * 显示完整播放器界面，包含封面、歌词、控制按钮等
 * @param vm 音乐视图模型
 */
@OptIn(ExperimentalAnimationApi::class, ExperimentalMaterial3Api::class, ExperimentalSharedTransitionApi::class)
@Composable
fun FullPlayerScreen(
    vm: MusicViewModel,
    refreshPlaylistTrigger: (() -> Unit)? = null,
    onOpenCollection: (CollectionTarget) -> Unit = {}
) {
    val song = vm.currentSong.value ?: return
    var showLrc by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    var showProgressBarStyleDialog by remember { mutableStateOf(false) }
    var songAlbumId by remember(song.id) { mutableStateOf("") }
    var songArtistId by remember(song.id) { mutableStateOf("") }
    var songArtists by remember(song.id) { mutableStateOf<List<Pair<String, String>>>(emptyList()) }
    var showArtistPicker by remember(song.id) { mutableStateOf(false) }

    var showSleepTimerDialog by remember { mutableStateOf(false) }
    var showPlaybackSpeedDialog by remember { mutableStateOf(false) }
    var showPlayModeDialog by remember { mutableStateOf(false) }
    var isDownloading by remember { mutableStateOf(false) }
    val sleepTimerJob = remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    var isSleepTimerActive by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val screenHeight = LocalConfiguration.current.screenHeightDp.dp

    // 当前曲的专辑/歌手 id：网易云歌曲在播放时按 id 补一次详情
    LaunchedEffect(song.id, song.source) {
        songAlbumId = ""
        songArtistId = ""
        if (song.source == SongSource.NETEASE && song.id.isNotBlank()) {
            runCatching { NeteaseApiService.getSongDetail(song.id) }.getOrNull()?.let { detail ->
                songAlbumId = detail.albumId
                songArtistId = detail.artistId
            }
            songArtists = runCatching { NeteaseApiService.getSongArtists(song.id) }.getOrDefault(emptyList())
        }
    }


    // 屏幕常亮控制
    val keepScreenOn = remember { PlaybackSettingsStore.isKeepScreenOnEnabled(context) }
    DisposableEffect(keepScreenOn) {
        val window = (context as Activity).window
        if (keepScreenOn) {
            window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
        onDispose {
            if (keepScreenOn) {
                window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }
    
    // 更多菜单和播放队列：PredictiveBackHandler，手势滑动时展示动画预览
    PredictiveBackHandler(enabled = showMoreMenu || showQueue) { progress: Flow<BackEventCompat> ->
        try {
            progress.collect { /* system preview */ }
            if (showMoreMenu) {
                showMoreMenu = false
            } else if (showQueue) {
                showQueue = false
            }
        } catch (_: CancellationException) { }
    }
    // 倍速弹窗：普通 BackHandler，不需要动画预览
    BackHandler(showPlaybackSpeedDialog) {
        showPlaybackSpeedDialog = false
    }
    // 播放模式弹窗
    BackHandler(showPlayModeDialog) {
        showPlayModeDialog = false
    }

    val window = (context as Activity).window
    DisposableEffect(Unit) {
        val originalNavColor = window.navigationBarColor
        val originalContrastEnforced = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced
        } else false
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }
        onDispose {
            window.navigationBarColor = originalNavColor
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                window.isNavigationBarContrastEnforced = originalContrastEnforced
            }
        }
    }

    Box(Modifier.fillMaxSize()) {
        // 流光着色器动态背景（Android 13+ RuntimeShader，低版本降级为纯色背景）
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)) {
            ShaderBackground(
                modifier = Modifier.fillMaxSize(),
                coverUrl = song.pic,
                isDark = isSystemInDarkTheme()
            )
        }

        // 读取渐变层亮度调整系数（0.1-2.0，1.0为原始亮度）
        val gradientBrightnessMultiplier = remember { 
            PlaybackSettingsStore.getGradientBrightnessMultiplier(context) 
        }
        
        Box(Modifier.fillMaxSize().background(
            Brush.verticalGradient(listOf(
                MaterialTheme.colorScheme.surface.copy(PlaybackSettingsStore.DEFAULT_GRADIENT_TOP_ALPHA * gradientBrightnessMultiplier), 
                MaterialTheme.colorScheme.surface.copy(PlaybackSettingsStore.DEFAULT_GRADIENT_MIDDLE_ALPHA * gradientBrightnessMultiplier), 
                MaterialTheme.colorScheme.surface.copy(PlaybackSettingsStore.DEFAULT_GRADIENT_BOTTOM_ALPHA * gradientBrightnessMultiplier)
            ))
        ))

        // --- 标题/歌手淡出动画进度（歌词模式下渐隐） ---
        val titleAlpha by animateFloatAsState(
            // 队列页不是歌词模式，标题与歌手信息要继续显示
            targetValue = if (showLrc && !showQueue) 0f else 1f,
            animationSpec = tween(350, easing = FastOutSlowInEasing)
        )
        val titleOffsetY by animateFloatAsState(
            targetValue = if (showLrc && !showQueue) -60f else 0f,
            animationSpec = tween(350, easing = FastOutSlowInEasing)
        )

        SharedTransitionLayout {
            // 封面模式收窄左右边距，让封面更饱满；歌词模式保持 24dp 阅读边距
            Column(
                Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // 顶部栏 + 中间区域：包裹在 AnimatedContent 中实现共享元素切换
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    AnimatedContent(
                        targetState = when {
                            showQueue -> 2
                            showLrc -> 1
                            else -> 0
                        },
                        transitionSpec = {
                            (fadeIn(tween(280, easing = FastOutSlowInEasing)) +
                                slideInVertically(
                                    initialOffsetY = { it / 18 },
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                )) togetherWith
                                (fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                                    slideOutVertically(
                                        targetOffsetY = { -it / 24 },
                                        animationSpec = tween(240, easing = FastOutSlowInEasing)
                                    ))
                        },
                        label = "playerMode",
                        modifier = Modifier.fillMaxSize()
                    ) { playerMode ->
                        val isLrc = playerMode == 1
                        val isQueue = playerMode == 2
                        Column(Modifier.fillMaxSize()) {
                            // 顶部栏：封面模式不占用顶部空间；歌词模式显示小封面 + 标题 + 收藏 + 三点
                            if (isLrc) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .statusBarsPadding()
                                        .padding(top = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    // 小封面（共享元素）+ 标题，点击回到封面模式
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier
                                            .weight(1f)
                                            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { showLrc = !showLrc }
                                    ) {
                                        Card(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .sharedElement(
                                                    rememberSharedContentState(key = "fullscreen_cover"),
                                                    animatedVisibilityScope = this@AnimatedContent
                                                )
                                                .clip(RoundedCornerShape(8.dp)),
                                            shape = RoundedCornerShape(8.dp),
                                            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
                                        ) {
                                            AsyncImage(
                                                model = song.pic,
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop,
                                                error = painterResource(id = getRandomPlaceholderId())
                                            )
                                        }
                                        Column(modifier = Modifier.padding(start = 8.dp)) {
                                            Text(
                                                song.name,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 14.sp,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                song.artist,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    // 收藏星标：已收藏填充主体色
                                    CompactIconButton(
                                        size = 44.dp,
                                        onClick = { vm.toggleFavoriteCurrentSong() }
                                    ) {
                                        val favorited = vm.isCurrentSongFavorited.value
                                        Icon(
                                            imageVector = if (favorited) Icons.Default.Star else Icons.Default.StarBorder,
                                            contentDescription = if (favorited) "取消收藏" else "收藏",
                                            tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(26.dp)
                                        )
                                    }
                                    CompactIconButton(size = 44.dp, onClick = { showMoreMenu = true }) {
                                        Icon(Icons.Default.MoreVert, null, tint = MaterialTheme.colorScheme.onSurface, modifier = Modifier.size(26.dp))
                                    }
                                }
                            }

                            // 中间区域：按可用空间计算封面边长，保证放大后仍不挤压底部控件
                            BoxWithConstraints(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(top = if (isLrc) 0.dp else 12.dp)
                                    .padding(bottom = if (isLrc) 0.dp else 38.dp)
                                    // 歌词与进度条等底部控件共用 16dp 边距，保持左边缘对齐
                                    .clickable(
                                        enabled = !showQueue,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() }
                                    ) { showLrc = !showLrc },
                                contentAlignment = when {
                                    isQueue -> Alignment.TopStart
                                    isLrc -> Alignment.CenterStart
                                    else -> Alignment.BottomCenter
                                }
                            ) {
                                val coverSide = minOf(maxWidth * 0.97f, maxHeight)
                                if (isQueue) {
                                    // 播放列表：只替换歌词区，播放控件与背景保持不变
                                    QueuePage(vm = vm)
                                } else if (!isLrc) {
                                    // 封面模式：大封面（共享元素）
                                    Card(
                                        modifier = Modifier
                                            .size(coverSide)
                                            .sharedElement(
                                                rememberSharedContentState(key = "fullscreen_cover"),
                                                animatedVisibilityScope = this@AnimatedContent
                                            )
                                            .clip(RoundedCornerShape(24.dp)),
                                        shape = RoundedCornerShape(24.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 8.dp)
                                    ) {
                                        Box(modifier = Modifier.fillMaxSize()) {
                                            // 换歌时封面交叉淡入，避免硬切
                                            AsyncImage(
                                                model = ImageRequest.Builder(context)
                                                    .data(song.pic)
                                                    .crossfade(300)
                                                    .build(),
                                                contentDescription = null,
                                                modifier = Modifier.fillMaxSize(),
                                                contentScale = ContentScale.Crop,
                                                error = painterResource(id = getRandomPlaceholderId())
                                            )
                                            // 分p视频胶囊标识
                                            if (song.isPartOfMultiPage && song.pageCount > 1) {
                                                MultiPageTaijiBadge(
                                                    pageIndex = song.pageIndex,
                                                    pageCount = song.pageCount,
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp)
                                                )
                                            }
                                            // 试听片段标识
                                            if (song.isPreview) {
                                                PreviewBadge(
                                                    modifier = Modifier
                                                        .align(Alignment.BottomEnd)
                                                        .padding(8.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    // 歌词模式：歌词列表
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(0.95f)
                                            .align(Alignment.TopStart),
                                        shape = RoundedCornerShape(0.dp),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp),
                                        colors = CardDefaults.cardColors(containerColor = Color.Transparent)
                                    ) {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.CenterStart
                                        ) {
                                            LyricList(vm)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = (12f * (0.5f + titleAlpha * 0.833f)).dp)
            ) {
                // 标题行：左标题 + 艺术家，右侧星标收藏与三点菜单（歌词模式下整体淡出）
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = (4f * titleAlpha).dp)
                        .graphicsLayer {
                            alpha = titleAlpha
                            translationY = titleOffsetY
                        },
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            song.name,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            song.artist,
                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.75f),
                            fontSize = 15.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    // 收藏：星标，已收藏填充主体色
                    CircleActionButton(
                        size = 44.dp,
                        onClick = { vm.toggleFavoriteCurrentSong() }
                    ) {
                        val favorited = vm.isCurrentSongFavorited.value
                        Icon(
                            imageVector = if (favorited) Icons.Default.Star else Icons.Default.StarBorder,
                            contentDescription = if (favorited) "取消收藏" else "收藏",
                            tint = if (favorited) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    CircleActionButton(size = 44.dp, onClick = { showMoreMenu = true }) {
                        Icon(
                            Icons.Default.MoreVert,
                            contentDescription = "更多",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
                Spacer(Modifier.height((12f * titleAlpha).dp))
                MusicSlider(vm)
                Spacer(Modifier.height(8.dp))
                Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
                    Text(
                        formatTime(vm.currentPosition.longValue),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                    Text(
                        formatTime(vm.totalDuration.longValue),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        fontSize = 13.sp
                    )
                }

                Spacer(Modifier.height(12.dp))

                // 底部控制行：裸图标次级键 + 中间主播放键
                Row(verticalAlignment = Alignment.CenterVertically) {
                    PillActionButton(
                        height = 64.dp,
                        onClick = { vm.previousSong(); VibrationManager.mediumTap(context) },
                        modifier = Modifier.width(100.dp),
                        pressDirection = -1f
                    ) {
                        Icon(
                            Icons.Default.SkipPrevious,
                            contentDescription = "上一首",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                    Spacer(Modifier.width(22.dp))

                    // 播放/暂停：容器按 MD3 标准形状做补间（暂停=圆形，播放=九瓣饼干形）
                    val isPlaying by remember { vm.isPlaying }
                    val isLoading by remember { vm.isLoading }
                    // 设置里的“按钮旋转”：开启时自转并循环变换形状，关闭时固定为所选形状
                    val rotateSetting = PlaybackSettingsStore.playButtonRotateState.value
                    val buttonRotate = rotateSetting
                        ?: PlaybackSettingsStore.isPlayButtonRotateEnabled(context)
                    val shapeSetting = PlaybackSettingsStore.playButtonShapeState.value
                    val buttonShape = PlayButtonShape.fromKey(
                        shapeSetting ?: PlaybackSettingsStore.getPlayButtonShape(context)
                    )
                    MorphingPlayPauseButton(
                        isPlaying = isPlaying,
                        isLoading = isLoading,
                        shape = buttonShape,
                        rotate = buttonRotate,
                        size = 72.dp,
                        onClick = {
                            vm.togglePlay()
                            VibrationManager.lightTap(context)
                        }
                    )

                    Spacer(Modifier.width(22.dp))
                    PillActionButton(
                        height = 64.dp,
                        onClick = { vm.nextSong(); VibrationManager.mediumTap(context) },
                        modifier = Modifier.width(100.dp),
                        pressDirection = 1f
                    ) {
                        Icon(
                            Icons.Default.SkipNext,
                            contentDescription = "下一首",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }
                Spacer(Modifier.height(16.dp))

                // 底部辅助按钮行：整排是一条被切开的条带——两端半圆、相邻切口 10dp 圆角收口
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val tileColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.06f)
                    val pillTint = MaterialTheme.colorScheme.secondary
                    val bandHeight = 48.dp
                    val outerCorner = 24.dp
                    val innerCorner = 10.dp

                    // 播放模式聚合按钮（顺序/随机/单曲循环/心动模式）—— 条带最左段
                    PillActionButton(
                        height = bandHeight,
                        onClick = { showPlayModeDialog = true },
                        modifier = Modifier.weight(1f),
                        containerColor = tileColor,
                        shape = RoundedCornerShape(
                            topStart = outerCorner,
                            topEnd = innerCorner,
                            bottomEnd = innerCorner,
                            bottomStart = outerCorner
                        )
                    ) {
                        val customIconRes = vm.playMode.value.getCustomIconRes()
                        if (customIconRes != null) {
                            // 心动模式使用自定义图标（红色）
                            Icon(
                                painter = painterResource(id = customIconRes),
                                contentDescription = vm.playMode.value.label,
                                modifier = Modifier.size(22.dp),
                                tint = Color.Red
                            )
                        } else {
                            Icon(
                                imageVector = vm.playMode.value.getIcon(),
                                contentDescription = vm.playMode.value.label,
                                modifier = Modifier.size(22.dp),
                                tint = pillTint
                            )
                        }
                    }

                    // 倍速按钮 —— 中间段
                    PillActionButton(
                        height = bandHeight,
                        onClick = { showPlaybackSpeedDialog = true },
                        modifier = Modifier.weight(1f),
                        containerColor = tileColor,
                        shape = RoundedCornerShape(innerCorner)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Speed,
                            contentDescription = "播放速度",
                            modifier = Modifier.size(22.dp),
                            tint = pillTint
                        )
                    }

                    // 桌面歌词按钮 —— 中间段
                    val isLyricEnabled = remember { mutableStateOf(false) }
                    PillActionButton(
                        height = bandHeight,
                        onClick = { toggleDesktopLyric(context, vm, isLyricEnabled) },
                        modifier = Modifier.weight(1f),
                        containerColor = tileColor,
                        shape = RoundedCornerShape(innerCorner)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Lyrics,
                            contentDescription = if (isLyricEnabled.value) "关闭桌面歌词" else "开启桌面歌词",
                            modifier = Modifier.size(22.dp),
                            tint = if (isLyricEnabled.value) MaterialTheme.colorScheme.primary else pillTint
                        )
                    }

                    // 播放列表按钮 —— 条带最右段，已展开时再点一次收回
                    PillActionButton(
                        height = bandHeight,
                        onClick = { showQueue = !showQueue },
                        modifier = Modifier.weight(1f),
                        containerColor = tileColor,
                        shape = RoundedCornerShape(
                            topStart = innerCorner,
                            topEnd = outerCorner,
                            bottomEnd = outerCorner,
                            bottomStart = innerCorner
                        )
                    ) {
                        Icon(
                            Icons.Default.QueueMusic,
                            contentDescription = "播放列表",
                            modifier = Modifier.size(22.dp),
                            tint = pillTint
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
    }
    
    // 定时关闭对话框
    val currentTime = java.util.Calendar.getInstance()
    val timePickerState = rememberTimePickerState(
        initialHour = currentTime.get(java.util.Calendar.HOUR_OF_DAY),
        initialMinute = currentTime.get(java.util.Calendar.MINUTE),
        is24Hour = true,
    )
    
    // 使用与更多选项窗口相同的样式和动画
    AnimatedVisibility(
        visible = showSleepTimerDialog,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        ) + fadeIn(
            animationSpec = tween(durationMillis = 400, easing = FastOutSlowInEasing)
        ),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        ) + fadeOut(
            animationSpec = tween(durationMillis = 300, easing = FastOutSlowInEasing)
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Transparent)
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { showSleepTimerDialog = false }
        ) {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .padding(24.dp)
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
            ) {
                Column(Modifier.fillMaxWidth()) {
                    Text("定时关闭", color = MaterialTheme.colorScheme.onSurface, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                    Spacer(Modifier.height(16.dp))
                    Divider(color = MaterialTheme.colorScheme.onSurface.copy(0.2f))
                    Spacer(Modifier.height(24.dp))
                    
                    // 官方TimePicker组件
                    Column {
                        Text("选择关闭时间", color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp)
                        Spacer(Modifier.height(24.dp))
                        TimePicker(
                            state = timePickerState,
                            modifier = Modifier.fillMaxWidth(),
                            colors = TimePickerDefaults.colors(
                                clockDialColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
                                clockDialSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                clockDialUnselectedContentColor = MaterialTheme.colorScheme.onSurface.copy(0.6f),
                                selectorColor = MaterialTheme.colorScheme.primary,
                                containerColor = MaterialTheme.colorScheme.surface,
                                timeSelectorSelectedContainerColor = MaterialTheme.colorScheme.primary,
                                timeSelectorUnselectedContainerColor = MaterialTheme.colorScheme.surfaceColorAtElevation(2.dp),
                                timeSelectorSelectedContentColor = MaterialTheme.colorScheme.onPrimary,
                                timeSelectorUnselectedContentColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
                    }
                    
                    Spacer(Modifier.height(32.dp))
                    
                    // 按钮行
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showSleepTimerDialog = false }) {
                            Text("取消", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Spacer(Modifier.width(16.dp))
                        TextButton(onClick = {
                            val hour = timePickerState.hour
                            val minute = timePickerState.minute
                            val timeString = "${hour.toString().padStart(2, '0')}:${minute.toString().padStart(2, '0')}"
                            
                            // 计算当前时间和目标时间的差值
                            val calendar = java.util.Calendar.getInstance()
                            val currentHour = calendar.get(java.util.Calendar.HOUR_OF_DAY)
                            val currentMinute = calendar.get(java.util.Calendar.MINUTE)
                            
                            var delayInMillis = (hour - currentHour) * 3600000L + (minute - currentMinute) * 60000L
                            
                            // 如果目标时间已过（或恰好等于当前时间），则设置为第二天
                            if (delayInMillis <= 0) {
                                delayInMillis += 24 * 3600000L
                            }
                            
                            // 取消已有的定时器，防止重复设置
                            sleepTimerJob.value?.cancel()
                            
                            // 设置新的定时关闭
                            val newJob = scope.launch {
                                isSleepTimerActive = true
                                kotlinx.coroutines.delay(delayInMillis)
                                if (vm.isPlaying.value) {
                                    vm.togglePlay()
                                }
                                isSleepTimerActive = false
                                sleepTimerJob.value = null
                                Toast.makeText(context, "定时关闭已执行", Toast.LENGTH_SHORT).show()
                            }
                            sleepTimerJob.value = newJob
                            isSleepTimerActive = true
                            
                            Toast.makeText(context, "已设置定时关闭：$timeString", Toast.LENGTH_SHORT).show()
                            VibrationManager.heavyTap(context)
                            showSleepTimerDialog = false
                        }) {
                            Text("确定", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
    
    // 遮罩与卡片阴影独立渐变，避免面板出现时阴影硬切
    val menuScrimAlpha by animateFloatAsState(
        targetValue = if (showMoreMenu) 0.26f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "menuScrimAlpha"
    )
    val menuShadow by animateDpAsState(
        targetValue = if (showMoreMenu) 6.dp else 0.dp,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "menuShadowElevation"
    )

    // 常驻遮罩：只做透明度渐变，不参与面板滑动
    if (menuScrimAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumePointerEvents()
                .background(Color.Black.copy(alpha = menuScrimAlpha))
                .then(
                    if (showMoreMenu) Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { showMoreMenu = false } else Modifier
                )
        )
    }

    // 更多选项面板：Cirro 式的悬浮圆角卡片 + MD3 的容器色与列表行
    AnimatedVisibility(
        visible = showMoreMenu,
        enter = slideInVertically(
            initialOffsetY = { it },
            animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
        ) + fadeIn(animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)),
        exit = slideOutVertically(
            targetOffsetY = { it },
            animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)
        ) + fadeOut(animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            // 悬浮圆角卡片：四周留边距 + 四角对称圆角 + 随进入渐变的投影，参考 Cirro 的 BottomPopupMenu
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .heightIn(max = screenHeight * 0.78f)
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = menuShadow
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { }
                ) {
                // 标题：歌曲名作为副标题，右上角关闭
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 12.dp, top = 16.dp, bottom = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            text = "更多选项",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = song.name,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    CircleActionButton(size = 40.dp, onClick = { showMoreMenu = false }) {
                        Icon(
                            Icons.Default.Close,
                            contentDescription = "关闭",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))

                if (!song.isLocal) {
                    MusicMenuRow(
                        title = if (isDownloading) "下载中…" else "下载歌曲",
                        icon = Icons.Default.Download,
                        enabled = !isDownloading,
                        onClick = {
                            isDownloading = true
                            DownloadStateManager.startDownload(1)
                            DownloadStateManager.updateCurrentSong(0, song.name)
                            scope.launch {
                                val customUri =
                                    if (DownloadSettingsStore.isUsingCustomPath(context)) DownloadSettingsStore.getCustomUri(context) else null
                                DownloadManager.downloadSong(context, song, customUri) {
                                    DownloadStateManager.updateProgress(it)
                                }
                                    .onSuccess {
                                        Toast.makeText(context, "下载完成: ${song.name}", Toast.LENGTH_LONG).show()
                                        DownloadStateManager.downloadComplete()
                                        VibrationManager.success(context)
                                    }
                                    .onFailure { e ->
                                        Toast.makeText(context, "下载失败: ${e.message}", Toast.LENGTH_SHORT).show()
                                        DownloadStateManager.downloadFailed(e.message ?: "未知错误")
                                    }
                                isDownloading = false
                            }
                            showMoreMenu = false
                        }
                    ) {
                        if (isDownloading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    MusicMenuDivider()
                }

                if (song.isLocal) {
                    MusicMenuRow(
                        title = "选择 LRC 文件",
                        icon = Icons.Default.FileOpen,
                        onClick = {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            intent.type = "text/plain"
                            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("text/plain", "application/lrc", "text/lrc"))
                            intent.addCategory(Intent.CATEGORY_OPENABLE)
                            (context as? Activity)?.startActivityForResult(intent, 1002)
                            showMoreMenu = false
                        }
                    ) {
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    MusicMenuRow(
                        title = "选择封面",
                        icon = Icons.Default.Image,
                        onClick = {
                            val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
                            intent.type = "image/*"
                            intent.putExtra(Intent.EXTRA_MIME_TYPES, arrayOf("image/jpeg", "image/png", "image/gif", "image/webp"))
                            intent.addCategory(Intent.CATEGORY_OPENABLE)
                            (context as? Activity)?.startActivityForResult(intent, 1003)
                            showMoreMenu = false
                        }
                    ) {
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    MusicMenuRow(
                        title = "恢复默认设置",
                        icon = Icons.Default.Restore,
                        onClick = {
                            SongCustomDataStore.clearCustomData(context, song.url)
                            Toast.makeText(context, "已恢复默认设置", Toast.LENGTH_SHORT).show()
                            val localMusicManager = LocalMusicManager(context)
                            val songFile = java.io.File(song.url)
                            val updatedSong = localMusicManager.parseSongFromFile(songFile) ?: song
                            val currentQueue = vm.playQueue.toList()
                            val updatedQueue = currentQueue.map { if (it.url == song.url) updatedSong else it }
                            vm.playSong(updatedSong, updatedQueue)
                            refreshPlaylistTrigger?.invoke()
                            showMoreMenu = false
                        }
                    )
                    MusicMenuDivider()
                }

                // 网易云歌曲：前往专辑 / 歌手
                if (song.source == SongSource.NETEASE && songAlbumId.isNotBlank()) {
                    MusicMenuRow(
                        title = "前往专辑",
                        subtitle = song.album.takeIf { it.isNotBlank() },
                        onClick = {
                            showMoreMenu = false
                            onOpenCollection(CollectionTarget.Album(songAlbumId))
                        },
                        leading = {
                            AsyncImage(
                                model = song.pic,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(10.dp)),
                                contentScale = ContentScale.Crop,
                                error = painterResource(id = getRandomPlaceholderId())
                            )
                        }
                    ) {
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                if (song.source == SongSource.NETEASE && (songArtistId.isNotBlank() || songArtists.isNotEmpty())) {
                    MusicMenuRow(
                        title = "前往歌手",
                        subtitle = if (songArtists.size > 1) "${song.artist}（${songArtists.size} 位）" else song.artist,
                        onClick = {
                            showMoreMenu = false
                            if (songArtists.size > 1) {
                                showArtistPicker = true
                            } else {
                                onOpenCollection(CollectionTarget.Artist(songArtists.firstOrNull()?.first ?: songArtistId))
                            }
                        },
                        leading = {
                            AsyncImage(
                                model = song.pic,
                                contentDescription = null,
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape),
                                contentScale = ContentScale.Crop,
                                error = painterResource(id = getRandomPlaceholderId())
                            )
                        }
                    ) {
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                MusicMenuRow(
                    title = "定时关闭",
                    icon = Icons.Default.Schedule,
                    titleColor = if (isSleepTimerActive) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    subtitle = if (isSleepTimerActive) "已开启" else null,
                    onClick = {
                        showSleepTimerDialog = true
                        showMoreMenu = false
                    }
                ) {
                    if (isSleepTimerActive) {
                        CompactIconButton(size = 36.dp, onClick = {
                            sleepTimerJob.value?.cancel()
                            sleepTimerJob.value = null
                            isSleepTimerActive = false
                            showMoreMenu = false
                            Toast.makeText(context, "已取消定时关闭", Toast.LENGTH_SHORT).show()
                        }) {
                            Icon(
                                Icons.Default.Close,
                                contentDescription = "取消定时关闭",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    } else {
                        Icon(
                            Icons.Default.ArrowForwardIos,
                            null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
                MusicMenuDivider()
                MusicMenuRow(
                    title = "进度条样式",
                    icon = Icons.Default.Settings,
                    onClick = {
                        showProgressBarStyleDialog = true
                        showMoreMenu = false
                    }
                ) {
                    Icon(
                        Icons.Default.ArrowForwardIos,
                        null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                        modifier = Modifier.size(16.dp)
                    )
                }
                Spacer(Modifier.height(8.dp))
                }
            }
        }
    }

    val queueState = rememberLazyListState()
    val currentSong = vm.currentSong.value
    var isPlaylistReorderMode by remember { mutableStateOf(false) }
    var isSongReorderMode by remember { mutableStateOf(false) }
    var draggedSongIndex by remember { mutableIntStateOf(-1) }
    var originalDraggedIndex by remember { mutableIntStateOf(-1) }
    var accumulatedDragOffsetY by remember { mutableFloatStateOf(0f) }
    var accumulatedForThreshold by remember { mutableFloatStateOf(0f) }
    var pendingDragSongIndex by remember { mutableIntStateOf(-1) }
    var showAddPlaylistDialog by remember { mutableStateOf(false) }
    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedSongs by remember { mutableStateOf(setOf<String>()) }
    var showAddToPlaylistDialog by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var createPlaylistName by remember { mutableStateOf("") }
    
    LaunchedEffect(currentSong, showQueue) {
        if (showQueue && currentSong != null) {
            val index = vm.playQueue.indexOfFirst { it == currentSong }
            if (index != -1) {
                queueState.animateScrollToItem(index, scrollOffset = 30)
            }
        }
    }
    
    if (showAddPlaylistDialog) {
        AddPlaylistToQueueDialog(
            vm = vm,
            onDismiss = { showAddPlaylistDialog = false },
            onPlaylistSelected = { playlist ->
                vm.addPlaylistToQueue(playlist)
                showAddPlaylistDialog = false
            }
        )
    }

    if (showAddToPlaylistDialog) {
        val otherPlaylists = PlaylistDataStore.getAll(context).filter {
            !it.id.startsWith("local_") || it.isLocalPlaylist
        }
        AlertDialog(
            onDismissRequest = { showAddToPlaylistDialog = false },
            title = { Text("添加到歌单") },
            text = {
                Column {
                    if (otherPlaylists.isEmpty()) {
                        Text("没有其他歌单可添加", modifier = Modifier.padding(vertical = 16.dp))
                    } else {
                        otherPlaylists.take(5).forEach { targetPlaylist ->
                            ListItem(
                                headlineContent = { Text(targetPlaylist.name) },
                                supportingContent = { Text("${targetPlaylist.songs.size} 首歌曲") },
                                leadingContent = {
                                    val cover = targetPlaylist.coverPic.ifBlank { null }
                                    if (cover != null) {
                                        AsyncImage(
                                            model = cover,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentScale = ContentScale.Crop,
                                            error = painterResource(id = getRandomPlaceholderId())
                                        )
                                    } else {
                                        Image(
                                            painter = painterResource(id = getRandomPlaceholderId()),
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(MaterialTheme.colorScheme.surfaceVariant),
                                            contentScale = ContentScale.Crop
                                        )
                                    }
                                },
                                modifier = Modifier.clickable {
                                    val songsToAdd = selectedSongs.mapNotNull { key ->
                                        vm.playQueue.find { (it.id.isNotBlank() && it.id == key) || it.url == key }
                                    }
                                    var addedCount = 0
                                    songsToAdd.forEach { s ->
                                        if (PlaylistDataStore.addSongToPlaylist(context, targetPlaylist.id, s)) {
                                            addedCount++
                                        }
                                    }
                                    showAddToPlaylistDialog = false
                                    isSelectionMode = false
                                    selectedSongs = emptySet()
                                    Toast.makeText(context, "已添加 $addedCount 首歌曲到 ${targetPlaylist.name}", Toast.LENGTH_SHORT).show()
                                }
                            )
                        }
                    }
                    HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))
                    ListItem(
                        headlineContent = { Text("创建新歌单", color = MaterialTheme.colorScheme.primary) },
                        leadingContent = {
                            Icon(Icons.Default.Add, null, tint = MaterialTheme.colorScheme.primary)
                        },
                        modifier = Modifier.clickable {
                            showAddToPlaylistDialog = false
                            createPlaylistName = ""
                            showCreatePlaylistDialog = true
                        }
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showAddToPlaylistDialog = false }) {
                    Text("取消")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    if (showCreatePlaylistDialog) {
        AlertDialog(
            onDismissRequest = { showCreatePlaylistDialog = false },
            title = { Text("创建新歌单") },
            text = {
                OutlinedTextField(
                    value = createPlaylistName,
                    onValueChange = { createPlaylistName = it },
                    label = { Text("歌单名称") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        if (createPlaylistName.isNotBlank()) {
                            val newPlaylist = PlaylistDataStore.createPlaylist(context, createPlaylistName.trim())
                            val songsToAdd = selectedSongs.mapNotNull { key ->
                                vm.playQueue.find { (it.id.isNotBlank() && it.id == key) || it.url == key }
                            }
                            var addedCount = 0
                            songsToAdd.forEach { s ->
                                if (PlaylistDataStore.addSongToPlaylist(context, newPlaylist.id, s)) {
                                    addedCount++
                                }
                            }
                            showCreatePlaylistDialog = false
                            isSelectionMode = false
                            selectedSongs = emptySet()
                            Toast.makeText(context, "已创建歌单并添加 $addedCount 首歌曲", Toast.LENGTH_SHORT).show()
                        }
                    },
                    enabled = createPlaylistName.isNotBlank()
                ) {
                    Text("创建并添加")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreatePlaylistDialog = false }) {
                    Text("取消")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }
    
    // 播放列表改为嵌入播放器中间区域（替换歌词位），见 QueuePage
    
    // 多歌手歌曲：选择要前往的歌手
    val artistPickerScrim by animateFloatAsState(
        targetValue = if (showArtistPicker) 0.26f else 0f,
        animationSpec = tween(240, easing = FastOutSlowInEasing),
        label = "artistPickerScrim"
    )
    if (artistPickerScrim > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumePointerEvents()
                .background(Color.Black.copy(alpha = artistPickerScrim))
                .then(
                    if (showArtistPicker) Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { showArtistPicker = false } else Modifier
                )
        )
    }
    AnimatedVisibility(
        visible = showArtistPicker && showMoreMenu.not(),
        enter = fadeIn(tween(180, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.94f, animationSpec = tween(240, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(140, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.96f, animationSpec = tween(160, easing = FastOutSlowInEasing))
    ) {
        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp)
                    .navigationBarsPadding()
                    .padding(bottom = 12.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = 8.dp
            ) {
                Column(Modifier.padding(vertical = 10.dp)) {
                    Text(
                        text = "选择歌手",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 6.dp, bottom = 6.dp)
                    )
                    songArtists.forEach { (artistId, artistName) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable {
                                    showArtistPicker = false
                                    onOpenCollection(CollectionTarget.Artist(artistId))
                                }
                                .heightIn(min = 56.dp)
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = artistName.take(1),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                }
            }
        }
    }

    // 进度条样式选择：与更多菜单同一套悬浮卡片语言（渐入遮罩 + 圆角卡片 + 渐变投影）
    val styleScrimAlpha by animateFloatAsState(
        targetValue = if (showProgressBarStyleDialog) 0.26f else 0f,
        animationSpec = tween(durationMillis = 280, easing = FastOutSlowInEasing),
        label = "styleScrimAlpha"
    )
    val styleShadow by animateDpAsState(
        targetValue = if (showProgressBarStyleDialog) 10.dp else 0.dp,
        animationSpec = tween(durationMillis = 340, easing = FastOutSlowInEasing),
        label = "styleShadowElevation"
    )
    if (styleScrimAlpha > 0.01f) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .consumePointerEvents()
                .background(Color.Black.copy(alpha = styleScrimAlpha))
                .then(
                    if (showProgressBarStyleDialog) Modifier.clickable(
                        indication = null,
                        interactionSource = remember { MutableInteractionSource() }
                    ) { showProgressBarStyleDialog = false } else Modifier
                )
        )
    }
    AnimatedVisibility(
        visible = showProgressBarStyleDialog,
        enter = fadeIn(animationSpec = tween(durationMillis = 200, easing = FastOutSlowInEasing)) +
            scaleIn(initialScale = 0.94f, animationSpec = tween(durationMillis = 260, easing = FastOutSlowInEasing)),
        exit = fadeOut(animationSpec = tween(durationMillis = 160, easing = FastOutSlowInEasing)) +
            scaleOut(targetScale = 0.96f, animationSpec = tween(durationMillis = 180, easing = FastOutSlowInEasing))
    ) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                tonalElevation = 2.dp,
                shadowElevation = styleShadow
            ) {
                Column(modifier = Modifier.padding(vertical = 12.dp)) {
                    Text(
                        text = "进度条样式",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 4.dp)
                    )
                    Text(
                        text = "选择播放器底部的进度条外观",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(start = 24.dp, end = 24.dp, bottom = 8.dp)
                    )
                    ProgressStyleOption(
                        title = "默认样式",
                        style = ProgressBarStyle.DEFAULT,
                        selected = vm.progressBarStyle.value == ProgressBarStyle.DEFAULT,
                        onSelect = { vm.setProgressBarStyle(ProgressBarStyle.DEFAULT) }
                    )
                    ProgressStyleOption(
                        title = "圆条样式",
                        style = ProgressBarStyle.ROUND,
                        selected = vm.progressBarStyle.value == ProgressBarStyle.ROUND,
                        onSelect = { vm.setProgressBarStyle(ProgressBarStyle.ROUND) }
                    )
                    ProgressStyleOption(
                        title = "音频波形图样式",
                        style = ProgressBarStyle.AUDIO,
                        selected = vm.progressBarStyle.value == ProgressBarStyle.AUDIO,
                        onSelect = { vm.setProgressBarStyle(ProgressBarStyle.AUDIO) }
                    )
                    ProgressStyleOption(
                        title = "流动波浪样式",
                        style = ProgressBarStyle.WAVY,
                        selected = vm.progressBarStyle.value == ProgressBarStyle.WAVY,
                        onSelect = { vm.setProgressBarStyle(ProgressBarStyle.WAVY) }
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 12.dp, end = 12.dp, top = 8.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(onClick = { showProgressBarStyleDialog = false }) {
                            Text("完成", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }

    // 播放速度调节弹窗
    if (showPlaybackSpeedDialog) {
        val currentSpeed = remember { mutableStateOf(vm.playbackSpeed.value) }
        AlertDialog(
            onDismissRequest = { showPlaybackSpeedDialog = false },
            title = { Text("播放速度") },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 速度显示和滑块
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${String.format("%.1f", currentSpeed.value)}x",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Spacer(Modifier.height(16.dp))
                    
                    // 滑块
                    val context = LocalContext.current
                    Slider(
                        value = currentSpeed.value,
                        onValueChange = { 
                            currentSpeed.value = (it * 10).toInt().toFloat() / 10.0f
                            VibrationManager.lightTap(context)
                        },
                        valueRange = 0.25f..4.0f,
                        steps = 37, // 0.25 到 4.0，每0.1一个刻度，共38个点，steps=37
                        onValueChangeFinished = {
                            vm.setPlaybackSpeed(currentSpeed.value)
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary,
                            inactiveTrackColor = MaterialTheme.colorScheme.onSurface.copy(0.3f)
                        )
                    )
                    Spacer(Modifier.height(8.dp))
                    
                    // 速度范围提示
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("0.25x", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                        Text("4.0x", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface.copy(0.5f))
                    }
                    Spacer(Modifier.height(24.dp))
                    
                    // 快捷速度按钮
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly
                    ) {
                        listOf(0.5f, 1.0f, 1.5f).forEach { speed ->
                            Surface(
                                onClick = {
                                    currentSpeed.value = speed
                                    vm.setPlaybackSpeed(speed)
                                },
                                shape = RoundedCornerShape(16.dp),
                                color = if (currentSpeed.value == speed) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant
                                },
                                modifier = Modifier.padding(vertical = 4.dp)
                            ) {
                                Text(
                                    text = "${speed}x",
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                    fontSize = 13.sp,
                                    color = if (currentSpeed.value == speed) {
                                        MaterialTheme.colorScheme.onPrimary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlaybackSpeedDialog = false }) {
                    Text("确定")
                }
            },
            dismissButton = {
                TextButton(onClick = {
                    // 恢复默认速度
                    currentSpeed.value = 1.0f
                    vm.setPlaybackSpeed(1.0f)
                    showPlaybackSpeedDialog = false
                }) {
                    Text("重置")
                }
            },
            containerColor = MaterialTheme.colorScheme.surface
        )
    }

    // 播放模式选择弹窗
    if (showPlayModeDialog) {
        AlertDialog(
            onDismissRequest = { showPlayModeDialog = false },
            title = {
                Text(
                    "播放模式",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp
                )
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    PlaybackMode.entries.forEach { mode ->
                        val isSelected = vm.playMode.value == mode
                        Surface(
                            onClick = {
                                vm.setPlayMode(mode)
                                showPlayModeDialog = false
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.primary.copy(0.12f)
                            } else {
                                Color.Transparent
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // 图标
                                val customIconRes = mode.getCustomIconRes()
                                if (customIconRes != null) {
                                    Icon(
                                        painter = painterResource(id = customIconRes),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    Icon(
                                        imageVector = mode.getIcon(),
                                        contentDescription = null,
                                        modifier = Modifier.size(24.dp),
                                        tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                // 标签
                                Text(
                                    text = mode.label,
                                    fontSize = 15.sp,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                // 选中勾选
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                        // 分隔线（除了最后一项）
                        if (mode != PlaybackMode.entries.last()) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                color = MaterialTheme.colorScheme.onSurface.copy(0.06f)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showPlayModeDialog = false }) {
                    Text("关闭")
                }
            },
            shape = RoundedCornerShape(24.dp),
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        )
    }
}

/**
 * 分p视频胶囊标识，与歌单详情页样式一致
 */
@Composable
fun MultiPageTaijiBadge(
    pageIndex: Int,
    pageCount: Int,
    modifier: Modifier = Modifier
) {
    Badge(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    ) {
        Text("P$pageIndex/$pageCount", fontSize = 11.sp)
    }
}

@Composable
fun PreviewBadge(modifier: Modifier = Modifier) {
    Badge(
        containerColor = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        modifier = modifier
    ) {
        Text("试听", fontSize = 11.sp)
    }
}

/**
 * 逐字歌词列表（仿 Neri AppleMusicLyric）。
 * 外层仅依赖 currentIndex（VM 每 500ms 更新一次），避免逐帧重组。
 * 当前行内的逐字动画由 AppleMusicActiveLine 内部自行驱动。
 */
@Composable
fun LyricList(vm: MusicViewModel) {
    val listState = rememberLazyListState()
    val currentIndex by vm.currentLineIndex
    // currentPosition 读取仅用于传递给当前行做内部动画，不用于外层重组判断
    val currentPositionMs by remember { derivedStateOf { vm.currentPosition.longValue } }

    LaunchedEffect(currentIndex) {
        if (vm.currentLrc.isNotEmpty())
            listState.animateScrollToItem(currentIndex)
    }

    val transByIndex = remember(vm.currentLrc.size, vm.currentTranslatedLrc.size) {
        matchTranslationsToLineIndices(vm.currentLrc, vm.currentTranslatedLrc)
    }
    // 罗马音与主歌词的时间轴对齐
    val romaByIndex = remember(vm.currentLrc.size, vm.currentRomaLrc.size) {
        matchTranslationsToLineIndices(vm.currentLrc, vm.currentRomaLrc)
    }

    val activeColor = MaterialTheme.colorScheme.primary
    val playedColor = Color.White.copy(alpha = 0.55f)
    val inactiveColor = Color.White.copy(alpha = 0.30f)

    // 读取歌词字体大小设置
    val context = LocalContext.current
    val lyricFontSize = remember {
        mutableStateOf(PlaybackSettingsStore.getLyricFontSize(context))
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .verticalEdgeFade(fadeHeight = 72.dp),
        contentAlignment = Alignment.Center
    ) {
        val centerPad = maxHeight / 5f
        val navBarPadding = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.Start,
            contentPadding = PaddingValues(top = centerPad, bottom = centerPad + navBarPadding)
        ) {
            itemsIndexed(vm.currentLrc, key = { idx, line -> "${line.startTimeMs}:${line.endTimeMs}:$idx" }) { index, line ->
                val isCurrent by remember {
                    derivedStateOf { index == currentIndex }
                }
                val isPlayed by remember {
                    derivedStateOf { index < currentIndex }
                }

                Column(
                    horizontalAlignment = Alignment.Start,
                    modifier = Modifier
                        .fillMaxWidth()
                        // 点击跳转的水波纹裁到圆角里，行内命中区域不变
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { vm.seekTo(line.startTimeMs) }
                        .padding(vertical = 8.dp)
                ) {
                    if (isCurrent) {
                        AppleMusicActiveLine(
                            line = line,
                            currentTimeMs = currentPositionMs,
                            activeColor = activeColor,
                            inactiveColor = activeColor.copy(alpha = 0.30f),
                            fontSize = lyricFontSize.value.sp,
                            fadeWidth = 12.dp
                        )
                    } else {
                        Text(
                            text = line.text,
                            color = if (isPlayed) playedColor else inactiveColor,
                            fontSize = lyricFontSize.value.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Start,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    transByIndex[index]?.let { t ->
                        Text(
                            text = t.text,
                            color = if (isCurrent) activeColor.copy(alpha = 0.85f)
                                    else Color.White.copy(alpha = if (isPlayed) 0.55f else 0.30f),
                            fontSize = (lyricFontSize.value * 0.78f).sp,
                            fontWeight = FontWeight.Normal,
                            textAlign = TextAlign.Start,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 4.dp, bottom = 2.dp).fillMaxWidth()
                        )
                    }
                    // 罗马音：固定在翻译下方，比翻译再低一档；当前行有逐字时间戳时同样逐字
                    romaByIndex[index]?.let { r ->
                        if (isCurrent && !r.words.isNullOrEmpty()) {
                            AppleMusicActiveLine(
                                line = r,
                                currentTimeMs = currentPositionMs,
                                activeColor = activeColor.copy(alpha = 0.9f),
                                inactiveColor = Color.White.copy(alpha = 0.28f),
                                fontSize = (lyricFontSize.value * 0.72f).sp,
                                fadeWidth = 10.dp
                            )
                        } else {
                            Text(
                                text = r.text,
                                color = if (isCurrent) activeColor.copy(alpha = 0.72f)
                                        else Color.White.copy(alpha = if (isPlayed) 0.46f else 0.26f),
                                fontSize = (lyricFontSize.value * 0.72f).sp,
                                fontWeight = FontWeight.Normal,
                                textAlign = TextAlign.Start,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(top = 2.dp).fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 歌词控件上下边界渐变模糊
 * 参考 NeriPlayer 实现，使用 DstIn 混合模式绘制垂直渐变遮罩
 */
private fun Modifier.verticalEdgeFade(fadeHeight: Dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val edge = (fadeHeight.toPx() / size.height).coerceIn(0f, 0.5f)
        val brush = Brush.verticalGradient(
            colorStops = arrayOf(
                0.0f       to Color.Transparent,
                edge       to Color.Black,
                (1f - edge) to Color.Black,
                1.0f       to Color.Transparent
            )
        )
        drawRect(brush = brush, size = size, blendMode = BlendMode.DstIn)
    }

/**
 * 格式化时间
 * 将毫秒转换为 mm:ss 格式
 * @param ms 毫秒数
 * @return 格式化后的时间字符串
 */
fun formatTime(ms: Long): String {
    val totalSec = ms / 1000
    val min = totalSec / 60
    val sec = totalSec % 60
    return "%02d:%02d".format(min, sec)
}

@Composable
fun AddPlaylistToQueueDialog(
    vm: MusicViewModel,
    onDismiss: () -> Unit,
    onPlaylistSelected: (PlaylistQueueItem) -> Unit
) {
    val context = LocalContext.current
    var userPlaylists by remember { mutableStateOf<List<UserSyncedPlaylist>>(emptyList()) }
    var homePlaylists by remember { mutableStateOf<List<HomePlaylistInfo>>(emptyList()) }
    var selectedTab by remember { mutableIntStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    val scope = rememberCoroutineScope()
    
    LaunchedEffect(Unit) {
        isLoading = true
        userPlaylists = PlaylistDataStore.getAll(context)
        homePlaylists = PlaylistSyncManager.getAllHomePlaylists()
        isLoading = false
    }
    
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("添加到播放队列") },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                if (isLoading) {
                    Box(modifier = Modifier.fillMaxWidth().height(200.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else {
                    TabRow(selectedTabIndex = selectedTab) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            text = { Text("我的歌单") }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            text = { Text("推荐歌单") }
                        )
                    }
                    
                    Spacer(modifier = Modifier.height(16.dp))
                    
                    when (selectedTab) {
                        0 -> {
                            if (userPlaylists.isEmpty()) {
                                Text(
                                    "暂无歌单",
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(vertical = 32.dp)
                                )
                            } else {
                                LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                    items(userPlaylists, key = { it.id.ifBlank { it.name } }) { playlist ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    onPlaylistSelected(
                                                        PlaylistQueueItem(
                                                            id = playlist.id,
                                                            name = playlist.name,
                                                            coverPic = playlist.coverPic,
                                                            songs = playlist.songs
                                                        )
                                                    )
                                                }
                                                .padding(vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            AsyncImage(
                                                model = playlist.coverPic,
                                                contentDescription = null,
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .clip(RoundedCornerShape(8.dp)),
                                                contentScale = ContentScale.Crop,
                                                error = painterResource(id = getRandomPlaceholderId())
                                            )
                                            Spacer(modifier = Modifier.width(12.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = playlist.name,
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    fontSize = 15.sp,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = "${playlist.songs.size} 首",
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 12.sp
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Default.Add,
                                                contentDescription = "添加",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        Divider(color = MaterialTheme.colorScheme.onSurface.copy(0.1f))
                                    }
                                }
                            }
                        }
                        1 -> {
                            LazyColumn(modifier = Modifier.heightIn(max = 300.dp)) {
                                items(homePlaylists, key = { it.playlistId.ifBlank { it.name } }) { playlist ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable {
                                                scope.launch {
                                                    val songs = PlaylistSyncManager.fetchPlaylist(playlist.playlistId, context)
                                                    if (!songs.isNullOrEmpty()) {
                                                        onPlaylistSelected(
                                                            PlaylistQueueItem(
                                                                id = playlist.playlistId,
                                                                name = playlist.name,
                                                                coverPic = playlist.coverUrl,
                                                                songs = songs
                                                            )
                                                        )
                                                    }
                                                }
                                            }
                                            .padding(vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AsyncImage(
                                            model = playlist.coverUrl,
                                            contentDescription = null,
                                            modifier = Modifier
                                                .size(48.dp)
                                                .clip(RoundedCornerShape(8.dp)),
                                            contentScale = ContentScale.Crop,
                                            error = painterResource(id = getRandomPlaceholderId())
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = playlist.name,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                fontSize = 15.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = playlist.subTitle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                fontSize = 12.sp,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "添加",
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Divider(color = MaterialTheme.colorScheme.onSurface.copy(0.1f))
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("取消")
            }
        },
        containerColor = MaterialTheme.colorScheme.surface
    )
}
