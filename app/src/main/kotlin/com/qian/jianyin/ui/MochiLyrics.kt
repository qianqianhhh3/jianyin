package com.qian.jianyin

import android.content.ClipData
import android.content.ClipboardManager
import android.os.Build
import android.widget.Toast
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.platform.LocalDensity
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
import com.qian.jianyin.ui.components.CirroSprings
import com.qian.jianyin.util.VibrationManager
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import kotlin.math.abs

@Composable
internal fun MochiLyrics(vm: MusicViewModel, song: Song, preview: State<Long?>) {
    val context = LocalContext.current
    val lines = vm.currentLrc.toList()
    val colors = MaterialTheme.colorScheme
    val empty = remember(lines) { lines.all { it.text.isBlank() || it.text.trim() == "暂无歌词" } }
    if (empty) {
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
    val clock = rememberLyricClock(vm.player, preview)
    val seeking by remember(preview) { derivedStateOf { preview.value != null } }
    val playing = vm.isPlaying.value && !vm.isLoading.value && !seeking
    val gaps = remember(lines) { lyricGaps(lines) }
    val current by remember(lines, clock) {
        derivedStateOf { findCurrentLineIndex(lines, clock.value) }
    }
    // 间奏与下一句共用一个锚点，呼吸点收起后歌词自然接替它。
    val interlude by remember(lines, current, clock) {
        derivedStateOf {
            val next = if (clock.value < lines[current].startTimeMs) current else current + 1
            next.takeIf { gaps[it]?.let { start -> clock.value >= start } == true }
        }
    }
    val target = interlude ?: current
    val list = rememberLazyListState(initialFirstVisibleItemIndex = target)
    val motion = remember { LyricFollowMotion() }
    val density = LocalDensity.current
    val blurEffects = remember(density) {
        if (Build.VERSION.SDK_INT < 31) emptyList() else List(9) { step ->
            val radius = with(density) { (step * 0.22f).dp.toPx() }
            if (step == 0) null else BlurEffect(radius, radius)
        }
    }
    val dragging by list.interactionSource.collectIsDraggedAsState()
    var browsing by remember { mutableStateOf(false) }
    var pressed by remember(lines) { mutableStateOf<Int?>(null) }
    var sharing by remember(lines) { mutableStateOf<Int?>(null) }
    val inspecting = pressed != null || sharing != null
    val manual = dragging || browsing || inspecting

    LaunchedEffect(dragging, inspecting, seeking) {
        if (seeking) {
            browsing = false
        } else if (dragging || inspecting) {
            browsing = true
        } else if (browsing) {
            snapshotFlow { list.isScrollInProgress }.first { !it }
            delay(3500)
            browsing = false
        }
    }

    val speed = vm.playbackSpeed.value
    LaunchedEffect(target, manual, seeking, translations, readings) {
        if (manual && !seeking) return@LaunchedEffect
        val interval = lines.getOrNull(target + 1)?.let {
            it.startTimeMs - lines[target].startTimeMs
        } ?: 1000L
        motion.follow(list, target, seeking, (interval / speed.coerceAtLeast(0.1f)).toLong())
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val anchor = maxHeight * 0.30f
        LazyColumn(
            state = list,
            modifier = Modifier.fillMaxSize().verticalEdgeFade(minOf(56.dp, maxHeight * 0.15f)),
            contentPadding = PaddingValues(top = anchor, bottom = maxHeight - anchor)
        ) {
            itemsIndexed(lines, key = { i, line -> "$i:${line.startTimeMs}" }) { index, line ->
                val distance = abs(index - target)
                val singing by remember(line, clock) {
                    derivedStateOf {
                        !line.words.isNullOrEmpty() && clock.value in line.startTimeMs until line.endTimeMs
                    }
                }
                val active = singing || (index == current && interlude == null)
                val interaction = remember { MutableInteractionSource() }
                val touching by interaction.collectIsPressedAsState()
                val alpha by animateFloatAsState(
                    when {
                        active || touching -> 1f
                        manual -> 0.85f
                        distance <= 1 -> 0.58f
                        distance == 2 -> 0.44f
                        else -> 0.34f
                    }, tween(260), label = "lyricAlpha"
                )
                val scale by animateFloatAsState(
                    when {
                        touching -> 0.95f
                        active -> 1f
                        else -> 0.98f
                    },
                    if (touching) CirroSprings.crisp(280) else CirroSprings.smooth(if (active) 540 else 340),
                    label = "lyricScale"
                )
                val depth by animateFloatAsState(
                    if (active || manual || seeking || touching) 0f else (distance * 3f).coerceAtMost(8f),
                    tween(if (seeking) 0 else if (manual) 100 else 300), label = "lyricDepth"
                )
                Column(Modifier.graphicsLayer { translationY = motion.offset(index - target) }) {
                    gaps[index]?.let { start ->
                        AnimatedVisibility(
                            visible = interlude == index,
                            enter = expandVertically(expandFrom = Alignment.Top, animationSpec = tween(200)),
                            exit = shrinkVertically(shrinkTowards = Alignment.Top, animationSpec = tween(260))
                        ) {
                            InterludeDots(clock, start, line.startTimeMs)
                        }
                    }
                    Column(
                        Modifier.fillMaxWidth()
                            .clip(MochiRoundedRectangle(18.dp))
                            .combinedClickable(
                                interactionSource = interaction,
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
                                renderEffect = blurEffects.getOrNull(depth.toInt())
                                scaleX = scale
                                scaleY = scale
                                transformOrigin = TransformOrigin(0f, 0.5f)
                            }
                            .padding(horizontal = 8.dp, vertical = 13.dp)
                    ) {
                        LyricText(clock, playing, line, active, size)
                        translations[index]?.let {
                            Spacer(Modifier.height(6.dp))
                            LyricText(clock, playing, it, active, size * 0.72f, secondary = true)
                        }
                        readings[index]?.let {
                            Spacer(Modifier.height(4.dp))
                            LyricText(clock, playing, it, active, size * 0.65f, secondary = true)
                        }
                    }
                }
            }
        }
        if (browsing && !dragging && !inspecting && !seeking) {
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
    clock: State<Long>,
    playing: Boolean,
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
            clock = clock,
            activeColor = color,
            inactiveColor = ink.copy(alpha = 0.38f),
            fontSize = size,
            fadeWidth = if (secondary) 10.dp else 16.dp,
            playing = playing,
            weight = if (secondary) FontWeight.Medium else FontWeight.Bold,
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
