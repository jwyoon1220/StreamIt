package io.github.jwyoon1220.streamit.web.songbook.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class SongRequestDto(
    @field:NotBlank @field:Size(max = 36)
    val allowedSongId: String
)
