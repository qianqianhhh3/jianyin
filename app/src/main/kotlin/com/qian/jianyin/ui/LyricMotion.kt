package com.qian.jianyin

import androidx.compose.animation.core.animate
import ui.feice.mochi.anim.MochiSprings
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.isActive
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// 整个面板共用播放器时钟。暂停时只接收跳转事件，拖动时以预览值为准。
@Composable
internal fun rememberLyricClock(player: Player, preview: State<Long?>): State<Long> {
    val time = remember(player) { mutableLongStateOf(player.currentPosition) }
    var running by remember(player) { mutableStateOf(player.isPlaying) }
    var discontinuity by remember(player) { mutableIntStateOf(0) }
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
                discontinuity++
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener) }
    }
    LaunchedEffect(player, running, discontinuity) {
        if (!running) return@LaunchedEffect
        val cursor = LyricFrameClock({ player.currentPosition }, { player.playbackParameters.speed })
        while (isActive) {
            withFrameNanos { nanos ->
                time.longValue = cursor.frame(nanos)
            }
        }
    }
    return remember(time, preview) { derivedStateOf { preview.value ?: time.longValue } }
}

// 音频位置有时连续几帧不变。按屏幕帧时间推进，定时对齐播放器，避免圆点跟着采样跳动。
internal class LyricFrameClock(
    private val readPosition: () -> Long,
    private val readSpeed: () -> Float
) {
    private var previousNs = -1L
    private var sampledNs = -1L
    private var positionMs = 0.0
    private var rate = 1.0

    fun frame(nanos: Long): Long {
        if (previousNs >= 0L) positionMs += (nanos - previousNs) * rate / 1_000_000.0
        if (sampledNs < 0L || nanos - sampledNs >= 100_000_000L) {
            val sample = readPosition().toDouble()
            val error = sample - positionMs
            val speed = readSpeed().toDouble()
            if (sampledNs < 0L || abs(error) > 200.0) {
                positionMs = sample
                rate = speed
            } else {
                // 小误差靠轻微变速消化，不能让呼吸或逐字高亮反向。
                rate = speed + (error / 400.0).coerceIn(-speed * 0.12, speed * 0.12)
            }
            sampledNs = nanos
        }
        previousNs = nanos
        return positionMs.toLong()
    }
}

internal fun LyricEntry.lastVocalEnd(): Long? =
    words?.lastOrNull { it.endTimeMs > it.startTimeMs && it.endTimeMs > startTimeMs }?.endTimeMs

internal fun lyricGaps(lines: List<LyricEntry>): Map<Int, Long> = buildMap {
    var vocalEnd = 0L
    lines.forEachIndexed { index, line ->
        if (line.startTimeMs - vocalEnd >= 5000L) put(index, vocalEnd)
        val next = lines.getOrNull(index + 1)?.startTimeMs ?: return@forEachIndexed
        val end = line.lastVocalEnd() ?: when {
            // LRC 有时间戳空行时，解析器已经把它作为结束时间。
            line.endTimeMs != next -> line.endTimeMs
            // 只有起点的 LRC，至少相隔 10 秒才估算；长句多留一些演唱时间。
            next - line.startTimeMs >= 10_000L -> {
                // 中文按单字、拉丁字母按较短音节估算，标点和空格不计时。
                val vocalMs = line.text.sumOf { char ->
                    when {
                        !char.isLetterOrDigit() -> 0L
                        char.code < 0x100 -> 110L
                        else -> 330L
                    }
                }
                line.startTimeMs + vocalMs.coerceIn(4500L, 9000L)
            }
            else -> next
        }
        vocalEnd = maxOf(vocalEnd, end)
    }
}

internal val InterludeHeight = 44.dp

@Composable
internal fun InterludeDots(clock: State<Long>, start: Long, end: Long) {
    val color = MaterialTheme.colorScheme.primary
    Canvas(
        Modifier.width(78.dp).height(InterludeHeight).padding(start = 10.dp)
            .graphicsLayer { translationY = -size.height }
            .semantics { contentDescription = if (start == 0L) "前奏" else "间奏" }
    ) {
        val now = clock.value
        val elapsed = (now - start).coerceAtLeast(0L)
        val remaining = (end - now).coerceAtLeast(0L)
        val fade = min(elapsed / 320f, remaining / 260f).coerceIn(0f, 1f)
        val phase = 2 * PI * (elapsed % 1680L) / 1680.0
        repeat(3) { dot ->
            val wave = (0.5 + 0.5 * sin(phase - dot * 1.12)).toFloat()
            val countdown = (3f - remaining / 1000f - dot).coerceIn(0f, 1f)
            val level = wave * 0.65f + countdown * 0.35f
            drawCircle(
                color = color,
                alpha = (0.38f + 0.62f * level) * fade,
                radius = (4.4f + level * 1.6f).dp.toPx(),
                center = Offset((7 + 19 * dot).dp.toPx(), size.height / 2 - level * 3.dp.toPx())
            )
        }
    }
}

// 波形最大斜率约为 3.08。最多叠加四行时，延迟速度仍小于列表速度，避免后排先退再进。
internal fun followLag(t: Float, delta: Float, itemSize: Int): Float {
    if (delta <= 0f || t >= 1f) return 0f
    val wave = 4f * t * (1f - t)
    return wave * wave * min(delta, itemSize.toFloat()) * 0.065f
}

// 真实列表移动负责命中测试和定位；仅在翻行途中给后续行一个受限的跟随延迟。
@Stable
internal class LyricFollowMotion {
    private var phase by mutableFloatStateOf(0f)

    private var remainder by mutableFloatStateOf(0f)

    fun offset(relativeIndex: Int): Float = remainder + phase * relativeIndex.coerceIn(0, 4)

    suspend fun follow(list: LazyListState, index: Int, immediate: Boolean, intervalMs: Long) {
        val item = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }
        if (immediate || item == null) {
            list.scrollToItem(index)
            return
        }
        val delta = item.offset.toFloat()
        if (abs(delta) < 1f) return
        val duration = (intervalMs * 0.48f).toInt().coerceIn(145, 445)
        try {
            list.scroll {
                var consumed = 0f
                val spring = MochiSprings.bouncy(duration, extraBounce = -0.06, visibilityThreshold = 0.0003f)
                animate(0f, 1f, animationSpec = spring) { t, _ ->
                    // 列表布局只接受整像素，剩余的小数位移交给每行的合成层。
                    val desired = delta * t
                    val pixels = desired.roundToInt()
                    consumed += scrollBy(pixels - consumed)
                    remainder = pixels - desired
                    phase = followLag(t, delta, item.size)
                }
            }
        } finally {
            remainder = 0f
            phase = 0f
        }
    }
}
