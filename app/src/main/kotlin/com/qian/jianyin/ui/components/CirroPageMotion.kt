package com.qian.jianyin.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.SpringSpec
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.PI

/**
 * Cirro 的弹簧 token（移植自 com.nevoit.material.theme.tokens.Springs）。
 * 传入的是"感知时长"：弹簧刚度由 (2π / 时长)² 反推，bounce 换算成阻尼比，
 * 所以 375ms 的手感更接近曲线而不是真的线性跑满 375ms。
 */
object CirroSprings {

    /** 无回弹的长弧线，页面进出、缩放都用它。 */
    fun <T> smooth(
        durationMillis: Int = 500,
        extraBounce: Double = 0.0,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = cirroSpring(durationMillis, 0.0 + extraBounce, visibilityThreshold)

    /** 轻微回弹，列表重排、按压这类短反馈。 */
    fun <T> crisp(
        durationMillis: Int = 300,
        extraBounce: Double = 0.0,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = cirroSpring(durationMillis, 0.1 + extraBounce, visibilityThreshold)

    /** 明显一点的快回弹。 */
    fun <T> snappy(
        durationMillis: Int = 500,
        extraBounce: Double = 0.0,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = cirroSpring(durationMillis, 0.15 + extraBounce, visibilityThreshold)

    /** 大回弹，只给"弹出来"这种动作。 */
    fun <T> bouncy(
        durationMillis: Int = 500,
        extraBounce: Double = 0.0,
        visibilityThreshold: T? = null
    ): SpringSpec<T> = cirroSpring(durationMillis, 0.3 + extraBounce, visibilityThreshold)
}

/**
 * 由时长与回弹量换算出 Compose 的 SpringSpec。
 * @param durationMillis 期望的稳定时长（ms）
 * @param bounce 0 为临界阻尼，越大回弹越明显，负值表示过阻尼
 * @param visibilityThreshold 收敛阈值，进度类动画要传 1f/像素宽度 才能走完最后一点位移
 */
fun <T> cirroSpring(
    durationMillis: Int = 500,
    bounce: Double = 0.0,
    visibilityThreshold: T? = null
): SpringSpec<T> {
    require(durationMillis > 0) { "durationMillis must be positive" }

    val safeBounce = bounce.coerceIn(-0.99999, 1.0)
    val duration = durationMillis / 1000.0
    val omega = 2.0 * PI / duration
    val stiffness = (omega * omega).toFloat()
    val dampingRatio = if (safeBounce >= 0) {
        (1.0 - safeBounce).toFloat()
    } else {
        (1.0 / (1.0 + safeBounce)).toFloat()
    }

    return spring(
        dampingRatio = dampingRatio,
        stiffness = stiffness,
        visibilityThreshold = visibilityThreshold
    )
}

/**
 * 页面栈里的一层。visible=false 之后内容仍然保留到退场动画结束，
 * 所以退场过程中页面不会先变成空白再滑走。
 */
@Stable
class CirroPage internal constructor(
    internal val visible: Boolean,
    internal val render: @Composable () -> Unit
)

/**
 * 声明一层页面：target 非空即在场，变回 null 时播放退场并保留最后一份内容。
 * @param target 页面的进入条件，通常就是 activePlaylist / showSettingsDialog 这类状态
 * @param content 页面内容，参数是退出期间被保留的最后一次非空数据
 */
@Composable
fun <T : Any> cirroPage(
    target: T?,
    content: @Composable (T) -> Unit
): CirroPage {
    // 退场时 target 已经变回 null，但页面还要画完这一段，所以记住上一次的非空内容
    val retained = remember { CirroRetained<T>() }
    if (target != null) retained.value = target
    val shown = retained.value
    return CirroPage(
        visible = target != null,
        render = { if (shown != null) content(shown) }
    )
}

private class CirroRetained<T : Any> {
    var value: T? = null
}

/**
 * Cirro 式页面过渡（移植自 com.nevoit.material.navigation.NavigationHost）：
 * 新页从右侧整幅推入；底下那页同时左移 1/3 屏宽、缩到 [underlayScale]、压一层黑色 scrim；
 * 返回时两段同步回弹，带一点过冲。
 *
 * 页面栈由调用方声明，顺序即层级：列表越靠后越在上面。
 *
 * @param underlayScale 被压住的页最多缩到多少（Cirro 主界面用 0.92）
 * @param scrimAlpha 压暗强度，对应 Cirro 的 scrimAlpha
 * @param cornerRadius 过渡期间页面的圆角，静止后恢复直角
 * @param base 最底层页面，永远在场
 * @param pages 栈内页面声明，由 [cirroPage] 生成
 */
@Composable
fun CirroPageStack(
    modifier: Modifier = Modifier,
    underlayScale: Float = 0.92f,
    scrimAlpha: Float = 0.6f,
    scrimColor: Color = Color.Black,
    cornerRadius: Dp = 26.dp,
    base: @Composable () -> Unit,
    pages: @Composable () -> List<CirroPage>
) {
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val hostWidthPx = constraints.maxWidth.takeIf { it in 1 until Int.MAX_VALUE }?.toFloat() ?: 1f
        val hostHeightPx = constraints.maxHeight.takeIf { it in 1 until Int.MAX_VALUE }?.toFloat() ?: 1f
        val pageList = pages()

        val slideAnim = remember { mutableMapOf<Int, Animatable<Float, AnimationVector1D>>() }
        val underlayAnim = remember { mutableMapOf<Int, Animatable<Float, AnimationVector1D>>() }
        val slides = pageList.indices.map { index ->
            slideAnim.getOrPut(index) { Animatable(0f) }
        }
        val underlays = pageList.indices.map { index ->
            underlayAnim.getOrPut(index) { Animatable(0f) }
        }

        // 进：平移 375ms、被压页 350ms 无回弹；出：350ms、bounce 0.1 收尾带一点过冲
        val enterSlideSpec = remember(hostWidthPx) {
            CirroSprings.smooth<Float>(375, 0.0, 1f / hostWidthPx)
        }
        val enterUnderlaySpec = remember(hostWidthPx) {
            CirroSprings.smooth<Float>(350, 0.0, 1f / hostWidthPx)
        }
        val returnSpec = remember(hostWidthPx, hostHeightPx) {
            CirroSprings.smooth<Float>(350, 0.1, 0.05f / maxOf(hostWidthPx, hostHeightPx))
        }

        // 每一层被"比自己更深的所有页面"压住：栈是线性的，但设置与「关于 / 音质」
        // 这类同级页面都直接挂在同一层上，所以要取更深处进度的最大值
        fun underlayAbove(from: Int): Float {
            var result = 0f
            for (index in from until underlays.size) {
                val value = underlays[index].value
                if (value > result) result = value
            }
            return result
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val progress = underlayAbove(0)
                    translationX = -(hostWidthPx / 3f) * progress
                    val scale = 1f - (1f - underlayScale) * progress
                    scaleX = scale
                    scaleY = scale
                    shape = RoundedCornerShape(cornerRadius)
                    clip = progress > 0.001f
                    compositingStrategy = if (progress > 0.001f) {
                        CompositingStrategy.Offscreen
                    } else {
                        CompositingStrategy.Auto
                    }
                }
                .drawWithContent {
                    drawContent()
                    val progress = underlayAbove(0).coerceIn(0f, 1f)
                    if (progress > 0f && scrimAlpha > 0f) {
                        drawRect(scrimColor.copy(alpha = scrimAlpha * progress))
                    }
                }
        ) {
            base()
        }

        pageList.forEachIndexed { index, page ->
            key(index) {
                val slide = slides[index]
                val underlay = underlays[index]
                var mounted by remember { mutableStateOf(page.visible) }

                LaunchedEffect(index, page.visible) {
                    if (page.visible) {
                        mounted = true
                        coroutineScope {
                            launch { slide.animateTo(1f, enterSlideSpec) }
                            launch { underlay.animateTo(1f, enterUnderlaySpec) }
                        }
                    } else {
                        coroutineScope {
                            launch { slide.animateTo(0f, returnSpec) }
                            launch { underlay.animateTo(0f, returnSpec) }
                        }
                        mounted = false
                    }
                }

                if (mounted) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .zIndex(1f + index)
                            .graphicsLayer {
                                val own = slide.value
                                val child = underlayAbove(index + 1)
                                // 自己的推入位移 + 被上层页面压出的左移
                                translationX =
                                    (1f - own) * hostWidthPx - (hostWidthPx / 3f) * child
                                val scale = 1f - (1f - underlayScale) * child
                                scaleX = scale
                                scaleY = scale
                                val transforming = own < 0.999f || child > 0.001f
                                shape = RoundedCornerShape(cornerRadius)
                                clip = transforming
                                compositingStrategy = if (transforming) {
                                    CompositingStrategy.Offscreen
                                } else {
                                    CompositingStrategy.Auto
                                }
                            }
                            .drawWithContent {
                                drawContent()
                                val child = underlayAbove(index + 1).coerceIn(0f, 1f)
                                if (child > 0f && scrimAlpha > 0f) {
                                    drawRect(scrimColor.copy(alpha = scrimAlpha * child))
                                }
                            }
                    ) {
                        page.render()
                    }
                }
            }
        }
    }
}
