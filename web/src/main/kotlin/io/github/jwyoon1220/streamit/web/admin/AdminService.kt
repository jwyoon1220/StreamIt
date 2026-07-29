package io.github.jwyoon1220.streamit.web.admin

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.HmacSigner
import io.github.jwyoon1220.streamit.security.PasswordHasher
import io.github.jwyoon1220.streamit.security.SecureTokenGenerator
import io.github.jwyoon1220.streamit.web.admin.dto.AdminRegisterRequest
import io.github.jwyoon1220.streamit.web.admin.dto.BreachNotificationRequest
import io.github.jwyoon1220.streamit.web.admin.dto.InviteRequest
import io.github.jwyoon1220.streamit.web.audit.AuditService
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.getInt
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.getStringOrNull
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.common.sha256Hex
import org.slf4j.LoggerFactory
import io.github.jwyoon1220.streamit.web.email.EmailNotificationService
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonElement
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class AdminService(
    private val udsClient: UdsClient,
    private val aesGcmCipher: AesGcmCipher,
    private val emailHmacSigner: HmacSigner,
    private val emailService: EmailNotificationService,
    private val auditService: AuditService
) {
    private val log = LoggerFactory.getLogger(AdminService::class.java)
    fun invite(request: InviteRequest, callerAdminId: String) {
        val emailHash = emailHmacSigner.sign(request.email)

        // Reject if already registered
        val userRows = queryRows("FindUserByEmailHash", "emailHash" to emailHash)
        if (userRows.isNotEmpty()) throw AppException.Conflict("Email is already registered")

        // Reject if active invitation exists
        val activeInv = queryRows("FindActiveInvitationByEmailHash",
            "emailHash" to emailHash,
            "now" to Instant.now().toString()
        )
        if (activeInv.isNotEmpty()) throw AppException.Conflict("An active invitation already exists for this email")

        val rawToken = SecureTokenGenerator.hex(32)
        val tokenHash = sha256Hex(rawToken)
        val (emailEnc, emailIv) = aesGcmCipher.encrypt(request.email)

        execute("CreateInvitation",
            "id" to UUID.randomUUID().toString(),
            "emailHash" to emailHash,
            "emailEnc" to emailEnc,
            "emailIv" to emailIv,
            "role" to request.role,
            "tokenHash" to tokenHash,
            "expiresAt" to Instant.now().plusSeconds(INVITATION_TTL_SECONDS).toString(),
            "createdBy" to callerAdminId,
            "createdAt" to Instant.now().toString()
        )

        emailService.sendInvitation(request.email, rawToken, request.role)
        auditService.log("ADMIN_INVITE", performingAdminId = callerAdminId)
    }

    fun register(request: AdminRegisterRequest) {
        validatePassword(request.password)

        val tokenHash = sha256Hex(request.invitationToken)
        val invRows = queryRows("FindInvitationByTokenHash", "tokenHash" to tokenHash)
        val invRow = invRows.firstOrNull() ?: throw AppException.BadRequest("Invalid invitation token")

        val used = invRow.getInt("used")
        if (used != 0) {
            throw AppException.BadRequest("Invitation token has already been used")
        }

        val expiresAt = invRow.getString("expires_at")
        if (Instant.now().isAfter(Instant.parse(expiresAt))) {
            execute("MarkInvitationUsed", "id" to invRow.getString("id"))
            throw AppException.BadRequest("Invitation token has expired")
        }

        val role = invRow.getString("role")
        val emailEnc = invRow.getString("email_enc")
        val emailIv = invRow.getString("email_iv")
        val emailHash = invRow.getString("email_hash")

        val email = aesGcmCipher.decrypt(AesGcmCipher.EncryptedData(emailEnc, emailIv))
        val (nameEnc, nameIv) = aesGcmCipher.encrypt(request.name)
        val passwordHash = PasswordHasher.hash(request.password)
        val userId = email

        execute("CreateUser",
            "id" to userId,
            "emailHash" to emailHash,
            "emailEnc" to emailEnc,
            "emailIv" to emailIv,
            "nameEnc" to nameEnc,
            "nameIv" to nameIv,
            "passwordHash" to passwordHash,
            "role" to role,
            "status" to "PENDING_APPROVAL",
            "chzzkEnc" to null,
            "chzzkIv" to null,
            "createdAt" to Instant.now().toString()
        )

        execute("MarkInvitationUsed", "id" to invRow.getString("id"))
        auditService.log("ADMIN_REGISTER", userId = userId)
    }

    fun getPendingUsers(): List<io.github.jwyoon1220.streamit.web.admin.dto.PendingUserResponse> {
        val rows = queryRows("FindPendingUsers")
        return rows.map { row ->
            val id = row.getString("id")
            val emailEnc = row.getString("email_enc")
            val emailIv = row.getString("email_iv")
            val nameEnc = row.getString("name_enc")
            val nameIv = row.getString("name_iv")
            val role = row.getString("role")

            val email = aesGcmCipher.decrypt(AesGcmCipher.EncryptedData(emailEnc, emailIv))
            val name = aesGcmCipher.decrypt(AesGcmCipher.EncryptedData(nameEnc, nameIv))
            io.github.jwyoon1220.streamit.web.admin.dto.PendingUserResponse(id, email, name, role)
        }
    }

    fun approve(targetUserId: String, callerAdminId: String) {
        val rows = queryRows("FindUserById", "id" to targetUserId)
        val row = rows.firstOrNull() ?: throw AppException.NotFound("User not found")

        if (row.getString("status") != "PENDING_APPROVAL") {
            throw AppException.BadRequest("User is not in PENDING_APPROVAL status")
        }

        execute("UpdateUserStatus", "status" to "ACTIVE", "id" to targetUserId)
        auditService.log("ADMIN_APPROVE", userId = targetUserId, performingAdminId = callerAdminId)

        val emailEnc = row.getString("email_enc")
        val emailIv = row.getString("email_iv")
        val email = aesGcmCipher.decrypt(AesGcmCipher.EncryptedData(emailEnc, emailIv))
        emailService.sendApprovalNotification(email)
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

    fun notifyBreach(callerAdminId: String, request: BreachNotificationRequest): Int {
        // Contact all active users + withdrawn users still within 30-day email retention window
        val retentionCutoff = java.time.Instant.now().minusSeconds(WITHDRAWAL_RETENTION_SECONDS).toString()
        val rows = queryRows("FindUsersForBreachNotification", "withdrawnAfter" to retentionCutoff)

        var notified = 0
        for (row in rows) {
            try {
                val emailEnc = row.getString("email_enc")
                val emailIv = row.getString("email_iv")
                if (emailEnc.isEmpty()) continue  // safety: already purged
                val email = aesGcmCipher.decrypt(AesGcmCipher.EncryptedData(emailEnc, emailIv))
                emailService.sendBreachNotification(email, request.message)
                notified++
            } catch (e: Exception) {
                log.error("[BreachNotify] Failed to notify user ${row.getStringOrNull("id")}: ${e.message}")
            }
        }

        log.warn("[SECURITY] Breach notification dispatched by admin=$callerAdminId, notified=$notified users")
        auditService.log(
            "BREACH_NOTIFICATION",
            performingAdminId = callerAdminId,
            details = mapOf("notified" to notified.toString())
        )
        return notified
    }

    companion object {
        private const val INVITATION_TTL_SECONDS = 24 * 60 * 60L       // 24 hours
        private const val WITHDRAWAL_RETENTION_SECONDS = 30 * 24 * 3600L  // 30 days
    }
}
