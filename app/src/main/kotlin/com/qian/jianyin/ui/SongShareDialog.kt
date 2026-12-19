package com.qian.jianyin

import android.content.ClipData
import android.content.ClipboardManager
import android.graphics.Bitmap
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import kotlinx.coroutines.*
import ui.feice.mochi.basic.MochiBarIconButton
import ui.feice.mochi.basic.Text
import ui.feice.mochi.shape.MochiCapsule
import ui.feice.mochi.shape.MochiRoundedRectangle
import ui.feice.mochi.theme.MochiDefaults
import ui.feice.mochi.theme.MochiTheme
import ui.feice.mochi.theme.animateMochiColorScheme

@Composable
internal fun SongShareDialog(song: Song, lyrics: List<LyricEntry>, current: Int, singleLine: Boolean = false, dismiss: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val link = remember(song) { song.publicSongLink() }
    val choices = remember(lyrics) {
        lyrics.indices.filter { lyrics[it].text.isNotBlank() && lyrics[it].text.trim() != "暂无歌词" }
    }
    fun excerpt(indices: List<Int>) = indices.joinToString("\n") { lyrics[it].text.trim() }
    var selected by remember(lyrics) {
        val start = choices.indexOfFirst { it >= current }.takeIf { it >= 0 } ?: choices.lastIndex.coerceAtLeast(0)
        val pair = choices.drop(start).take(if (singleLine) 1 else 2)
        mutableStateOf(if (excerpt(pair).length <= 240) pair else pair.take(1).filter { lyrics[it].text.length <= 240 })
    }
    var editing by remember(lyrics) { mutableStateOf(false) }
    var theme by remember { mutableStateOf(cardThemes.first()) }
    var busy by remember { mutableStateOf(false) }
    val quote = excerpt(selected)
    val credit = "《${song.name}》 · ${song.artist}"
    val text = listOf(quote, credit).filter { it.isNotBlank() }.joinToString("\n\n")
    fun notifyUser(message: String) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
    fun export(bitmap: Bitmap, save: Boolean) {
        if (busy) return
        busy = true
        scope.launch {
            try {
                if (save) {
                    withContext(Dispatchers.IO) { context.saveCard(bitmap) }
                    notifyUser("已保存到相册 · 简音")
                } else {
                    val uri = withContext(Dispatchers.IO) { context.cacheCard(bitmap) }
                    context.sendSong(image = uri)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                notifyUser(if (save) "保存失败，请检查存储空间" else "无法分享卡片")
            } finally {
                busy = false
            }
        }
    }
    val cover by produceState<Bitmap?>(null, song.pic) {
        if (song.pic.isNotBlank()) {
            val request = ImageRequest.Builder(context).data(song.pic).size(360).allowHardware(false).build()
            value = context.imageLoader.execute(request).drawable?.toBitmap()
        }
    }
    Dialog(
        onDismissRequest = { if (editing) editing = false else dismiss() },
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        AppMochiTheme(colors = animateMochiColorScheme(rememberMochiScheme())) {
            val colors = MochiTheme.colorScheme
            val styles = MochiTheme.textStyles
            val screen = Modifier.fillMaxSize().background(MochiDefaults.groupedBackground()).safeDrawingPadding()
            val compact = androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp < 580
            val layout = if (compact && !editing) screen.verticalScroll(rememberScrollState()).height(580.dp) else screen
            Column(
                layout.padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(Modifier.fillMaxWidth().height(56.dp), verticalAlignment = Alignment.CenterVertically) {
                    MochiBarIconButton(onClick = { if (editing) editing = false else dismiss() }) {
                        MochiIcon("chevron-back", contentDescription = "返回", tint = colors.onSurface)
                    }
                    Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                        Text(if (editing) "选择歌词" else "分享歌曲", style = styles.titleLarge, color = colors.onSurface)
                    }
                    Spacer(Modifier.width(44.dp))
                }
                if (editing) {
                    BackHandler { editing = false }
                    var draft by remember { mutableStateOf(selected) }
                    val first = choices.indexOf(draft.firstOrNull() ?: -1)
                    Text("已选 ${draft.size} / 6 句 · 最多 240 字", style = styles.footnote, color = colors.onSurfaceVariant)
                    LazyColumn(
                        Modifier.weight(1f).padding(vertical = 12.dp),
                        state = rememberLazyListState((first - 2).coerceAtLeast(0))
                    ) {
                        items(choices) { index ->
                            val active = index in draft
                            Row(
                                Modifier.fillMaxWidth().clip(MochiRoundedRectangle(16.dp))
                                    .background(if (active) colors.primary.copy(alpha = 0.12f) else Color.Transparent)
                                    .clickable {
                                        val next = if (active) draft - index else (draft + index).sorted()
                                        if (next.size <= 6 && excerpt(next).length <= 240) draft = next
                                        else notifyUser("最多选择 6 句、240 字")
                                    }.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(lyrics[index].text, Modifier.weight(1f), style = styles.body,
                                    color = if (active) colors.primary else colors.onSurface)
                                if (active) MochiIcon("checkmark-circle", contentDescription = "已选")
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        SharePill("清空") { draft = emptyList() }
                        SharePill("完成") { selected = draft; editing = false }
                    }
                } else {
                    val bitmap = key(theme, quote, cover) {
                        produceState<Bitmap?>(null) {
                            value = withContext(Dispatchers.Default) { drawSongCard(song, cover, quote, theme, link) }
                        }.value
                    }
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        if (bitmap == null) CircularProgressIndicator(color = colors.primary)
                        else Image(bitmap.asImageBitmap(), text,
                            Modifier.widthIn(max = 420.dp).aspectRatio(bitmap.width.toFloat() / bitmap.height)
                                .clip(MochiRoundedRectangle(22.dp)))
                    }
                    Row(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            cardThemes.forEach { option ->
                                val active = theme == option
                                Box(Modifier.size(40.dp).clip(CircleShape)
                                    .selectable(active) { theme = option }
                                    .semantics { contentDescription = option.name }
                                    .border(2.dp, if (active) colors.primary else Color.Transparent, CircleShape)
                                    .padding(4.dp).background(Color(option.paper), CircleShape))
                            }
                        }
                        if (choices.isNotEmpty()) SharePill("更换歌词") { editing = true }
                    }
                    Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().padding(bottom = 10.dp)
                        .clip(MochiRoundedRectangle(26.dp)).background(colors.surface).padding(vertical = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            if (link != null) {
                                ShareAction("link", "复制链接") {
                                    context.getSystemService(ClipboardManager::class.java)
                                        .setPrimaryClip(ClipData.newPlainText(song.name, link))
                                    notifyUser("已复制歌曲链接")
                                }
                                ShareAction("share-social", "分享链接") { context.sendSong("$credit\n$link") }
                            }
                            ShareAction("document-text", "分享文本") { context.sendSong(text) }
                            ShareAction("arrow-down-circle", "保存图片", bitmap != null && !busy) {
                                bitmap?.let { export(it, true) }
                            }
                        }
                        Spacer(Modifier.height(12.dp))
                        SharePill(if (busy) "处理中…" else "分享卡片", Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                            enabled = bitmap != null && !busy) { bitmap?.let { export(it, false) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun SharePill(label: String, modifier: Modifier = Modifier, enabled: Boolean = true, click: () -> Unit) {
    val colors = MochiTheme.colorScheme
    Box(modifier.clip(MochiCapsule).background(colors.primary.copy(alpha = if (enabled) 1f else 0.4f))
        .clickable(enabled = enabled, onClick = click).padding(horizontal = 16.dp, vertical = 12.dp),
        contentAlignment = Alignment.Center) {
        Text(label, style = MochiTheme.textStyles.body, color = colors.onPrimary)
    }
}

@Composable
private fun ShareAction(icon: String, label: String, enabled: Boolean = true, click: () -> Unit) {
    val colors = MochiTheme.colorScheme
    Column(Modifier.clip(MochiRoundedRectangle(14.dp)).clickable(enabled = enabled, onClick = click).padding(4.dp),
        horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Box(Modifier.size(44.dp).background(colors.primary.copy(alpha = 0.1f), CircleShape),
            contentAlignment = Alignment.Center) {
            MochiIcon(icon, tint = if (enabled) colors.primary else colors.onSurfaceVariant)
        }
        Text(label, style = MochiTheme.textStyles.footnote, color = colors.onSurface)
    }
}
