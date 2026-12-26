package com.qian.jianyin

import androidx.compose.foundation.MarqueeSpacing
import androidx.compose.foundation.basicMarquee
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/**
 * 单行文字超宽时持续向前滚动：放得下就静止，不往回滚；每轮滚出后留一段空隙，
 * 从右侧接上下一轮。系统减弱动态效果时 Compose 会自行停掉动画。
 */
internal fun Modifier.continuousMarquee(enabled: Boolean = true): Modifier = basicMarquee(
    iterations = if (enabled) Int.MAX_VALUE else 0,
    initialDelayMillis = 1200,
    repeatDelayMillis = 1200,
    spacing = MarqueeSpacing(32.dp),
    velocity = 32.dp
)
