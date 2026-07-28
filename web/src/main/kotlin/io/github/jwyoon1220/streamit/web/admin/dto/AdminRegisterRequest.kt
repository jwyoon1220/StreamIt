package io.github.jwyoon1220.streamit.web.admin.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class AdminRegisterRequest(
    @field:NotBlank
    val invitationToken: String,

    @field:NotBlank @field:Size(min = 12, max = 128)
    val password: String,

    @field:NotBlank @field:Size(min = 1, max = 64)
    val name: String
)
