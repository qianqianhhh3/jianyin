package com.qian.jianyin

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import com.qian.jianyin.ui.components.CirroSprings
import com.qian.jianyin.ui.components.CrossfadeCover
import com.qian.jianyin.ui.components.rememberCoverPlaceholderPainter
import com.qian.jianyin.ui.components.rememberCoverPainterCache
import ui.feice.mochi.icons.MochiIconStyle
import ui.feice.mochi.shape.MochiRoundedRectangle

// 两端速度均为零，落定时加速度也为零。大幅位移走完固定时长，避免按进度阈值截断尾帧。
internal val PlayerMotionEasing = Easing { t ->
    val remaining = 1f - t
    1f - remaining * remaining * remaining * (1f + 3f * t)
}

// 标题略晚于封面起步。用同一条轨迹限定歌词可见区域，切换中途反向也不会穿过文字。
internal fun titleTravel(t: Float): Float = t * (0.6f + 0.4f * t)

/** 封面和标题始终各一份。所有端点按同一块可用区域计算，动画期间只改变图层。 */
@Composable
internal fun PlayerStage(
    vm: MusicViewModel,
    song: Song,
    collapse: State<Float>,
    lyrics: Boolean,
    queue: Boolean,
    preview: State<Long?>,
    onToggle: () -> Unit,
    onMore: () -> Unit,
    modifier: Modifier
) {
    val colors = MaterialTheme.colorScheme
    val placeholder = rememberCoverPlaceholderPainter()
    val cache = rememberCoverPainterCache()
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
        val thumbTop = top + (titleHeight - small) / 2f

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
                    if (edge < size.height) clipRect(top = edge) { this@drawWithContent.drawContent() }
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
            key(song.source, song.id, song.cid) { MochiLyrics(vm, song, preview) }
        }

        AnimatedVisibility(
            visible = !queue,
            enter = fadeIn(tween(210)), exit = fadeOut(tween(150)),
            modifier = Modifier.size(side).graphicsLayer {
                // 封面先让出标题的轨迹，回程时标题先下移，避免两者交叠。
                val remaining = 1f - collapse.value
                val t = 1f - remaining * remaining
                // 左上角作为封面的运动原点，缩小时同步减小阴影。
                transformOrigin = TransformOrigin(0f, 0f)
                scaleX = 1f + (small / side - 1f) * t
                scaleY = scaleX
                translationX = coverLeft.toPx() * (1f - t)
                translationY = coverTop.toPx() + (thumbTop - coverTop).toPx() * t
                shape = MochiRoundedRectangle((24f * (1f - t) + 8f * t).dp / scaleX)
                clip = true
                shadowElevation = 8.dp.toPx() * (1f - t)
            }
        ) {
            Box(Modifier.fillMaxSize()) {
                CrossfadeCover(song.pic, placeholder, cache, modifier = Modifier.fillMaxSize())
                Box(Modifier.align(Alignment.BottomEnd).padding(8.dp)
                    .graphicsLayer { alpha = (1f - 2f * collapse.value).coerceAtLeast(0f) }) {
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
                    val t = collapse.value
                    val inset = (small + 10.dp).toPx()
                    val compact = (1f - inset / size.width.coerceAtLeast(1f)).coerceIn(0.4f, 0.73f)
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    translationX = inset * (t * (2f - t))
                    scaleX = 1f - (1f - compact) * (t * (2f - t))
                    scaleY = scaleX
                }
            ) {
                Text(song.name, color = colors.onSurface, fontSize = 22.sp, lineHeight = 27.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(song.artist, color = colors.onSurfaceVariant.copy(alpha = 0.8f),
                    fontSize = 15.sp, lineHeight = 20.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Spacer(Modifier.width(12.dp))
            val favorite = vm.isCurrentSongFavorited.value
            val starScale by animateFloatAsState(
                if (favorite) 1f else 0.88f, CirroSprings.bouncy(370), label = "favorite"
            )
            val action = Modifier.size(44.dp).clip(MochiRoundedRectangle(22.dp)).drawBehind {
                drawCircle(colors.onSurface.copy(alpha = 0.1f * (1f - collapse.value)))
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
