package io.github.jwyoon1220.streamit.web.songbook.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SongRequestDto(
    @field:NotBlank @field:Size(max = 100)
    val name: String,

    @field:NotBlank @field:Size(max = 200)
    val title: String,

    @field:Size(max = 200)
    val artist: String? = null,

    val album: String? = null,
    val spotifyId: String? = null,
    val spotifyUrl: String? = null,
    val coverUrl: String? = null
)
