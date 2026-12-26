package com.qian.jianyin

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.persistentListOf
import ui.feice.mochi.basic.MochiDialog
import ui.feice.mochi.basic.MochiDialogAction
import ui.feice.mochi.basic.MochiDialogActionRole
import ui.feice.mochi.basic.MochiProgressBar

/**
 * 导入进度弹窗
 * 显示导入进度和状态，阻止用户进行其他操作
 */
@Composable
fun ImportProgressDialog(
    isVisible: Boolean,
    onDismissRequest: () -> Unit
) {
    if (!isVisible) return
    val state = ImportStateManager
    AppMochiTheme {
        MochiDialog(
            visible = true,
            onDismissRequest = onDismissRequest,
            dismissOnBack = false,
            title = when {
                state.errorMessage.isNotEmpty() -> "导入失败"
                state.isImporting -> "正在导入"
                else -> "导入完成"
            },
            message = state.errorMessage.ifEmpty {
                listOfNotNull(
                    if (state.totalSongs > 0) "${state.currentSongIndex + 1} / ${state.totalSongs}" else null,
                    state.currentSongName.takeIf { it.isNotBlank() }
                ).joinToString(" · ")
            },
            actions = persistentListOf(
                MochiDialogAction("关闭", MochiDialogActionRole.Primary, enabled = !state.isImporting)
            )
        ) {
            MochiProgressBar(
                progress = state.currentProgress,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
            )
        }
    }
}
