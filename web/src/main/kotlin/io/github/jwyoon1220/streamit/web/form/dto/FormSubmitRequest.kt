package io.github.jwyoon1220.streamit.web.form.dto

import jakarta.validation.Valid
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class FormSubmitRequest(
    @field:Size(max = 100)
    val nickname: String? = null,
    @field:Email @field:Size(max = 320)
    val email: String? = null,
    @field:Valid
    val answers: List<AnswerRequest> = emptyList()
) {
    data class AnswerRequest(
        @field:NotBlank @field:Size(max = 36)
        val fieldId: String,
        @field:Size(max = 5000)
        val answer: String = ""
    )
}
