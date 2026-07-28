package io.github.jwyoon1220.streamit.web.admin.dto

import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Pattern

data class InviteRequest(
    @field:NotBlank @field:Email
    val email: String,

    @field:NotBlank @field:Pattern(regexp = "ROLE_ADMIN|ROLE_SUPER_ADMIN", message = "role must be ROLE_ADMIN or ROLE_SUPER_ADMIN")
    val role: String
)
