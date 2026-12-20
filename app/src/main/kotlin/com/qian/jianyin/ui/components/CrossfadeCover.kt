package com.qian.jianyin.ui.components

import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import androidx.compose.animation.core.Transition
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.updateTransition
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.BitmapPainter
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import kotlinx.coroutines.CancellationException

private const val CoverCrossfadeMs = 300

// 只按图片地址复用，不能把最近一次命中的其他歌曲封面作为占位。
private class CoverPainterCache {
    private val painters = object : LinkedHashMap<String, Painter>(8, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Painter>?): Boolean =
            size > 8
    }

    operator fun get(url: String): Painter? = painters[url]

    operator fun set(url: String, painter: Painter) {
        painters[url] = painter
    }
}

// 请求跟随播放器而非封面图层。队列打开期间也能解码，切换地址时立即隔离旧请求的状态。
@Composable
internal fun rememberPlayerCover(url: String, placeholder: Painter): Painter? {
    val context = LocalContext.current
    val imageLoader = context.imageLoader
    val cache = remember(imageLoader) { CoverPainterCache() }
    if (url.isBlank()) return placeholder
    var loaded by remember(url, cache) { mutableStateOf(cache[url]) }
    LaunchedEffect(url, cache) {
        if (loaded != null) return@LaunchedEffect
        val result = try {
            imageLoader.execute(ImageRequest.Builder(context).data(url).build())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            null
        }
        loaded = if (result is SuccessResult) {
            result.drawable.toCoverPainter().also { cache[url] = it }
        } else placeholder
    }
    return loaded
}

@Composable
internal fun CrossfadeCover(
    painter: Painter?,
    placeholder: Painter,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    // 仅在连续可见的封面页切歌时保留旧图，等新图解码后交叉淡入。
    var previous by remember { mutableStateOf<Painter?>(null) }
    if (painter != null) SideEffect { previous = painter }
    val transition = updateTransition(painter ?: previous ?: placeholder, label = "CoverCrossfade")
    CrossfadeContent(transition, contentScale, modifier.fillMaxSize())
}

@Composable
private fun CrossfadeContent(
    transition: Transition<Painter>,
    contentScale: ContentScale,
    modifier: Modifier = Modifier
) {
    val visible = remember(transition) { mutableStateListOf(transition.currentState) }
    if (transition.currentState == transition.targetState) {
        visible.removeAll { it != transition.targetState }
    }
    if (transition.targetState !in visible) {
        visible.add(transition.targetState)
    }

    val images = visible.map { shown ->
        key(shown) {
            shown to transition.animateFloat(
                transitionSpec = { tween(CoverCrossfadeMs) },
                label = "CoverImageAlpha"
            ) { if (it == shown) 1f else 0f }
        }
    }

    if (transition.currentState == transition.targetState && !transition.isRunning) {
        Image(
            painter = transition.targetState,
            contentDescription = null,
            contentScale = contentScale,
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier.graphicsLayer {
            compositingStrategy = CompositingStrategy.Offscreen
        }
    ) {
        images.forEach { (shown, alpha) ->
            key(shown) {
                Image(
                    painter = shown,
                    contentDescription = null,
                    contentScale = contentScale,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            this.alpha = alpha.value
                            blendMode = BlendMode.Plus
                        }
                )
            }
        }
    }
}

private fun Drawable.toCoverPainter(): Painter =
    BitmapPainter(((this as? BitmapDrawable)?.bitmap ?: toBitmap()).asImageBitmap())
