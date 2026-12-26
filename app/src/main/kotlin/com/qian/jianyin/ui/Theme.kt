package com.qian.jianyin.ui

import androidx.activity.compose.LocalActivity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.Density
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.materialkolor.rememberDynamicColorScheme
import com.qian.jianyin.DownloadSettingsStore
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiSegmentedControl
import ui.feice.mochi.effect.content.MochiThemeRevealHost
import ui.feice.mochi.effect.content.MochiThemeRevealState
import ui.feice.mochi.effect.content.rememberMochiThemeRevealState
import ui.feice.mochi.effect.content.revealIfShadeChanges
import ui.feice.mochi.theme.DefaultKeyColor
import ui.feice.mochi.theme.MochiColorScheme
import ui.feice.mochi.theme.darkColorScheme as mochiDarkColorScheme
import ui.feice.mochi.theme.lightColorScheme as mochiLightColorScheme

// 内置主题直接沿用 Mochi 的色阶，让 Material 组件与 Mochi 页面共用同一套颜色。
private val BuiltInDark by lazy { mochiDarkColorScheme().toMaterialScheme() }
private val BuiltInLight by lazy { mochiLightColorScheme().toMaterialScheme() }

private fun MochiColorScheme.toMaterialScheme(): ColorScheme {
    val base = if (isDark) darkColorScheme() else lightColorScheme()
    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        inversePrimary = inversePrimary,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        surfaceVariant = surfaceVariant,
        onSurfaceVariant = onSurfaceVariant,
        surfaceTint = surfaceTint,
        inverseSurface = inverseSurface,
        inverseOnSurface = inverseOnSurface,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        outline = outline,
        outlineVariant = outlineVariant,
        scrim = scrim,
        surfaceBright = surfaceBright,
        surfaceDim = surfaceDim,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest
    )
}

// 只在主窗口记录触点和截取旧主题，桌面歌词浮窗仍单独使用 JianYinTheme。
internal val LocalThemeReveal = staticCompositionLocalOf<MochiThemeRevealState?> { null }

// 主窗口进入界面字体缩放前的系统字号。全屏播放器歌词用它还原系统字号，继续只跟随歌词自己的设置。
internal val LocalBaseFontScale = staticCompositionLocalOf<Float?> { null }

/** 让局部内容忽略「界面字体大小」，重新使用系统字号。 */
@Composable
internal fun WithoutUiFontScale(content: @Composable () -> Unit) {
    val base = LocalBaseFontScale.current
    val density = LocalDensity.current
    if (base == null || base == density.fontScale) {
        content()
    } else {
        CompositionLocalProvider(
            LocalDensity provides Density(density.density, base),
            content = content
        )
    }
}

@Composable
internal fun JianYinAppTheme(content: @Composable () -> Unit) {
    val reveal = rememberMochiThemeRevealState()
    val uiFontScale by DownloadSettingsStore.uiFontScaleFlow.collectAsState()
    val density = LocalDensity.current
    CompositionLocalProvider(
        LocalThemeReveal provides reveal,
        LocalBaseFontScale provides density.fontScale,
        LocalDensity provides Density(density.density, density.fontScale * uiFontScale)
    ) {
        MochiThemeRevealHost(reveal, Modifier.fillMaxSize()) {
            JianYinTheme {
                val window = LocalActivity.current?.window
                val view = LocalView.current
                val dark = MaterialTheme.colorScheme.background.luminance() < 0.5f
                if (window != null) {
                    DisposableEffect(window, view, dark) {
                        val bars = WindowCompat.getInsetsController(window, view)
                        val previous = bars.isAppearanceLightStatusBars
                        bars.isAppearanceLightStatusBars = !dark
                        onDispose { bars.isAppearanceLightStatusBars = previous }
                    }
                }
                content()
            }
        }
    }
}

private fun isDarkMode(mode: Int, systemDark: Boolean) = when (mode) {
    1 -> false
    2 -> true
    else -> systemDark
}

@Composable
internal fun DarkModeSelector(mode: Int, modifier: Modifier = Modifier) {
    val reveal = LocalThemeReveal.current
    val context = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    MochiSegmentedControl(
        selectedIndex = mode.coerceIn(0, 2),
        onSelect = { next ->
            reveal.revealIfShadeChanges(isDarkMode(mode, systemDark), isDarkMode(next, systemDark)) {
                DownloadSettingsStore.setDarkMode(context, next)
            }
        },
        items = persistentListOf("跟随系统", "浅色", "深色"),
        modifier = modifier.fillMaxWidth()
    )
}

@Composable
fun JianYinTheme(content: @Composable () -> Unit) {
    val darkModeSetting by DownloadSettingsStore.darkModeFlow.collectAsState()
    val themeSource by DownloadSettingsStore.themeSourceFlow.collectAsState()
    val seedColorLong by DownloadSettingsStore.seedColorFlow.collectAsState()
    val coverColorLong by DownloadSettingsStore.coverColorFlow.collectAsState()

    val darkTheme = isDarkMode(darkModeSetting, isSystemInDarkTheme())

    // 计算目标种子色
    val targetSeed = when {
        themeSource == 2 -> {
            if (coverColorLong != 0L) ThemeColorUtil.seedLongToColor(coverColorLong)
            else if (seedColorLong != 0L) ThemeColorUtil.seedLongToColor(seedColorLong)
            else null
        }
        (themeSource == 1 || themeSource == 3) && seedColorLong != 0L -> ThemeColorUtil.seedLongToColor(seedColorLong)
        else -> null
    }

    // 平滑动画过渡种子色（歌曲切换时颜色渐变）
    val animatedSeed by animateColorAsState(
        targetValue = targetSeed ?: DefaultKeyColor,
        animationSpec = tween(durationMillis = 600)
    )

    // materialkolor 生成标准 Material You 配色方案
    val colorScheme = if (targetSeed != null) {
        rememberDynamicColorScheme(seedColor = animatedSeed, isDark = darkTheme)
    } else {
        if (darkTheme) BuiltInDark else BuiltInLight
    }

    MaterialTheme(colorScheme = colorScheme, content = content)
}
