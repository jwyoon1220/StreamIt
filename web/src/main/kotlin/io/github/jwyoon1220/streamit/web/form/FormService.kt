package io.github.jwyoon1220.streamit.web.form

import com.fasterxml.jackson.databind.ObjectMapper
import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.HmacSigner
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.getInt
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.getStringOrNull
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.form.dto.FormCreateRequest
import io.github.jwyoon1220.streamit.web.form.dto.FormDetailDto
import io.github.jwyoon1220.streamit.web.form.dto.FormDto
import io.github.jwyoon1220.streamit.web.form.dto.FormFieldDto
import io.github.jwyoon1220.streamit.web.form.dto.FormFieldRequest
import io.github.jwyoon1220.streamit.web.form.dto.FormSubmissionDto
import io.github.jwyoon1220.streamit.web.form.dto.FormSubmitRequest
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonElement
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class FormService(
    private val udsClient: UdsClient,
    private val aesGcmCipher: AesGcmCipher,
    private val emailHmacSigner: HmacSigner,
    private val objectMapper: ObjectMapper
) {

    companion object {
        private val VALID_LICENSES = setOf(
            "CC0", "CC_BY", "CC_BY_SA", "CC_BY_NC", "CC_BY_NC_SA", "CC_BY_ND", "CC_BY_NC_ND"
        )
        private val VALID_FIELD_TYPES = setOf("SHORT_TEXT", "LONG_TEXT", "SINGLE_CHOICE", "MULTIPLE_CHOICE")
        private val CHOICE_TYPES = setOf("SINGLE_CHOICE", "MULTIPLE_CHOICE")
    }

    fun createForm(creatorId: String, req: FormCreateRequest): FormDetailDto {
        if (req.license !in VALID_LICENSES) throw AppException.BadRequest("유효하지 않은 라이선스입니다: ${req.license}")
        req.fields.forEachIndexed { i, f -> validateField(f, i) }

        val id = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        execute(
            "CreateForm",
            "id" to id, "creatorId" to creatorId,
            "title" to req.title, "description" to req.description,
            "license" to req.license,
            "collectNickname" to if (req.collectNickname) 1 else 0,
            "collectEmail" to if (req.collectEmail) 1 else 0,
            "createdAt" to now, "updatedAt" to now
        )

        req.fields.forEachIndexed { idx, f -> insertField(id, f, idx) }

        return getFormDetail(id)
    }

    fun getFormDetail(id: String): FormDetailDto {
        val rows = queryRows("GetFormById", "id" to id)
        val row = rows.firstOrNull() ?: throw AppException.NotFound("폼을 찾을 수 없습니다")
        val fields = queryRows("ListFormFields", "formId" to id).map { it.toFieldDto() }
        return FormDetailDto(form = row.toFormDto(), fields = fields)
    }

    fun listMyForms(creatorId: String): List<FormDto> {
        return queryRows("ListFormsByCreator", "creatorId" to creatorId).map { row ->
            val count = queryRows("CountFormSubmissions", "formId" to row.getString("id"))
                .firstOrNull()?.getInt("count") ?: 0
            row.toFormDto(submissionCount = count)
        }
    }

    fun updateForm(id: String, requesterId: String, req: FormCreateRequest): FormDetailDto {
        val existing = fetchFormOrThrow(id)
        if (existing.getString("creator_id") != requesterId) throw AppException.Forbidden()
        if (req.license !in VALID_LICENSES) throw AppException.BadRequest("유효하지 않은 라이선스입니다: ${req.license}")
        req.fields.forEachIndexed { i, f -> validateField(f, i) }

        val now = Instant.now().toString()
        execute(
            "UpdateForm",
            "title" to req.title, "description" to req.description,
            "license" to req.license,
            "collectNickname" to if (req.collectNickname) 1 else 0,
            "collectEmail" to if (req.collectEmail) 1 else 0,
            "updatedAt" to now, "id" to id
        )
        execute("DeleteFormFieldsByFormId", "formId" to id)
        req.fields.forEachIndexed { idx, f -> insertField(id, f, idx) }

        return getFormDetail(id)
    }

    fun closeForm(id: String, requesterId: String, closed: Boolean) {
        val existing = fetchFormOrThrow(id)
        if (existing.getString("creator_id") != requesterId) throw AppException.Forbidden()
        execute("CloseForm", "isClosed" to if (closed) 1 else 0, "updatedAt" to Instant.now().toString(), "id" to id)
    }

    fun deleteForm(id: String, requesterId: String) {
        val existing = fetchFormOrThrow(id)
        if (existing.getString("creator_id") != requesterId) throw AppException.Forbidden()
        // cascade: answers → submissions → fields → form
        execute("DeleteFormAnswersByFormId", "formId" to id)
        execute("DeleteFormSubmissionsByFormId", "formId" to id)
        execute("DeleteFormFieldsByFormId", "formId" to id)
        execute("DeleteForm", "id" to id)
    }

    fun submitForm(id: String, submitterId: String?, req: FormSubmitRequest): FormSubmissionDto {
        val formRow = fetchFormOrThrow(id)
        if (formRow.getInt("is_closed") == 1) throw AppException.BadRequest("폼이 마감되었습니다")

        val fields = queryRows("ListFormFields", "formId" to id).map { it.toFieldDto() }
        validateAnswers(fields, req.answers)

        val (emailHash, emailEnc, emailIv) = if (!req.email.isNullOrBlank()) {
            val hash = emailHmacSigner.sign(req.email)
            val encrypted = aesGcmCipher.encrypt(req.email)
            Triple(hash, encrypted.ciphertext, encrypted.iv)
        } else {
            Triple(null, null, null)
        }

        val submissionId = UUID.randomUUID().toString()
        val now = Instant.now().toString()
        execute(
            "CreateFormSubmission",
            "id" to submissionId, "formId" to id,
            "submitterId" to submitterId,
            "nickname" to req.nickname?.takeIf { it.isNotBlank() },
            "emailHash" to emailHash, "emailEnc" to emailEnc, "emailIv" to emailIv,
            "submittedAt" to now
        )

        req.answers.forEach { ans ->
            execute(
                "CreateFormSubmissionAnswer",
                "id" to UUID.randomUUID().toString(),
                "submissionId" to submissionId,
                "fieldId" to ans.fieldId,
                "answer" to ans.answer,
                "createdAt" to now
            )
        }

        val answerDtos = req.answers.map { FormSubmissionDto.AnswerDto(it.fieldId, it.answer) }
        return FormSubmissionDto(
            id = submissionId,
            nickname = req.nickname?.takeIf { it.isNotBlank() },
            hasEmail = emailEnc != null,
            submittedAt = now,
            answers = answerDtos
        )
    }

    fun listSubmissions(id: String, requesterId: String): List<FormSubmissionDto> {
        val existing = fetchFormOrThrow(id)
        if (existing.getString("creator_id") != requesterId) throw AppException.Forbidden()

        return queryRows("ListFormSubmissions", "formId" to id).map { sub ->
            val subId = sub.getString("id")
            val answers = queryRows("ListSubmissionAnswers", "submissionId" to subId)
                .map { FormSubmissionDto.AnswerDto(it.getString("field_id"), it.getString("answer")) }
            FormSubmissionDto(
                id = subId,
                nickname = sub.getStringOrNull("nickname"),
                hasEmail = sub.getStringOrNull("email_enc")?.isNotEmpty() == true,
                submittedAt = sub.getString("submitted_at"),
                answers = answers
            )
        }
    }

    fun exportCsv(id: String, requesterId: String): ByteArray {
        val detail = getFormDetail(id)
        if (detail.form.creatorId != requesterId) throw AppException.Forbidden()
        val submissions = listSubmissions(id, requesterId)
        val fields = detail.fields

        val sb = StringBuilder()
        sb.append('﻿') // UTF-8 BOM for Excel

        val headers = mutableListOf("제출시간", "닉네임", "이메일제공")
        fields.forEach { headers.add(it.label) }
        sb.append(headers.joinToString(",") { csvEscape(it) }).append("\r\n")

        for (sub in submissions) {
            val answerMap = sub.answers.associateBy { it.fieldId }
            val row = mutableListOf(sub.submittedAt, sub.nickname ?: "", if (sub.hasEmail) "O" else "X")
            for (field in fields) {
                val raw = answerMap[field.id]?.answer ?: ""
                val display = if (field.type == "MULTIPLE_CHOICE") {
                    runCatching {
                        @Suppress("UNCHECKED_CAST")
                        (objectMapper.readValue(raw, List::class.java) as List<String>).joinToString("; ")
                    }.getOrElse { raw }
                } else raw
                row.add(display)
            }
            sb.append(row.joinToString(",") { csvEscape(it) }).append("\r\n")
        }

        return sb.toString().toByteArray(Charsets.UTF_8)
    }

    private fun csvEscape(value: String): String {
        // Neutralize spreadsheet formula injection (=, +, -, @, %, TAB prefix)
        val safe = if (value.isNotEmpty() && value[0] in setOf('=', '+', '-', '@', '%', '\t'))
            "'$value" else value
        return if (safe.contains(',') || safe.contains('"') || safe.contains('\n') || safe.contains('\r'))
            "\"${safe.replace("\"", "\"\"")}\""
        else safe
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    private fun fetchFormOrThrow(id: String): Map<String, JsonElement> =
        queryRows("GetFormById", "id" to id).firstOrNull() ?: throw AppException.NotFound("폼을 찾을 수 없습니다")

    private fun insertField(formId: String, f: FormFieldRequest, position: Int) {
        val optionsJson = if (f.options != null) objectMapper.writeValueAsString(f.options) else null
        execute(
            "CreateFormField",
            "id" to UUID.randomUUID().toString(),
            "formId" to formId,
            "type" to f.type,
            "label" to f.label,
            "required" to if (f.required) 1 else 0,
            "options" to optionsJson,
            "position" to position,
            "createdAt" to Instant.now().toString()
        )
    }

    private fun validateField(f: FormFieldRequest, index: Int) {
        if (f.type !in VALID_FIELD_TYPES)
            throw AppException.BadRequest("필드 $index: 유효하지 않은 타입 '${f.type}'")
        if (f.type in CHOICE_TYPES && f.options.isNullOrEmpty())
            throw AppException.BadRequest("필드 $index: 선택형 필드에는 옵션이 필요합니다")
        f.options?.forEach { opt ->
            if (opt.length > 200) throw AppException.BadRequest("필드 $index: 옵션이 너무 깁니다 (최대 200자)")
        }
    }

    @Suppress("UNCHECKED_CAST")
    private fun validateAnswers(fields: List<FormFieldDto>, answers: List<FormSubmitRequest.AnswerRequest>) {
        val answerMap = answers.associateBy { it.fieldId }
        for (field in fields) {
            val ans = answerMap[field.id]
            if (field.required && (ans == null || ans.answer.isBlank()))
                throw AppException.BadRequest("'${field.label}' 필드는 필수입니다")

            if (ans == null) continue
            if (field.type in CHOICE_TYPES && field.options != null) {
                if (field.type == "SINGLE_CHOICE") {
                    if (ans.answer !in field.options)
                        throw AppException.BadRequest("'${field.label}': 유효하지 않은 선택값입니다")
                } else {
                    val selected = runCatching {
                        objectMapper.readValue(ans.answer, List::class.java) as List<String>
                    }.getOrElse { throw AppException.BadRequest("'${field.label}': 답변 형식이 잘못되었습니다") }
                    val invalid = selected.filter { it !in field.options }
                    if (invalid.isNotEmpty())
                        throw AppException.BadRequest("'${field.label}': 유효하지 않은 선택값입니다")
                }
            }
        }
    }

    private fun Map<String, JsonElement>.toFormDto(submissionCount: Int = 0) = FormDto(
        id = getString("id"),
        creatorId = getString("creator_id"),
        title = getString("title"),
        description = getStringOrNull("description"),
        license = getString("license"),
        isClosed = getInt("is_closed") == 1,
        collectNickname = getInt("collect_nickname") == 1,
        collectEmail = getInt("collect_email") == 1,
        createdAt = getString("created_at"),
        updatedAt = getString("updated_at"),
        submissionCount = submissionCount
    )

    @Suppress("UNCHECKED_CAST")
    private fun Map<String, JsonElement>.toFieldDto(): FormFieldDto {
        val optionsRaw = getStringOrNull("options")
        val options = if (optionsRaw != null)
            runCatching { objectMapper.readValue(optionsRaw, List::class.java) as List<String> }.getOrNull()
        else null
        return FormFieldDto(
            id = getString("id"),
            type = getString("type"),
            label = getString("label"),
            required = getInt("required") == 1,
            options = options,
            position = getInt("position")
        )
    }

    private fun queryRows(op: String, vararg params: Pair<String, Any?>): List<Map<String, JsonElement>> {
        return when (val res = udsClient.send(DbRequest(op, jsonParams(*params)))) {
            is DbResponse.Rows -> res.rows
            is DbResponse.Failure -> throw RuntimeException("DB error [$op]: ${res.message}")
            else -> emptyList()
        }
    }

    private fun execute(op: String, vararg params: Pair<String, Any?>) {
        val res = udsClient.send(DbRequest(op, jsonParams(*params)))
        if (res is DbResponse.Failure) throw RuntimeException("DB error [$op]: ${res.message}")
    }
}
