package com.qian.jianyin.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.qian.jianyin.MusicViewModel
import com.qian.jianyin.Song
import com.qian.jianyin.netease.NeteaseAlbumDetail
import com.qian.jianyin.netease.NeteaseAlbumSummary
import com.qian.jianyin.netease.NeteaseArtistDetail
import com.qian.jianyin.netease.NeteaseSongSearchResult
import com.qian.jianyin.netease.api.NeteaseApiService
import com.qian.jianyin.toSong

/**
 * 专辑 / 歌手页的目标
 * 独立页面由 Activity 根层承载，避免和播放器覆盖层互相嵌套
 */
sealed class CollectionTarget {
    data class Album(val id: String) : CollectionTarget()
    data class Artist(val id: String) : CollectionTarget()
}

/**
 * 专辑 / 歌手详情页
 * 排版参照 Cirro 的 CollectionScreen / ArtistScreen：整幅封面头部 + 底部渐变 + 居中标题 + 动作行 + 曲目
 * @param target 目标对象
 * @param vm 音乐视图模型
 * @param onBack 返回回调
 */
@Composable
fun CollectionDetailPage(
    target: CollectionTarget,
    vm: MusicViewModel,
    onBack: () -> Unit,
    onOpenAlbum: (String) -> Unit = {}
) {
    var album by remember(target) { mutableStateOf<NeteaseAlbumDetail?>(null) }
    var artist by remember(target) { mutableStateOf<NeteaseArtistDetail?>(null) }
    var loading by remember(target) { mutableStateOf(true) }
    var failed by remember(target) { mutableStateOf(false) }
    var reloadToken by remember(target) { mutableStateOf(0) }

    LaunchedEffect(target, reloadToken) {
        loading = true
        failed = false
        when (target) {
            is CollectionTarget.Album -> {
                album = runCatching { NeteaseApiService.getAlbumDetail(target.id) }.getOrNull()
                failed = album == null
            }
            is CollectionTarget.Artist -> {
                artist = runCatching { NeteaseApiService.getArtistDetail(target.id) }.getOrNull()
                failed = artist == null
            }
        }
        loading = false
    }

    val isArtist = target is CollectionTarget.Artist
    val coverUrl = (if (isArtist) artist?.picUrl else album?.picUrl).orEmpty().noNullText()
    val title = (if (isArtist) artist?.name else album?.name).orEmpty().noNullText()
    val songs: List<Song> = remember(album, artist, isArtist) {
        val raw: List<NeteaseSongSearchResult> =
            if (isArtist) artist?.hotSongs.orEmpty() else album?.songs.orEmpty()
        raw.map { it.toSong() }
    }
    val playingId = vm.currentSong.value?.id
    // 歌手页的排行默认折叠，展开后显示全部
    var songsExpanded by remember(target) { mutableStateOf(false) }
    val collapsedCount = if (isArtist) 5 else 10
    val canCollapse = songs.size > collapsedCount
    val displaySongs = if (canCollapse && !songsExpanded) songs.take(collapsedCount) else songs

    val screenWidth = LocalConfiguration.current.screenWidthDp.dp
    val headerHeight = (screenWidth * 0.94f).coerceAtMost(430.dp)
    val listState = rememberLazyListState()
    // 头部滚出后顶部加一层压暗条，保证返回键和状态栏可读
    val showTopScrim by remember {
        derivedStateOf { listState.firstVisibleItemScrollOffset > 260 || listState.firstVisibleItemIndex > 0 }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.surface)
            // 吃掉整页的点击，避免穿透到下层的播放器控件
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { }
    ) {
        when {
            loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
            }
            failed -> FailureBlock(isArtist = isArtist, onRetry = { reloadToken++ }, onBack = onBack)
            else -> LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 28.dp
                )
            ) {
                item(key = "header") {
                    CollectorHeader(
                        coverUrl = coverUrl,
                        title = title,
                        subtitle = if (isArtist) {
                            listOfNotNull(
                                artist?.alias?.takeIf { it.isNotBlank() },
                                artist?.musicSize?.takeIf { it > 0 }?.let { "${it} 首单曲" },
                                artist?.albumSize?.takeIf { it > 0 }?.let { "${it} 张专辑" }
                            ).joinToString(" · ").ifBlank { "网易云音乐艺人" }
                        } else {
                            listOfNotNull(
                                album?.artist?.takeIf { it.isNotBlank() },
                                album?.publishTime?.takeIf { it > 0 }?.let { formatPublishYear(it) },
                                songs.size.takeIf { it > 0 }?.let { "${it} 首" }
                            ).joinToString(" · ")
                        },
                        height = headerHeight,
                        isArtist = isArtist,
                        onBack = onBack,
                        onPlayAll = { songs.firstOrNull()?.let { vm.playNeteaseSong(it, songs) } },
                        onShuffle = {
                            val shuffled = songs.shuffled()
                            shuffled.firstOrNull()?.let { vm.playNeteaseSong(it, shuffled) }
                        }
                    )
                }
                val albumMeta = album
                if (!isArtist && albumMeta != null) {
                    val metaLine = listOfNotNull(
                        albumMeta.publishTime.takeIf { it > 0 }?.let { "发行 ${formatPublishDate(it)}" },
                        albumMeta.company.takeIf { it.isNotBlank() },
                        albumMeta.type.takeIf { it.isNotBlank() }
                    ).joinToString(" · ")
                    if (metaLine.isNotBlank()) {
                        item(key = "album_meta") {
                            Text(
                                text = metaLine,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                                modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 14.dp)
                            )
                        }
                    }
                }
                val description = (if (isArtist) artist?.description else album?.description)
                    ?.noNullText()?.takeIf { it.isNotBlank() }
                if (description != null) {
                    item(key = "description") {
                        var expanded by remember { mutableStateOf(false) }
                        Text(
                            text = description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = if (expanded) Int.MAX_VALUE else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .animateContentSize()
                                .fillMaxWidth()
                                .padding(start = 24.dp, end = 24.dp, top = 20.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = null
                                ) { expanded = !expanded }
                        )
                    }
                }
                if (isArtist) {
                    val albums = artist?.albums.orEmpty()
                    val fullAlbums = albums.filterNot { it.isSingleOrEp() }
                    val singles = albums.filter { it.isSingleOrEp() }
                    if (fullAlbums.isNotEmpty()) {
                        item(key = "albums_section") {
                            AlbumShelf(
                                title = "专辑",
                                albums = fullAlbums,
                                onOpenAlbum = onOpenAlbum
                            )
                        }
                    }
                    if (singles.isNotEmpty()) {
                        item(key = "singles_section") {
                            AlbumShelf(
                                title = "单曲与 EP",
                                albums = singles,
                                onOpenAlbum = onOpenAlbum
                            )
                        }
                    }
                }
                item(key = "songs_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 24.dp, end = 24.dp, top = 24.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isArtist) "歌曲排行" else "曲目",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.weight(1f))
                        Text(
                            text = "${songs.size} 首",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                itemsIndexed(displaySongs, key = { index, song -> "song_${index}_${song.id}" }) { index, song ->
                    CollectionTrackRow(
                        position = if (isArtist) null else index + 1,
                        song = song,
                        isPlaying = playingId != null && playingId == song.id && song.id.isNotBlank(),
                        subtitle = if (isArtist) {
                            listOfNotNull(
                                song.album.takeIf { it.isNotBlank() },
                                formatSongArtist(song.artist)
                            ).joinToString(" · ")
                        } else {
                            formatSongArtist(song.artist)
                        },
                        onClick = { vm.playNeteaseSong(song, songs) }
                    )
                }
                if (canCollapse) {
                    item(key = "songs_expand") {
                        TextButton(
                            onClick = { songsExpanded = !songsExpanded },
                            modifier = Modifier.padding(start = 12.dp, top = 4.dp)
                        ) {
                            Text(
                                text = if (songsExpanded) "收起" else "展开全部 ${songs.size} 首",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                    }
                }
            }
        }

        // 顶部返回与压暗条
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            MaterialTheme.colorScheme.surface.copy(alpha = if (showTopScrim) 0.92f else 0f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                onClick = onBack,
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.ArrowBack,
                        contentDescription = "返回",
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Text(
                text = if (showTopScrim) title else "",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.weight(1f))
            Spacer(Modifier.size(40.dp))
        }
    }
}

@Composable
private fun CollectorHeader(
    coverUrl: String,
    title: String,
    subtitle: String,
    height: androidx.compose.ui.unit.Dp,
    isArtist: Boolean,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(height)
    ) {
        AsyncImage(
            model = coverUrl,
            contentDescription = null,
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop
        )
        // 底部过渡到页面底色
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to MaterialTheme.colorScheme.surface.copy(alpha = 0.35f),
                        0.8f to MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        1f to MaterialTheme.colorScheme.surface
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = title.noNullText(),
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 30.sp),
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(18.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HeaderActionButton(
                    text = "播放",
                    icon = Icons.Default.PlayArrow,
                    container = MaterialTheme.colorScheme.primary,
                    content = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f),
                    onClick = onPlayAll
                )
                HeaderActionButton(
                    text = "随机",
                    icon = Icons.Default.Shuffle,
                    container = MaterialTheme.colorScheme.secondaryContainer,
                    content = MaterialTheme.colorScheme.onSecondaryContainer,
                    modifier = Modifier.weight(0.7f),
                    onClick = onShuffle
                )
            }
            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
private fun HeaderActionButton(
    text: String,
    icon: ImageVector,
    container: Color,
    content: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = container,
        modifier = modifier.height(52.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxSize(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = null, tint = content, modifier = Modifier.size(20.dp))
            Spacer(Modifier.width(6.dp))
            Text(
                text = text,
                color = content,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

/** 专辑 / 单曲与 EP 的横向作品架 */
@Composable
private fun AlbumShelf(
    title: String,
    albums: List<NeteaseAlbumSummary>,
    onOpenAlbum: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 24.dp)) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 24.dp, end = 24.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(Modifier.weight(1f))
            Text(
                text = "${albums.size} 张",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LazyRow(
            contentPadding = PaddingValues(horizontal = 24.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(albums, key = { it.id }) { album ->
                Column(
                    modifier = Modifier
                        .width(128.dp)
                        .clickable { onOpenAlbum(album.id) }
                ) {
                    Box(
                        modifier = Modifier
                            .size(128.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    ) {
                        AsyncImage(
                            model = album.picUrl,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = album.name,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            album.type.takeIf { it.isNotBlank() },
                            album.publishTime.takeIf { it > 0 }?.let { formatPublishYear(it) }
                        ).joinToString(" · ").ifBlank { album.artist },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

/** 是否单曲 / EP 类作品 */
private fun NeteaseAlbumSummary.isSingleOrEp(): Boolean {
    val t = type.lowercase()
    return t.contains("single") || t.contains("ep")
}

@Composable
private fun CollectionTrackRow(
    position: Int?,
    song: Song,
    isPlaying: Boolean,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 2.dp)
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isPlaying) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                else Color.Transparent
            )
            .clickable(onClick = onClick)
            .heightIn(min = 62.dp)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (position != null) {
            Text(
                text = position.toString(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                textAlign = TextAlign.Center,
                modifier = Modifier.width(28.dp)
            )
        } else {
            Spacer(Modifier.width(4.dp))
        }
        AsyncImage(
            model = song.pic,
            contentDescription = null,
            modifier = Modifier
                .size(46.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant),
            contentScale = ContentScale.Crop
        )
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                text = song.name,
                style = MaterialTheme.typography.bodyLarge,
                color = if (isPlaying) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                fontWeight = if (isPlaying) FontWeight.Bold else FontWeight.Normal,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun FailureBlock(isArtist: Boolean, onRetry: () -> Unit, onBack: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = if (isArtist) "歌手信息加载失败" else "专辑信息加载失败",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "检查网络与网易云登录状态后重试",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TextButton(onClick = onBack) { Text("返回") }
            TextButton(onClick = onRetry) {
                Icon(Icons.Default.Refresh, null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("重试")
            }
        }
    }
}

/** 过滤字面量 null */
private fun String.noNullText(): String = if (equals("null", ignoreCase = true)) "" else this

/** 发布时间转日期 */
private fun formatPublishDate(timeMs: Long): String {
    val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timeMs }
    return java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault()).format(calendar.time)
}

/** 发布时间转年份 */
private fun formatPublishYear(timeMs: Long): String {
    val calendar = java.util.Calendar.getInstance().apply { timeInMillis = timeMs }
    return "${calendar.get(java.util.Calendar.YEAR)} 年"
}

/** 歌手字段去掉分隔符两侧空白 */
private fun formatSongArtist(artist: String): String = artist.trim()
