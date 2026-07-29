package io.github.jwyoon1220.streamit.web.admin.dto

data class PendingUserResponse(
    val id: String,
    val email: String,
    val displayName: String,
    val role: String
)
