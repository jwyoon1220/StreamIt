package io.github.jwyoon1220.streamit.web.form.dto

data class FormDto(
    val id: String,
    val creatorId: String,
    val title: String,
    val description: String?,
    val license: String,
    val isClosed: Boolean,
    val collectNickname: Boolean,
    val collectEmail: Boolean,
    val createdAt: String,
    val updatedAt: String,
    val submissionCount: Int = 0
)
