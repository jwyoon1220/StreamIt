package io.github.jwyoon1220.streamit.web.auth.dto

data class SessionInfo(
    val userId: String,
    val role: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
    val chzzkChannelId: String? = null
)
