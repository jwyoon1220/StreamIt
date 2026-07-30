package io.github.jwyoon1220.streamit.web.form.dto

data class FormDetailDto(
    val form: FormDto,
    val fields: List<FormFieldDto>
)
