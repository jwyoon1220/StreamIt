package io.github.jwyoon1220.streamit.web.common

import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.http.converter.HttpMessageNotReadableException
import org.springframework.security.access.AccessDeniedException
import org.springframework.web.bind.MethodArgumentNotValidException
import org.springframework.web.bind.annotation.ExceptionHandler
import org.springframework.web.bind.annotation.RestControllerAdvice

@RestControllerAdvice
class GlobalExceptionHandler {

    @ExceptionHandler(AppException.Unauthorized::class)
    fun handleUnauthorized(ex: AppException.Unauthorized) =
        response(HttpStatus.UNAUTHORIZED, ex.code, ex.message ?: "Unauthorized")

    @ExceptionHandler(AppException.Forbidden::class)
    fun handleForbidden(ex: AppException.Forbidden) =
        response(HttpStatus.FORBIDDEN, ex.code, ex.message ?: "Forbidden")

    @ExceptionHandler(AppException.Conflict::class)
    fun handleConflict(ex: AppException.Conflict) =
        response(HttpStatus.CONFLICT, ex.code, ex.message ?: "Conflict")

    @ExceptionHandler(AppException.NotFound::class)
    fun handleNotFound(ex: AppException.NotFound) =
        response(HttpStatus.NOT_FOUND, ex.code, ex.message ?: "Not found")

    @ExceptionHandler(AppException.BadRequest::class)
    fun handleBadRequest(ex: AppException.BadRequest) =
        response(HttpStatus.BAD_REQUEST, ex.code, ex.message ?: "Bad request")

    @ExceptionHandler(AppException.AccountLocked::class)
    fun handleLocked(ex: AppException.AccountLocked) =
        response(HttpStatus.FORBIDDEN, ex.code, ex.message ?: "Account locked")

    @ExceptionHandler(AppException.PendingApproval::class)
    fun handlePending(ex: AppException.PendingApproval) =
        response(HttpStatus.FORBIDDEN, ex.code, ex.message ?: "Pending approval")

    @ExceptionHandler(AppException.TooManyRequests::class)
    fun handleRateLimit(ex: AppException.TooManyRequests) =
        response(HttpStatus.TOO_MANY_REQUESTS, ex.code, ex.message ?: "Too many requests")

    @ExceptionHandler(MethodArgumentNotValidException::class)
    fun handleValidation(ex: MethodArgumentNotValidException): ResponseEntity<ApiResponse<Nothing>> {
        val message = ex.bindingResult.fieldErrors
            .joinToString("; ") { "${it.field}: ${it.defaultMessage}" }
        return response(HttpStatus.BAD_REQUEST, "VALIDATION_ERROR", message)
    }

    @ExceptionHandler(AccessDeniedException::class)
    fun handleAccessDenied(ex: AccessDeniedException) =
        response(HttpStatus.FORBIDDEN, "FORBIDDEN", "Access denied")

    @ExceptionHandler(HttpMessageNotReadableException::class)
    fun handleMalformedJson(ex: HttpMessageNotReadableException) =
        response(HttpStatus.BAD_REQUEST, "BAD_REQUEST", "Malformed request body")

    @ExceptionHandler(Exception::class)
    fun handleGeneric(ex: Exception): ResponseEntity<ApiResponse<Nothing>> {
        return response(HttpStatus.INTERNAL_SERVER_ERROR, "INTERNAL_ERROR", "Internal server error")
    }

    private fun response(status: HttpStatus, code: String, message: String) =
        ResponseEntity.status(status).body(ApiResponse.fail(code, message))
}
