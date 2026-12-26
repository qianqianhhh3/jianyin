package com.qian.jianyin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ui.feice.mochi.anim.MochiSprings
import com.qian.jianyin.ui.components.CrossfadeCover
import com.qian.jianyin.ui.components.rememberCoverPlaceholderPainter
import com.qian.jianyin.ui.components.rememberPlayerCover
import com.qian.jianyin.ui.WithoutUiFontScale
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.shape.MochiRoundedRectangle

// 标题略晚于封面起步。用同一条轨迹限定歌词可见区域，切换中途反向也不会穿过文字。
internal fun titleTravel(t: Float): Float = t * (0.6f + 0.4f * t)

// 封面先缩小让出标题的位置。缩放限制在布局范围内，纵向移动保留弹簧的回弹。
internal fun coverTransform(t: Float): Float {
    val remaining = 1f - t.coerceIn(0f, 1f)
    return 1f - remaining * remaining * remaining
}

// 封面中心和标题中心到顶栏的剩余距离。接近顶栏时共用相同的位移和速度。
internal fun coverCenterOffset(t: Float, initial: Float, travel: Float): Float {
    val u = t.coerceIn(0f, 1f)
    val blend = u * u * u * u * u
    return (1f - titleTravel(t)) * (initial + (travel - initial) * blend)
}

/** 封面和标题始终各一份。所有端点按同一块可用区域计算，动画期间只改变图层。 */
@Composable
internal fun PlayerStage(
    vm: MusicViewModel,
    song: Song,
    collapse: State<Float>,
    lyrics: Boolean,
    queue: Boolean,
    isVisible: Boolean,
    preview: State<Long?>,
    onToggle: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val placeholder = rememberCoverPlaceholderPainter()
    val cover = rememberPlayerCover((vm.pendingQueueSong ?: song).pic, placeholder)
    val density = LocalDensity.current
    val status = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val titleHeight = maxOf(52.dp, with(density) { 48.sp.toDp() })
    BoxWithConstraints(
        modifier.clickable(
            enabled = !queue,
            interactionSource = remember { MutableInteractionSource() },
            indication = null,
            onClick = onToggle
        )
    ) {
        val bottom = maxHeight - titleHeight - 12.dp
        val top = minOf(bottom, status + 4.dp).coerceAtLeast(0.dp)
        val travel = (bottom - top).coerceAtLeast(0.dp)
        val gap = minOf(38.dp, travel * 0.12f)
        val side = minOf(maxWidth * 0.97f, bottom - gap - 12.dp).coerceAtLeast(1.dp)
        val small = minOf(40.dp, side)
        val coverLeft = (maxWidth - side) / 2f
        val coverTop = bottom - gap - side
        val thumbCenter = top + titleHeight / 2f
        val centerDistance = coverTop + side / 2f - thumbCenter

        AnimatedVisibility(
            visible = queue,
            modifier = Modifier.fillMaxSize().padding(bottom = titleHeight + 30.dp),
            enter = fadeIn(tween(230)), exit = fadeOut(tween(160))
        ) { QueuePage(vm) }

        // 歌词先在最终尺寸上排好，给上移的标题让路，再从下方浮现。
        AnimatedVisibility(
            visible = lyrics,
            modifier = Modifier.fillMaxSize().padding(top = top + titleHeight, bottom = 4.dp)
                .drawWithContent {
                    val edge = travel.toPx() * (1f - titleTravel(collapse.value))
                    if (edge < size.height) clipRect(top = edge.coerceAtLeast(0f)) { this@drawWithContent.drawContent() }
                }
                .graphicsLayer {
                    val t = collapse.value
                    translationY = (1f - t) * 42.dp.toPx()
                    scaleX = 0.95f + 0.05f * t
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 0.3f)
                },
            enter = fadeIn(tween(245, delayMillis = 115)),
            exit = fadeOut(tween(145))
        ) {
            WithoutUiFontScale {
                key(song.source, song.id, song.cid) { MochiLyrics(vm, song, preview) }
            }
        }

        // 封面和投影在同一层淡出，避免内容消失后外层仍投下完整阴影。
        val coverAlpha = animateFloatAsState(
            if (queue) 0f else 1f, tween(if (queue) 150 else 210), label = "queueCover"
        )
        val coverVisible by remember(coverAlpha) { derivedStateOf { coverAlpha.value > 0f } }
        if (coverVisible) {
            Box(Modifier.size(side).graphicsLayer {
                alpha = coverAlpha.value
                val progress = collapse.value
                val t = coverTransform(progress)
                // 左上角作为封面的运动原点，缩小时同步减小阴影。
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = 1f + (small / side - 1f) * t
                scaleY = scaleX
                translationX = coverLeft.toPx() * (1f - t)
                val offset = coverCenterOffset(progress, centerDistance.toPx(), travel.toPx())
                translationY = thumbCenter.toPx() + offset - side.toPx() * scaleY / 2f
                shape = MochiRoundedRectangle((24f * (1f - t) + 8f * t).dp / scaleX)
                clip = true
                shadowElevation = 8.dp.toPx() * (1f - t) * coverAlpha.value
            }) {
                // 即使在淡出完成前就关闭队列，也不要沿用进队列前的过渡图层。
                key(queue) {
                    CrossfadeCover(cover, placeholder, modifier = Modifier.fillMaxSize())
                }
                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .graphicsLayer { alpha = (1f - 2f * collapse.value).coerceIn(0f, 1f) }) {
                    if (song.isPreview) PreviewBadge()
                    else if (song.isPartOfMultiPage && song.pageCount > 1) {
                        MultiPageTaijiBadge(pageIndex = song.pageIndex, pageCount = song.pageCount)
                    }
                }
            }
        }

        // 整排只移动一次。文字和图标的内部动效不会改变父布局的高度。
        Row(
            modifier = Modifier.fillMaxWidth().height(titleHeight)
                .graphicsLayer {
                    // 整排按浮点位置合成，慢速收尾时文字和图标共用亚像素位移。
                    compositingStrategy = CompositingStrategy.Offscreen
                    translationY = bottom.toPx() - travel.toPx() * titleTravel(collapse.value)
                },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                Modifier.weight(1f).graphicsLayer {
                    val t = coverTransform(collapse.value)
                    val inset = (small + 10.dp).toPx()
                    val compact = (1f - inset / size.width.coerceAtLeast(1f)).coerceIn(0.4f, 0.73f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    translationX = inset * t
                    scaleX = 1f - (1f - compact) * t
                    scaleY = scaleX
                }
            ) {
                // 只在标题超宽时滚动。切歌从头开始，切换封面、歌词或队列时保持进度。
                key(song.source, song.id.ifBlank { song.url }, song.cid, song.name) {
                    Text(
                        song.name,
                        modifier = Modifier.basicMarquee(
                            iterations = if (isVisible) Int.MAX_VALUE else 0,
                            initialDelayMillis = 1200,
                            repeatDelayMillis = 1200,
                            spacing = MarqueeSpacing(36.dp),
                            velocity = 32.dp
                        ),
                        color = colors.onSurface, fontSize = 22.sp, lineHeight = 27.sp,
                        fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false
                    )
                }
                Text(song.artist, color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                    fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            val favorite = vm.isCurrentSongFavorited.value
            val starScale by animateFloatAsState(
                if (favorite) 1f else 0.88f, MochiSprings.bouncy(370), label = "favorite"
            )
            val action = Modifier.size(44.dp).clip(MochiRoundedRectangle(22.dp)).drawBehind {
                drawCircle(colors.onSurface.copy(alpha = 0.1f * (1f - collapse.value.coerceIn(0f, 1f))))
            }
            Box(action.clickable { vm.toggleFavoriteCurrentSong() }, contentAlignment = Alignment.Center) {
                MochiIcon(
                    "star", contentDescription = if (favorite) "取消收藏" else "收藏",
                    tint = if (favorite) colors.primary else colors.onSurfaceVariant, size = 24.dp,
                    style = if (favorite) MochiIconStyle.Filled else MochiIconStyle.Outline,
                    modifier = Modifier.graphicsLayer {
                        scaleX = starScale
                        scaleY = starScale
                        alpha = if (vm.isFavoriteBusy.value) 0.45f else 1f
                    }
                )
            }
            Spacer(Modifier.width(10.dp))
            Box(action.clickable(onClick = onMore), contentAlignment = Alignment.Center) {
                MochiIcon("ellipsis-vertical", contentDescription = "更多", tint = colors.primary,
                    size = 24.dp, style = MochiIconStyle.Filled)
            }
        }
    }
}
