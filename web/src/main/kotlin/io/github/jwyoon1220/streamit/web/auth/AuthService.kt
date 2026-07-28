package io.github.jwyoon1220.streamit.web.auth

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.HmacSigner
import io.github.jwyoon1220.streamit.security.PasswordHasher
import io.github.jwyoon1220.streamit.security.RsaJwtProvider
import io.github.jwyoon1220.streamit.security.SecureTokenGenerator
import io.github.jwyoon1220.streamit.security.TokenStore
import io.github.jwyoon1220.streamit.web.audit.AuditService
import io.github.jwyoon1220.streamit.web.auth.dto.LoginRequest
import io.github.jwyoon1220.streamit.web.auth.dto.RefreshRequest
import io.github.jwyoon1220.streamit.web.auth.dto.SignupRequest
import io.github.jwyoon1220.streamit.web.auth.dto.TokenResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.getInt
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.getStringOrNull
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.common.sha256Hex
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonElement
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class AuthService(
    private val udsClient: UdsClient,
    private val rsaJwtProvider: RsaJwtProvider,
    private val aesGcmCipher: AesGcmCipher,
    private val emailHmacSigner: HmacSigner,
    private val tokenStore: TokenStore,
    private val auditService: AuditService
) {
    @Value("\${jwt.access-expiration-ms:900000}")
    private var accessExpirationMs: Long = 900_000L

    @Value("\${jwt.refresh-expiration-ms:604800000}")
    private var refreshExpirationMs: Long = 604_800_000L

    fun signup(request: SignupRequest): Unit {
        validatePassword(request.password)

        val emailHash = emailHmacSigner.sign(request.email)
        val existing = queryRows("FindUserByEmailHash", "emailHash" to emailHash)
        if (existing.isNotEmpty()) throw AppException.Conflict("Email is already registered")

        val (emailEnc, emailIv) = aesGcmCipher.encrypt(request.email)
        val (nameEnc, nameIv) = aesGcmCipher.encrypt(request.name)
        val passwordHash = PasswordHasher.hash(request.password)
        val userId = UUID.randomUUID().toString()

        execute("CreateUser",
            "id" to userId,
            "emailHash" to emailHash,
            "emailEnc" to emailEnc,
            "emailIv" to emailIv,
            "nameEnc" to nameEnc,
            "nameIv" to nameIv,
            "passwordHash" to passwordHash,
            "role" to "ROLE_USER",
            "status" to "ACTIVE",
            "createdAt" to Instant.now().toString()
        )
        auditService.log("USER_SIGNUP", userId = userId)
    }

    fun login(request: LoginRequest, clientIp: String?, userAgent: String?): TokenResponse {
        val emailHash = emailHmacSigner.sign(request.email)
        val rows = queryRows("FindUserByEmailHash", "emailHash" to emailHash)

        if (rows.isEmpty()) {
            // Timing attack prevention: run BCrypt even if user not found
            PasswordHasher.verify("dummy", DUMMY_HASH)
            auditService.log("LOGIN_FAILURE", ip = clientIp, userAgent = userAgent)
            throw AppException.Unauthorized()
        }

        val row = rows.first()
        val userId = row.getString("id")
        val storedHash = row.getString("password_hash")
        val role = row.getString("role")
        val status = row.getString("status")
        val failedAttempts = row.getInt("failed_attempts")
        val lockedUntil = row.getStringOrNull("locked_until")

        // Check lock
        if (status == "LOCKED") {
            if (lockedUntil != null && Instant.now().isBefore(Instant.parse(lockedUntil))) {
                throw AppException.AccountLocked("Account is locked until $lockedUntil")
            }
            // Lock expired — auto-unlock
            execute("ResetUser", "id" to userId)
        }

        if (status == "PENDING_APPROVAL") throw AppException.PendingApproval()

        if (!PasswordHasher.verify(request.password, storedHash)) {
            val newCount = failedAttempts + 1
            execute("IncrementFailedAttempts", "id" to userId)
            if (newCount >= MAX_FAILED_ATTEMPTS) {
                val lockExpiry = Instant.now().plusSeconds(LOCK_DURATION_SECONDS)
                execute("LockUser", "lockedUntil" to lockExpiry.toString(), "id" to userId)
                auditService.log("LOGIN_LOCKED", userId = userId, ip = clientIp, userAgent = userAgent)
            } else {
                auditService.log("LOGIN_FAILURE", userId = userId, ip = clientIp, userAgent = userAgent)
            }
            throw AppException.Unauthorized()
        }

        execute("ResetUser", "id" to userId)

        val isAdmin = role in ADMIN_ROLES
        val claims = mutableMapOf<String, Any>("role" to role)
        if (isAdmin && clientIp != null) claims["ip"] = clientIp

        val accessToken = rsaJwtProvider.generateAccessToken(userId, claims)
        val refreshToken = SecureTokenGenerator.hex(32)
        val tokenHash = sha256Hex(refreshToken)
        tokenStore.put(tokenHash, userId, UUID.randomUUID().toString(), refreshExpirationMs, clientIp, userAgent)

        auditService.log("LOGIN_SUCCESS", userId = userId, ip = clientIp, userAgent = userAgent)
        return TokenResponse(accessToken, refreshToken, expiresIn = accessExpirationMs / 1000)
    }

    fun refresh(request: RefreshRequest, clientIp: String?, userAgent: String?): TokenResponse {
        val tokenHash = sha256Hex(request.refreshToken)
        val entry = tokenStore.find(tokenHash) ?: throw AppException.Unauthorized("Refresh token invalid or expired")

        if (entry.revoked) {
            tokenStore.revokeFamily(entry.familyId)
            auditService.log("TOKEN_REUSE_DETECTED", userId = entry.userId, ip = clientIp, userAgent = userAgent)
            throw AppException.Unauthorized("Refresh token reuse detected — all sessions revoked")
        }

        tokenStore.revoke(tokenHash)

        val userRows = queryRows("FindUserById", "id" to entry.userId)
        val userRow = userRows.firstOrNull() ?: throw AppException.Unauthorized("User not found")
        val role = userRow.getString("role")

        val claims = mutableMapOf<String, Any>("role" to role)
        if (role in ADMIN_ROLES && clientIp != null) claims["ip"] = clientIp

        val newAccessToken = rsaJwtProvider.generateAccessToken(entry.userId, claims)
        val newRefreshToken = SecureTokenGenerator.hex(32)
        val newHash = sha256Hex(newRefreshToken)
        tokenStore.put(newHash, entry.userId, entry.familyId, refreshExpirationMs, clientIp, userAgent)

        return TokenResponse(newAccessToken, newRefreshToken, expiresIn = accessExpirationMs / 1000)
    }

    fun logout(request: RefreshRequest) {
        val tokenHash = sha256Hex(request.refreshToken)
        tokenStore.revoke(tokenHash)
    }

    // ── Helpers ───────────────────────────────────────────────────────────────

    private fun queryRows(op: String, vararg params: Pair<String, Any?>): List<Map<String, JsonElement>> {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        return when (response) {
            is DbResponse.Rows -> response.rows
            is DbResponse.Failure -> throw RuntimeException("DB error: ${response.message}")
            else -> emptyList()
        }
    }

    private fun execute(op: String, vararg params: Pair<String, Any?>) {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        if (response is DbResponse.Failure) throw RuntimeException("DB error: ${response.message}")
    }

    private fun validatePassword(password: String) {
        val valid = password.length >= 12 &&
            password.any { it.isUpperCase() } &&
            password.any { it.isLowerCase() } &&
            password.any { it.isDigit() } &&
            password.any { !it.isLetterOrDigit() }
        if (!valid) throw AppException.BadRequest(
            "Password must be at least 12 characters and contain uppercase, lowercase, digit, and special character"
        )
    }

    companion object {
        private const val MAX_FAILED_ATTEMPTS = 5
        private const val LOCK_DURATION_SECONDS = 30 * 60L
        private val ADMIN_ROLES = setOf("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
        private val DUMMY_HASH: String by lazy { PasswordHasher.hash("dummy-for-timing-attack-prevention") }
    }
}
