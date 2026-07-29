package io.github.jwyoon1220.streamit.web.songbook.dto

data class SessionStatusDto(
    val active: Boolean,
    val startedAt: String? = null
)
