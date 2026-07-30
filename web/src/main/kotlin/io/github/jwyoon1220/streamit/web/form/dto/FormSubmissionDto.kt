package io.github.jwyoon1220.streamit.web.form.dto

data class FormSubmissionDto(
    val id: String,
    val nickname: String?,
    val hasEmail: Boolean,
    val submittedAt: String,
    val answers: List<AnswerDto>
) {
    data class AnswerDto(val fieldId: String, val answer: String)
}
