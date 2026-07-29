package io.github.jwyoon1220.streamit.web.auth.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

data class EmailVerificationRequest(
    @field:NotBlank @field:Email
    val email: String
)
