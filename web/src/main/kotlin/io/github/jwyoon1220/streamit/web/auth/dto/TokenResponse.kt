package io.github.jwyoon1220.streamit.web.auth.dto

data class TokenResponse(
    val accessToken: String,
    val refreshToken: String,
    val tokenType: String = "Bearer",
    val expiresIn: Long,
    val userId: String,
    val role: String,
    val chzzkChannelId: String? = null
)
