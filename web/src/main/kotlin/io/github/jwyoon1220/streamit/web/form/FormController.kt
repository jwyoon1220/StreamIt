package io.github.jwyoon1220.streamit.web.form

import io.github.jwyoon1220.streamit.security.RateLimiter
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import io.github.jwyoon1220.streamit.web.form.dto.FormCreateRequest
import io.github.jwyoon1220.streamit.web.form.dto.FormDetailDto
import io.github.jwyoon1220.streamit.web.form.dto.FormDto
import io.github.jwyoon1220.streamit.web.form.dto.FormSubmissionDto
import io.github.jwyoon1220.streamit.web.form.dto.FormSubmitRequest
import io.github.jwyoon1220.streamit.web.security.StreamItUserDetails
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PatchMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/forms")
class FormController(
    private val formService: FormService,
    private val formSubmitRateLimiter: RateLimiter
) {

    // ── Public ───────────────────────────────────────────────────────────────

    @GetMapping("/{id}")
    fun getForm(@PathVariable id: String): ResponseEntity<ApiResponse<FormDetailDto>> =
        ResponseEntity.ok(ApiResponse.ok(formService.getFormDetail(id)))

    @PostMapping("/{id}/submit")
    fun submitForm(
        @PathVariable id: String,
        @Valid @RequestBody req: FormSubmitRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails?,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<FormSubmissionDto>> {
        val ip = extractClientIp(httpRequest)
        if (!formSubmitRateLimiter.tryAcquire("form-submit:$ip"))
            throw AppException.TooManyRequests("제출 요청이 너무 많습니다. 잠시 후 다시 시도해 주세요.")
        val submitterId = principal?.userId
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(formService.submitForm(id, submitterId, req)))
    }

    // ── Authenticated ────────────────────────────────────────────────────────

    @GetMapping
    fun listMyForms(
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<List<FormDto>>> =
        ResponseEntity.ok(ApiResponse.ok(formService.listMyForms(principal.userId)))

    @PostMapping
    fun createForm(
        @Valid @RequestBody req: FormCreateRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<FormDetailDto>> =
        ResponseEntity.status(HttpStatus.CREATED)
            .body(ApiResponse.ok(formService.createForm(principal.userId, req)))

    @PutMapping("/{id}")
    fun updateForm(
        @PathVariable id: String,
        @Valid @RequestBody req: FormCreateRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<FormDetailDto>> =
        ResponseEntity.ok(ApiResponse.ok(formService.updateForm(id, principal.userId, req)))

    @PatchMapping("/{id}/status")
    fun setFormStatus(
        @PathVariable id: String,
        @RequestBody body: Map<String, Boolean>,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        formService.closeForm(id, principal.userId, body["isClosed"] ?: false)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    @DeleteMapping("/{id}")
    fun deleteForm(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<Unit>> {
        formService.deleteForm(id, principal.userId)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    @GetMapping("/{id}/submissions")
    fun listSubmissions(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ApiResponse<List<FormSubmissionDto>>> =
        ResponseEntity.ok(ApiResponse.ok(formService.listSubmissions(id, principal.userId)))

    @GetMapping("/{id}/submissions/export")
    fun exportCsv(
        @PathVariable id: String,
        @AuthenticationPrincipal principal: StreamItUserDetails
    ): ResponseEntity<ByteArray> {
        val csv = formService.exportCsv(id, principal.userId)
        return ResponseEntity.ok()
            .header("Content-Disposition", "attachment; filename*=UTF-8''form-${id}-submissions.csv")
            .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
            .body(csv)
    }
}
