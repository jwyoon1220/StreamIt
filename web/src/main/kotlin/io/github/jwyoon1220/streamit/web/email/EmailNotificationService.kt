package io.github.jwyoon1220.streamit.web.email

import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component

@Component
class EmailNotificationService {

    private val log = LoggerFactory.getLogger(EmailNotificationService::class.java)

    fun sendInvitation(to: String, token: String, role: String) {
        log.info("""
            ┌─ [EMAIL STUB] Admin Invitation ──────────────────────────────
            │  To:    $to
            │  Role:  $role
            │  Token: $token
            │  Use POST /api/v1/admin/register with this token.
            └────────────────────────────────────────────────────────────
        """.trimIndent())
    }

    fun sendApprovalNotification(to: String) {
        log.info("""
            ┌─ [EMAIL STUB] Account Approved ──────────────────────────────
            │  To:  $to
            │  Your admin account has been approved. You may now log in.
            └──────────────────────────────────────────────────────────────
        """.trimIndent())
    }
}
