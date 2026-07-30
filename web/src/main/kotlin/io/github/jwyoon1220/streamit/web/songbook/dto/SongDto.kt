package io.github.jwyoon1220.streamit.web.songbook.dto

data class SongDto(
    val id: String,
    val allowedSongId: String?,
    val title: String,
    val artist: String?,
    val album: String?,
    val spotifyId: String?,
    val spotifyUrl: String?,
    val coverUrl: String?,
    val requestedBy: String,
    val source: String,
    val status: String,
    val position: Int,
    val memo: String?,
    val createdAt: String
)
