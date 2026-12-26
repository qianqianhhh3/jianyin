package com.qian.jianyin

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.PlatformTextStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.LineHeightStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import ui.feice.mochi.basic.MochiCheckbox
import ui.feice.mochi.basic.MochiCheckboxDefaults
import ui.feice.mochi.basic.Text
import ui.feice.mochi.list.LocalMochiListSupportingTextGap
import ui.feice.mochi.list.MochiListColors
import ui.feice.mochi.list.MochiListDefaults
import ui.feice.mochi.list.MochiListEditState
import ui.feice.mochi.list.mochiListDivider
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.utils.rememberMochiHaptics

/** 列表行的标题与副标题：去掉行高上下留白，跟 MochiListRow 的紧凑样式一致。 */
private fun TextStyle.listSupportingStyle(): TextStyle = copy(
    platformStyle = PlatformTextStyle(includeFontPadding = false),
    lineHeightStyle = LineHeightStyle(
        LineHeightStyle.Alignment.Center,
        LineHeightStyle.Trim.Both
    )
)

/**
 * 歌单、搜索结果的歌曲行。和 MochiListRow 同一套尺寸和配色，标题超宽时持续
 * 向前滚动；多选态的点按交给行首勾选圈。
 */
@Composable
internal fun MarqueeSongRow(
    title: String,
    subtitle: String?,
    leading: @Composable () -> Unit,
    leadingSize: Dp,
    colors: MochiListColors,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    value: String? = null,
    trailing: (@Composable () -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    selection: MochiListEditState? = null,
    selectionKey: Any? = null,
) {
    val editing = selection?.editing == true
    val checked = selection != null && selectionKey != null && selection.isSelected(selectionKey)
    val titleStyle = MochiTheme.textStyles.body.listSupportingStyle()
    val supportingStyle = MochiTheme.textStyles.subhead.listSupportingStyle()
    val checkSlot by animateDpAsState(if (editing) 40.dp else 0.dp, label = "songCheckSlot")
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val pressAlpha by animateFloatAsState(if (pressed) 1f else 0f, label = "songRowHighlight")
    val haptics = rememberMochiHaptics()
    val checkColors = MochiCheckboxDefaults.colors(
        checked = colors.accent,
        checkmark = Color.White,
        ring = colors.secondary.copy(alpha = 0.45f)
    )

    Box(
        modifier = modifier
            .mochiListDivider(
                MochiListDefaults.RowPadding + checkSlot + leadingSize + MochiListDefaults.LeadingGap
            )
            .fillMaxWidth()
            .drawBehind {
                val alpha = colors.highlight.alpha * pressAlpha
                if (alpha > 0f) drawRect(colors.highlight.copy(alpha = alpha))
            }
            .combinedClickable(
                interactionSource = interaction,
                indication = null,
                onClick = {
                    if (editing) {
                        haptics.confirm()
                        selection?.toggle(selectionKey!!)
                    } else {
                        onClick()
                    }
                },
                onLongClick = if (editing) null else onLongClick
            )
            .padding(
                horizontal = MochiListDefaults.RowPadding,
                vertical = MochiListDefaults.RowVerticalPadding
            ),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (checkSlot > 0.dp) {
                Box(
                    Modifier.width(checkSlot).clipToBounds(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    MochiCheckbox(
                        checked = checked,
                        onCheckedChange = null,
                        colors = checkColors
                    )
                }
            }
            Box(Modifier.size(leadingSize), contentAlignment = Alignment.Center) { leading() }
            Spacer(Modifier.width(MochiListDefaults.LeadingGap))
            Column(
                Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(LocalMochiListSupportingTextGap.current)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = title,
                        modifier = Modifier.weight(1f).continuousMarquee(),
                        color = colors.content,
                        style = titleStyle,
                        maxLines = 1,
                        softWrap = false
                    )
                    if (value != null) {
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = value,
                            style = supportingStyle,
                            color = colors.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 168.dp)
                        )
                    }
                }
                if (!subtitle.isNullOrBlank()) {
                    Text(
                        text = subtitle,
                        modifier = Modifier.fillMaxWidth().continuousMarquee(),
                        style = supportingStyle,
                        color = colors.secondary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
            if (trailing != null) {
                Spacer(Modifier.width(8.dp))
                trailing()
            }
        }
    }
}
