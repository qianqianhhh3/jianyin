package com.qian.jianyin

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.animateScrollBy
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.qian.jianyin.util.VibrationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import kotlin.math.abs

@Composable
internal fun MochiLyrics(vm: MusicViewModel, song: Song) {
    val context = LocalContext.current
    val lines = vm.currentLrc.toList()
    val colors = MaterialTheme.colorScheme
    if (lines.isEmpty() || lines.all { it.text.isBlank() || it.text.trim() == "暂无歌词" }) {
        Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
            MochiIcon("musical-notes", tint = colors.onSurfaceVariant, size = 32.dp)
            Spacer(Modifier.height(12.dp))
            Text("暂无歌词", color = colors.onSurfaceVariant, style = MaterialTheme.typography.titleMedium)
        }
        return
    }

    val translated = vm.currentTranslatedLrc.toList()
    val romanized = vm.currentRomaLrc.toList()
    val translations = remember(lines, translated) { matchTranslationsToLineIndices(lines, translated) }
    val readings = remember(lines, romanized) { matchTranslationsToLineIndices(lines, romanized) }
    val size = remember { PlaybackSettingsStore.getLyricFontSize(context).sp }
    // 暂停时拖动进度条也要立即更新高亮，不能只依赖播放中的行号推送。
    val current by remember(lines) {
        derivedStateOf { findCurrentLineIndex(lines, vm.currentPosition.longValue) }
    }
    val list = rememberLazyListState(initialFirstVisibleItemIndex = current)
    val dragging by list.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    var pressed by remember(lines) { mutableStateOf<Int?>(null) }
    var sharing by remember(lines) { mutableStateOf<Int?>(null) }
    val inspecting = pressed != null || sharing != null
    val manual = dragging || browsing || inspecting

    LaunchedEffect(dragging, inspecting) {
        if (dragging || inspecting) {
            browsing = true
        } else if (browsing) {
            snapshotFlow { list.isScrollInProgress }.first { !it }
            delay(3500)
            browsing = false
        }
    }

    LaunchedEffect(current, manual, translations, readings) {
        if (manual) return@LaunchedEffect
        // LazyColumn 的 offset 从内容区起算。使用实测高度，避免翻译或折行造成偏移。
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == current }
        if (item == null) {
            list.scrollToItem(current)
        } else {
            list.animateScrollBy(item.offset.toFloat(), spring(dampingRatio = 0.86f, stiffness = 150f))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val anchor = maxHeight * 0.29f
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().verticalEdgeFade(minOf(56.dp, maxHeight * 0.15f)),
            contentPadding = PaddingValues(top = anchor, bottom = maxHeight - anchor)
        ) {
            itemsIndexed(lines, key = { i, line -> "$i:${line.startTimeMs}" }) { index, line ->
                val distance = abs(index - current)
                val active = distance == 0
                val alpha by animateFloatAsState(
                    when {
                        active -> 1f
                        manual -> 0.84f
                        distance == 1 -> 0.66f
                        distance == 2 -> 0.48f
                        else -> 0.34f
                    }, tween(300), label = "lyricAlpha"
                )
                val scale by animateFloatAsState(
                    if (active) 1f else 0.94f,
                    spring(dampingRatio = 0.82f, stiffness = 230f), label = "lyricScale"
                )
                val blur = when {
                    manual || distance < 2 || Build.VERSION.SDK_INT < 31 -> 0.dp
                    distance == 2 -> 0.55.dp
                    else -> 1.15.dp
                }
                Column(
                    Modifier.fillMaxWidth()
                        .clip(MochiRoundedRectangle(18.dp))
                        .combinedClickable(
                            onClickLabel = "跳转至此句",
                            onClick = {
                                browsing = false
                                vm.seekTo(line.startTimeMs)
                            },
                            onLongClickLabel = "复制或分享此句",
                            onLongClick = {
                                if (line.text.isNotBlank()) {
                                    VibrationManager.lightTap(context)
                                    pressed = index
                                }
                            }
                        )
                        .graphicsLayer {
                            this.alpha = alpha
                            scaleX = scale
                            scaleY = scale
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        }
                        .blur(blur)
                        .padding(horizontal = 8.dp, vertical = 13.dp)
                ) {
                    LyricText(vm, line, active, size)
                    translations[index]?.let {
                        Spacer(Modifier.height(6.dp))
                        LyricText(vm, it, active, size * 0.72f, secondary = true)
                    }
                    readings[index]?.let {
                        Spacer(Modifier.height(4.dp))
                        LyricText(vm, it, active, size * 0.65f, secondary = true)
                    }
                }
            }
        }
        if (browsing && !dragging && !inspecting) {
            TextButton(
                onClick = { browsing = false },
                modifier = Modifier.align(Alignment.BottomEnd).padding(bottom = 6.dp)
                    .background(colors.surfaceContainerHigh.copy(alpha = 0.96f), MochiCapsule)
            ) {
                MochiIcon("locate", tint = colors.primary, size = 17.dp)
                Spacer(Modifier.width(6.dp))
                Text("回到当前句")
            }
        }
    }

    pressed?.let { index ->
        val text = lines[index].text.trim()
        MochiActionsDialog(
            visible = true,
            title = "歌词",
            message = text,
            actions = listOf(
                MochiDialogAction("复制歌词") {
                    context.getSystemService(ClipboardManager::class.java)
                        .setPrimaryClip(ClipData.newPlainText(song.name, text))
                    if (Build.VERSION.SDK_INT < 33) {
                        Toast.makeText(context, "已复制歌词", Toast.LENGTH_SHORT).show()
                    }
                    pressed = null
                },
                MochiDialogAction("分享歌词", MochiDialogActionRole.Primary) {
                    pressed = null
                    if (text.length <= 240) sharing = index
                    else context.sendSong("$text\n\n《${song.name}》 · ${song.artist}")
                },
                MochiDialogAction("取消", MochiDialogActionRole.Cancel)
            ),
            onDismiss = { pressed = null }
        )
    }
    sharing?.let { index ->
        SongShareDialog(song, lines, index, singleLine = true) { sharing = null }
    }
}

@Composable
private fun LyricText(
    vm: MusicViewModel,
    line: LyricEntry,
    active: Boolean,
    size: TextUnit,
    secondary: Boolean = false
) {
    val colors = MaterialTheme.colorScheme
    val ink = if (active) lerp(colors.onSurface, colors.primary, 0.18f) else colors.onSurface
    val color = if (secondary) ink.copy(alpha = 0.78f) else ink
    if (active && !line.words.isNullOrEmpty()) {
        AppleMusicActiveLine(
            line = line,
            currentTimeMs = vm.currentPosition.longValue,
            activeColor = color,
            inactiveColor = ink.copy(alpha = 0.38f),
            fontSize = size,
            fadeWidth = if (secondary) 10.dp else 16.dp,
            playbackSpeed = if (vm.isPlaying.value && !vm.isLoading.value) vm.playbackSpeed.value else 0f,
            spec = LyricVisualSpec(glowColor = colors.primary, glowAlpha = 0.22f, glowRadiusExpanded = 24.dp)
        )
    } else {
        Text(
            text = line.text,
            color = color,
            style = TextStyle(
                fontWeight = if (secondary) FontWeight.Medium else FontWeight.Bold,
                fontSize = size,
                lineHeight = size * 1.32f,
                letterSpacing = 0.sp
            )
        )
    }
}
