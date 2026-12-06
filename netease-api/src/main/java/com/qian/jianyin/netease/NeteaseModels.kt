package com.qian.jianyin.netease

data class NeteaseSongSearchResult(
    val id: String,
    val name: String,
    val artist: String,
    val artistId: String,
    val album: String,
    val albumId: String,
    val duration: Long,
    val picUrl: String
)

data class NeteasePlaylistResult(
    val id: String,
    val name: String,
    val picUrl: String,
    val trackCount: Int,
    val creatorNickname: String?,
    val specialType: Int = 0,  // 5 = 当前账号的「我喜欢的音乐」
    val creatorId: Long = -1L  // 歌单创建者 uid，用于确认是不是账号自己的收藏歌单
)
/**
 * 专辑详情
 * 与 MeloX 的 albumDetail 对应：/eapi/v1/album/{id}
 */
data class NeteaseAlbumDetail(
    val id: String,
    val name: String,
    val picUrl: String,
    val artist: String,
    val artistId: String,
    val description: String?,
    val publishTime: Long,
    val songs: List<NeteaseSongSearchResult>,
    val company: String = "",
    val type: String = ""
)

/**
 * 歌手详情
 * 与 MeloX 的 artistDetail 对应：/eapi/v1/artist/{id}
 */
data class NeteaseArtistDetail(
    val id: String,
    val name: String,
    val picUrl: String,
    val alias: String?,
    val description: String?,
    val musicSize: Int,
    val albumSize: Int,
    val hotSongs: List<NeteaseSongSearchResult>,
    val albums: List<NeteaseAlbumSummary> = emptyList()
)

/**
 * 歌手作品里的专辑摘要
 * @property type 网易云返回的类型标记（专辑 / Single / EP 等）
 */
data class NeteaseAlbumSummary(
    val id: String,
    val name: String,
    val picUrl: String,
    val artist: String,
    val type: String,
    val publishTime: Long
)
