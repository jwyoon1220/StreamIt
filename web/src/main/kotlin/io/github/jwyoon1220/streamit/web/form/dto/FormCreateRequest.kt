package io.github.jwyoon1220.streamit.web.form.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class FormCreateRequest(
    @field:NotBlank @field:Size(max = 200)
    val title: String,
    @field:Size(max = 2000)
    val description: String? = null,
    @field:NotBlank
    val license: String,
    val collectNickname: Boolean = true,
    val collectEmail: Boolean = false,
    @field:Valid @field:Size(max = 50)
    val fields: List<FormFieldRequest> = emptyList()
)
