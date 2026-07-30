package io.github.jwyoon1220.streamit.web.songbook.dto

data class AllowedSongDto(
    val id: String,
    val title: String,
    val artist: String?,
    val album: String?,
    val spotifyId: String?,
    val spotifyUrl: String?,
    val coverUrl: String?,
    val createdAt: String
)
