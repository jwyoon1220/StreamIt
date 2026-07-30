package io.github.jwyoon1220.streamit.web.form.dto

data class FormFieldDto(
    val id: String,
    val type: String,
    val label: String,
    val required: Boolean,
    val options: List<String>?,
    val position: Int
)
