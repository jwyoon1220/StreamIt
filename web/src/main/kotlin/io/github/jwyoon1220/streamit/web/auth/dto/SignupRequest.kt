package io.github.jwyoon1220.streamit.web.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern
import jakarta.validation.constraints.Size

data class SignupRequest(
    @field:NotBlank @field:Email
    val email: String,

    @field:NotBlank @field:Size(min = 12, max = 128)
    val password: String,

    @field:NotBlank @field:Size(min = 1, max = 64)
    val name: String,

    @field:NotBlank
    val verificationCode: String,

    @field:NotBlank
    @field:Pattern(
        regexp = "^https://chzzk\\.naver\\.com/[0-9a-f]{32}$",
        message = "Invalid Chzzk channel URL. Expected format: https://chzzk.naver.com/<32-hex>"
    )
    val chzzkChannelUrl: String
)
