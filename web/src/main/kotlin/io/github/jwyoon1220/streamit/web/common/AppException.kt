package io.github.jwyoon1220.streamit.web.common

sealed class AppException(message: String, val code: String) : RuntimeException(message) {
    class Unauthorized(message: String = "Invalid credentials") : AppException(message, "UNAUTHORIZED")
    class Forbidden(message: String = "Access denied") : AppException(message, "FORBIDDEN")
    class Conflict(message: String) : AppException(message, "CONFLICT")
    class NotFound(message: String) : AppException(message, "NOT_FOUND")
    class BadRequest(message: String) : AppException(message, "BAD_REQUEST")
    class AccountLocked(message: String) : AppException(message, "ACCOUNT_LOCKED")
    class PendingApproval(message: String = "Account is pending approval") : AppException(message, "PENDING_APPROVAL")
    class TooManyRequests(message: String = "Too many requests") : AppException(message, "TOO_MANY_REQUESTS")
}
