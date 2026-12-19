package com.qian.jianyin

import androidx.compose.animation.core.animate
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.qian.jianyin.ui.components.CirroSprings
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.sin

// 整个面板共用播放器时钟。暂停时只接收跳转事件，拖动时以预览值为准。
@Composable
internal fun rememberLyricClock(player: Player, preview: State<Long?>): State<Long> {
    val time = remember(player) { mutableLongStateOf(player.currentPosition) }
    var running by remember(player) { mutableStateOf(player.isPlaying) }
    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                running = isPlaying
                time.longValue = player.currentPosition
            }

            override fun onPositionDiscontinuity(
                oldPosition: Player.PositionInfo,
                newPosition: Player.PositionInfo,
                reason: Int
            ) {
                time.longValue = newPosition.positionMs
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, running) {
        if (!running) return@LaunchedEffect
        while (isActive) {
            withFrameNanos {
                // 抑制解码时钟细小的回摆，显式 seek 由上面的监听直接落位。
                val position = player.currentPosition
                if (position >= time.longValue || time.longValue - position > 100L) {
                    time.longValue = position
                }
            }
        }
    }
    return remember(time, preview) { derivedStateOf { preview.value ?: time.longValue } }
}

// 只在确知人声结束时显示间奏，不把普通 LRC 的长句误判成停顿。
internal fun lyricGaps(lines: List<LyricEntry>): Map<Int, Long> = buildMap {
    var vocalEnd = 0L
    lines.forEachIndexed { index, line ->
        if (line.startTimeMs - vocalEnd >= 5000L) put(index, vocalEnd)
        vocalEnd = maxOf(vocalEnd, line.endTimeMs, line.words?.lastOrNull()?.endTimeMs ?: 0L)
    }
}

@Composable
internal fun InterludeDots(clock: State<Long>, start: Long, end: Long) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier.fillMaxWidth().height(54.dp).padding(start = 10.dp)
            .semantics { contentDescription = if (start == 0L) "前奏" else "间奏" }
    ) {
        val elapsed = (clock.value - start).coerceAtLeast(0L)
        val remaining = (end - clock.value).coerceAtLeast(0L)
        val enter = (elapsed / 420f).coerceIn(0f, 1f)
        val exit = (remaining / 240f).coerceIn(0f, 1f)
        repeat(3) { dot ->
            val pulse = (0.5 + 0.5 * sin(2 * PI * (elapsed / 1750.0 - dot * 0.15))).toFloat()
            val beat = (3f - remaining / 1000f - dot).coerceIn(0f, 1f)
            val level = maxOf(pulse * 0.6f, beat)
            drawCircle(
                color = color,
                alpha = (0.36f + 0.64f * level) * enter * exit,
                radius = (4.4f + level * 1.6f).dp.toPx(),
                center = Offset((7 + 19 * dot).dp.toPx(), size.height / 2 - level * 3.dp.toPx())
            )
        }
    }
}

// 真实列表移动负责命中测试和定位；仅在翻行途中给后续行一个受限的跟随延迟。
@Stable
internal class LyricFollowMotion {
    private var phase by mutableFloatStateOf(0f)

    fun offset(relativeIndex: Int): Float = phase * relativeIndex.coerceIn(0, 4)

    suspend fun follow(list: LazyListState, index: Int, immediate: Boolean, intervalMs: Long) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        if (immediate || item == null) {
            list.scrollToItem(index)
            return
        }
        val delta = item.offset.toFloat()
        if (abs(delta) < 1f) return
        val duration = (intervalMs * 0.7f).toInt().coerceIn(240, 510)
        val lag = min(abs(delta) * 0.1f, item.size * 0.09f)
        try {
            list.scroll {
                var consumed = 0f
                animate(0f, 1f, animationSpec = CirroSprings.smooth(duration, visibilityThreshold = 0.001f)) { t, _ ->
                    consumed += scrollBy(delta * t - consumed)
                    phase = if (delta > 0f) 4f * t * (1f - t) * lag else 0f
                }
            }
        } finally {
            phase = 0f
        }
    }
}
