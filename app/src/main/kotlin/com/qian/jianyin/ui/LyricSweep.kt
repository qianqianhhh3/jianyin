package com.qian.jianyin

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FloatSpringSpec
import ui.feice.mochi.anim.MochiSprings
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.ResolvedTextDirection
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.text.BreakIterator
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min

// 每个时间片保留原文的 UTF-16 区间。中文多字音节按字素拆分，英文单词保持整体字形。
internal data class LyricSlice(val first: Int, val limit: Int, val start: Long, val end: Long)

internal fun timedSlices(line: LyricEntry): List<LyricSlice> = buildList {
    val text = line.text
    val boundaries = BreakIterator.getCharacterInstance().apply { setText(text) }
    var offset = 0
    for (word in line.words.orEmpty()) {
        if (offset >= text.length) break
        val first = offset
        offset += word.charCount.coerceIn(0, text.length - offset)
        if (offset == first || word.endTimeMs <= word.startTimeMs) continue
        val cuts = mutableListOf(first)
        var cursor = boundaries.following(first)
        while (cursor in (first + 1) until offset) {
            val cp = text.codePointAt(cursor)
            if (Character.isIdeographic(cp) || cp in 0x3040..0x30ff || cp in 0xac00..0xd7af) cuts += cursor
            cursor = boundaries.next()
        }
        cuts += offset
        val duration = word.endTimeMs - word.startTimeMs
        for (i in 0 until cuts.lastIndex) {
            val from = cuts[i]
            val to = cuts[i + 1]
            if ((from until to).all { text[it].isWhitespace() }) continue
            add(LyricSlice(from, to,
                word.startTimeMs + duration * i / cuts.lastIndex,
                word.startTimeMs + duration * (i + 1) / cuts.lastIndex))
        }
    }
}

internal data class SweepSegment(val start: Long, val end: Long, val from: Float, val to: Float) {
    fun center(time: Long): Float {
        val t = ((time - start).toFloat() / (end - start).coerceAtLeast(1L)).coerceIn(0f, 1f)
        return from + (to - from) * t
    }
}

private data class WordBounds(val timing: LyricSlice, val left: Float, val right: Float)
private data class SweepRow(
    val top: Float, val bottom: Float, val words: List<WordBounds>,
    val segments: List<SweepSegment>, val mask: Brush
)

// 每个视觉行独立计算扫光。首尾多走半个字宽，使遮罩完整进入、离开字形。
private fun TextLayoutResult.prepareRows(slices: List<LyricSlice>, feather: Float): List<SweepRow> {
    return (0 until lineCount).mapNotNull { row ->
        val first = getLineStart(row)
        val limit = getLineEnd(row, visibleEnd = true)
        val words = slices.mapNotNull part@{ slice ->
            val a = max(slice.first, first)
            val b = min(slice.limit, limit)
            if (a >= b) return@part null
            var bounds = getBoundingBox(a)
            for (i in a + 1 until b) {
                val glyph = getBoundingBox(i)
                bounds = bounds.copy(left = min(bounds.left, glyph.left), right = max(bounds.right, glyph.right))
            }
            val duration = slice.end - slice.start
            fun at(i: Int) = slice.start + duration * (i - slice.first) / (slice.limit - slice.first)
            WordBounds(LyricSlice(a, b, at(a), at(b)), bounds.left, bounds.right)
        }
        if (words.isEmpty()) return@mapNotNull null
        val rtl = getParagraphDirection(first) == ResolvedTextDirection.Rtl
        val direction = if (rtl) -1f else 1f
        var boundary = if (rtl) getLineRight(row) + feather / 2 else getLineLeft(row) - feather / 2
        val segments = words.mapIndexed { i, word ->
            val next = words.getOrNull(i + 1)
            val start = word.timing.start
            val end = min(word.timing.end, next?.timing?.start ?: Long.MAX_VALUE)
            val destination = if (next == null) {
                if (rtl) getLineLeft(row) - feather / 2 else getLineRight(row) + feather / 2
            } else {
                val edge = if (rtl) min(word.left, next.right) else max(word.right, next.left)
                val lag = when (word.timing.limit - word.timing.first) {
                    1, 2 -> 0f
                    3 -> 0.25f
                    else -> 0.38f
                }
                edge - direction * lag * feather
            }
            SweepSegment(start, end, boundary, destination).also { boundary = destination }
        }
        val mask = Brush.horizontalGradient(
            if (rtl) listOf(Color.White, Color.Transparent) else listOf(Color.Transparent, Color.White),
            startX = -feather / 2, endX = feather / 2
        )
        // 遮罩按时间顺序推进，裁剪边界按视觉顺序排列，兼容从右到左的歌词。
        SweepRow(getLineTop(row), getLineBottom(row), words.sortedBy { it.left }, segments, mask)
    }
}

// 用播放时间采样同一条 Mochi 弹簧，暂停、拖动和字号预览都不需要为每个字启动协程。
private val liftSpring = MochiSprings.bouncy<Float>(600, extraBounce = 0.12).let {
    FloatSpringSpec(dampingRatio = it.dampingRatio, stiffness = it.stiffness)
}

internal fun wordLift(ageMs: Long, durationMs: Long): Float {
    val elapsed = ageMs + 40L
    if (elapsed <= 0L) return 0f
    val span = 460L + durationMs.coerceIn(0L, 1200L) * 3 / 10
    if (elapsed >= span * 3) return 1f
    return liftSpring.getValueFromNanos(elapsed * 600_000_000L / span, 0f, 1f, 0f)
}

// 长音强调直接按播放时间采样，暂停、拖动和回退时无需重启动画。
internal fun lyricResponse(elapsedMs: Long, responseMs: Float): Float {
    if (elapsedMs <= 0) return 0f
    val x = elapsedMs * (2.0 * Math.PI) / responseMs
    return (1.0 - (1.0 + x) * exp(-x)).toFloat()
}

@Composable
internal fun LyricText(
    clock: State<Long>, line: LyricEntry, active: Boolean, size: TextUnit,
    secondary: Boolean = false, modifier: Modifier = Modifier
) {
    val colors = MaterialTheme.colorScheme
    val target = if (active) colors.primary else colors.onSurface
    val ink = animateColorAsState(target.copy(alpha = if (secondary) 0.78f else 1f), tween(180), label = "lyricInk")
    val focus = animateFloatAsState(if (active) 1f else 0f, MochiSprings.crisp(340), visibilityThreshold = 0.001f, label = "lyricLift")
    val slices = remember(line) { if (line.words.isNullOrEmpty()) emptyList() else timedSlices(line) }
    var layout by remember(line.text) { mutableStateOf<TextLayoutResult?>(null) }
    val lifted by remember(focus) { derivedStateOf { focus.value > 0f } }
    val animateWords = slices.isNotEmpty() && (active || lifted)
    val motion = if (!animateWords) Modifier else {
        Modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
            colorFilter = ColorFilter.tint(ink.value)
        }
            .drawWithCache {
                val result = layout ?: return@drawWithCache onDrawWithContent { drawContent() }
                val rows = result.prepareRows(slices, size.toPx())
                if (rows.isEmpty()) return@drawWithCache onDrawWithContent { drawContent() }
                // 复用整段排版的绘制指令，按字形区域裁出各个音节，保留连字与字距。
                val glyphs = obtainGraphicsLayer()
                // 先栅格化一次再移动，避免每帧重绘文字时基线对齐整像素。主题色由外层统一叠加。
                glyphs.compositingStrategy = androidx.compose.ui.graphics.layer.CompositingStrategy.Offscreen
                glyphs.record { drawText(result, color = Color.White) }
                val lift = 2.5.dp.toPx()
                val glow = 5.dp.toPx()
                onDrawWithContent {
                    val now = clock.value + 100L
                    val strength = focus.value.coerceIn(0f, 1f)
                    for (row in rows) {
                        val middle = (row.top + row.bottom) * 0.5f
                        for (i in row.words.indices) {
                            val word = row.words[i]
                            val timing = word.timing
                            val duration = timing.end - timing.start
                            val age = now - timing.start
                            val rise = wordLift(age, duration)
                            val emphasis = if (!secondary && timing.limit - timing.first <= 7 && duration > 1000L) {
                                val envelope = lyricResponse(age, duration.coerceAtMost(3000L).toFloat()) -
                                    lyricResponse(age - duration, 1650f)
                                envelope.coerceAtLeast(0f) * ((duration - 1000) / 1000f).coerceAtMost(1f)
                            } else 0f
                            val left = if (i == 0) 0f else (row.words[i - 1].right + word.left) / 2
                            val right = if (i == row.words.lastIndex) this.size.width else (word.right + row.words[i + 1].left) / 2
                            val pivot = Offset((word.left + word.right) / 2, middle)
                            translate(top = -lift * rise * strength) {
                                scale(1f + 0.14f * emphasis * strength, pivot) {
                                    clipRect(left, row.top, right, row.bottom) {
                                        if (emphasis > 0f) {
                                            val shadow = Shadow(Color.White.copy(alpha = 0.4f * emphasis * strength), Offset.Zero, glow)
                                            drawText(result, color = Color.Transparent, shadow = shadow)
                                        }
                                        drawLayer(glyphs)
                                    }
                                }
                            }
                        }
                        if (now < row.segments.last().end) {
                            val cue = row.segments.lastOrNull { it.start <= now } ?: row.segments.first()
                            val center = cue.center(now)
                            translate(left = center) {
                                drawRect(row.mask, Offset(-center, row.top),
                                    Size(this.size.width, row.bottom - row.top),
                                    alpha = 0.8f * strength, blendMode = BlendMode.DstOut)
                            }
                        }
                    }
                }
            }
    }
    Text(
        text = line.text, modifier = modifier.then(motion), color = if (animateWords) target else ink.value,
        style = TextStyle(
            fontWeight = if (secondary) FontWeight.Medium else FontWeight.Bold,
            fontSize = size, lineHeight = size * 1.32f, letterSpacing = 0.sp
        ),
        onTextLayout = { if (slices.isNotEmpty() && layout != it) layout = it }
    )
}
