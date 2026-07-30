package io.github.jwyoon1220.streamit.web.form.dto

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class FormFieldRequest(
    @field:NotBlank @field:Size(max = 200)
    val label: String,
    @field:NotBlank
    val type: String,
    val required: Boolean = false,
    @field:Size(max = 50)
    val options: List<String>? = null
)
