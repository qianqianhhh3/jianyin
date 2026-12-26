package com.qian.jianyin

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import nl.dionsegijn.konfetti.compose.KonfettiView
import nl.dionsegijn.konfetti.core.Angle
import nl.dionsegijn.konfetti.core.Party
import nl.dionsegijn.konfetti.core.Position
import nl.dionsegijn.konfetti.core.Spread
import nl.dionsegijn.konfetti.core.emitter.Emitter
import nl.dionsegijn.konfetti.core.models.Shape
import java.util.concurrent.TimeUnit

/**
 * 里程碑弹窗组件
 * 弹窗样式与版本更新弹窗相同，并展示彩纸特效
 * @param title 弹窗标题
 * @param content 弹窗内容
 */
@Composable
fun FirstDayDialog(
    isVisible: Boolean,
    title: String = "第一天！",
    content: String = "这是你使用的第一天，继续努力",
    onDismissRequest: () -> Unit
) {
    if (!isVisible) return
    val confettiColors = remember {
        listOf(
            Color(0xfffce18a),
            Color(0xFF009688),
            Color(0xfff4306d),
            Color(0xffb48def),
            Color(0xFF95FF82),
            Color(0xFF82ECFF),
            Color(0xFFFF9800),
            Color(0xFF0E008A)
        ).map { it.toArgb() }
    }

    val parties = remember(confettiColors) {
        listOf(
            Party(
                speed = 0f,
                maxSpeed = 15f,
                damping = 0.9f,
                angle = Angle.BOTTOM,
                spread = Spread.ROUND,
                colors = confettiColors,
                shapes = listOf(Shape.Square, Shape.Circle, Shape.Rectangle(0.2f)),
                emitter = Emitter(duration = 2, TimeUnit.SECONDS).perSecond(100),
                position = Position.Relative(0.0, 0.0).between(Position.Relative(1.0, 0.0))
            ),
            Party(
                speed = 10f,
                maxSpeed = 30f,
                damping = 0.9f,
                angle = Angle.RIGHT - 45,
                spread = 60,
                colors = confettiColors,
                shapes = listOf(Shape.Square, Shape.Circle, Shape.Rectangle(0.2f)),
                emitter = Emitter(duration = 2, TimeUnit.SECONDS).perSecond(100),
                position = Position.Relative(0.0, 1.0)
            ),
            Party(
                speed = 10f,
                maxSpeed = 30f,
                damping = 0.9f,
                angle = Angle.RIGHT - 135,
                spread = 60,
                colors = confettiColors,
                shapes = listOf(Shape.Square, Shape.Circle, Shape.Rectangle(0.2f)),
                emitter = Emitter(duration = 2, TimeUnit.SECONDS).perSecond(100),
                position = Position.Relative(1.0, 1.0)
            )
        )
    }

    KonfettiView(modifier = Modifier.fillMaxSize(), parties = parties)
    AppMochiTheme {
        MochiDialog(
            visible = true,
            onDismissRequest = onDismissRequest,
            title = title,
            message = content,
            actions = persistentListOf(MochiDialogAction("好的", MochiDialogActionRole.Primary)),
            dismissOnOutsideTap = true
        )
    }
}
