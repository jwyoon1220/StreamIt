package io.github.jwyoon1220.streamit.web.songbook.dto

data class SpotifyTrackDto(
    val id: String,
    val name: String,
    val artist: String,
    val album: String,
    val coverUrl: String?,
    val externalUrl: String
)
