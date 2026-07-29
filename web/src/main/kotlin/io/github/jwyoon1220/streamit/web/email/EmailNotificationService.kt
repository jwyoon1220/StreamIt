package io.github.jwyoon1220.streamit.web.email

import jakarta.mail.internet.InternetAddress
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.beans.factory.annotation.Value
import org.springframework.mail.javamail.JavaMailSender
import org.springframework.mail.javamail.MimeMessageHelper
import org.springframework.stereotype.Component

@Component
class EmailNotificationService {

    private val log = LoggerFactory.getLogger(EmailNotificationService::class.java)

    @Autowired(required = false)
    private val mailSender: JavaMailSender? = null

    @Value("\${app.mail.from:contact@parin.asia}")
    private lateinit var fromEmail: String

    fun sendInvitation(to: String, token: String, role: String) {
        val subject = "[Stream It!] 관리자 초대 코드 안내"
        val body = """
            <div style="font-family: sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                <h2 style="color: #6366f1;">Stream It! 관리자 초대</h2>
                <p>안녕하세요. Stream It! 관리자 초대 코드 정보입니다.</p>
                <div style="background-color: #f3f4f6; padding: 15px; border-radius: 6px; margin: 20px 0;">
                    <p style="margin: 5px 0;"><strong>역할 (Role):</strong> $role</p>
                    <p style="margin: 5px 0;"><strong>초대 토큰 (Token):</strong> <code style="color: #ef4444; font-weight: bold;">$token</code></p>
                </div>
                <p>초대 등록 API 호출 시 위의 초대 토큰을 사용하여 주시기 바랍니다.</p>
                <hr style="border: 0; border-top: 1px solid #e0e0e0; margin: 20px 0;" />
                <p style="font-size: 12px; color: #9ca3af; margin-bottom: 0;">본 메일은 Stream It! 시스템에서 자동으로 발송되었습니다.</p>
                <p style="font-size: 11px; color: #9ca3af; margin-top: 5px; margin-bottom: 0;">ⓒ 2026 Stream It! All rights reserved.</p>
            </div>
        """.trimIndent()

        sendEmail(to, subject, body, "Admin Invitation", "Role: $role, Token: $token")
    }

    fun sendApprovalNotification(to: String) {
        val subject = "[Stream It!] 관리자 계정 승인 완료 안내"
        val body = """
            <div style="font-family: sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                <h2 style="color: #10b981;">계정 승인 완료</h2>
                <p>안녕하세요. 귀하의 Stream It! 관리자 계정이 관리자에 의해 승인되었습니다.</p>
                <p>이제 대시보드 및 시스템에 정상적으로 로그인하여 서비스를 관리하실 수 있습니다.</p>
                <hr style="border: 0; border-top: 1px solid #e0e0e0; margin: 20px 0;" />
                <p style="font-size: 12px; color: #9ca3af; margin-bottom: 0;">본 메일은 Stream It! 시스템에서 자동으로 발송되었습니다.</p>
                <p style="font-size: 11px; color: #9ca3af; margin-top: 5px; margin-bottom: 0;">ⓒ 2026 Stream It! All rights reserved.</p>
            </div>
        """.trimIndent()

        sendEmail(to, subject, body, "Account Approved", "Your account has been approved.")
    }

    fun sendWithdrawalConfirmation(to: String) {
        val subject = "[Stream It!] 회원 탈퇴 완료 및 개인정보 처리 안내"
        val body = """
            <div style="font-family: sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                <h2 style="color: #ef4444;">회원 탈퇴 완료</h2>
                <p>안녕하세요. Stream It! 회원 탈퇴 처리가 완료되었습니다.</p>
                <p>귀하의 개인정보 및 감사 로그는 관련 법령과 약관에 따라 <strong>30일 동안 보관 후 완전히 영구 삭제</strong>됩니다. 보관 기간이 경과한 후 동일한 메일 주소로 재가입이 가능합니다.</p>
                <hr style="border: 0; border-top: 1px solid #e0e0e0; margin: 20px 0;" />
                <p style="font-size: 12px; color: #9ca3af; margin-bottom: 0;">본 메일은 Stream It! 시스템에서 자동으로 발송되었습니다.</p>
                <p style="font-size: 11px; color: #9ca3af; margin-top: 5px; margin-bottom: 0;">ⓒ 2026 Stream It! All rights reserved.</p>
            </div>
        """.trimIndent()

        sendEmail(to, subject, body, "Account Withdrawn", "Your account has been withdrawn.")
    }

    fun sendBreachNotification(to: String, customMessage: String?) {
        val subject = "[Stream It!] [긴급] 시스템 보안 유출 사고 경고 및 조치 요청"
        val messageText = customMessage ?: "잠재적인 보안 침해가 감지되었습니다. 즉시 비밀번호를 변경하고 계정 활동을 확인해 주십시오."
        val body = """
            <div style="font-family: sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 2px solid #ef4444; border-radius: 8px; background-color: #fef2f2;">
                <h2 style="color: #ef4444; margin-top: 0;">⚠️ 긴급 보안 유출 공지</h2>
                <p>안녕하세요. Stream It! 시스템 보안팀입니다.</p>
                <p style="color: #b91c1c; font-weight: bold;">$messageText</p>
                <p>계정 보호를 위해 즉시 비밀번호를 변경하시고 비정상적인 접근 활동이 있었는지 대시보드 감사 로그를 검토하시기 바랍니다.</p>
                <hr style="border: 0; border-top: 1px solid #fca5a5; margin: 20px 0;" />
                <p style="font-size: 12px; color: #9ca3af; margin-bottom: 0;">본 메일은 긴급 보안 통보용으로 자동 발송되었습니다.</p>
                <p style="font-size: 11px; color: #9ca3af; margin-top: 5px; margin-bottom: 0;">ⓒ 2026 Stream It! All rights reserved.</p>
            </div>
        """.trimIndent()

        sendEmail(to, subject, body, "SECURITY BREACH NOTIFICATION", messageText)
    }

    fun sendVerificationCode(to: String, code: String) {
        val subject = "[Stream It!] 이메일 인증 번호"
        val body = """
            <div style="font-family: sans-serif; max-width: 600px; margin: 0 auto; padding: 20px; border: 1px solid #e0e0e0; border-radius: 8px;">
                <h2 style="color: #6366f1; margin-top: 0;">이메일 인증</h2>
                <p>안녕하세요. Stream It! 서비스 가입을 위한 인증 코드 안내입니다.</p>
                <p>가입 화면에 아래의 6자리 인증 코드를 입력하여 주십시오.</p>
                <div style="background-color: #f3f4f6; padding: 15px; border-radius: 6px; text-align: center; margin: 20px 0;">
                    <span style="font-size: 32px; font-weight: bold; letter-spacing: 5px; color: #1e1b4b;">$code</span>
                </div>
                <p style="color: #ef4444; font-size: 14px;">* 본 인증 코드는 <strong>5분 동안만 유효</strong>합니다.</p>
                <hr style="border: 0; border-top: 1px solid #e0e0e0; margin: 20px 0;" />
                <p style="font-size: 12px; color: #9ca3af; margin-bottom: 0;">본 메일은 Stream It! 시스템에서 자동으로 발송되었습니다.</p>
                <p style="font-size: 11px; color: #9ca3af; margin-top: 5px; margin-bottom: 0;">ⓒ 2026 Stream It! All rights reserved.</p>
            </div>
        """.trimIndent()

        sendEmail(to, subject, body, "Email Verification Code", "Code: $code")
    }

    private fun sendEmail(to: String, subject: String, htmlBody: String, stubTitle: String, stubDetail: String) {
        if (mailSender != null && fromEmail.isNotBlank()) {
            try {
                val mimeMessage = mailSender.createMimeMessage()
                val helper = MimeMessageHelper(mimeMessage, true, "UTF-8")
                
                helper.setFrom(InternetAddress(fromEmail, "Stream It! Support"))
                helper.setTo(to)
                helper.setSubject(subject)
                helper.setText(htmlBody, true) 
                
                mailSender.send(mimeMessage)
                log.info("[EmailService] Successfully sent email to $to: $subject")
                return
            } catch (e: Exception) {
                log.error("[EmailService] Failed to send email to $to via SMTP: ${e.message}", e)
            }
        }
        
        log.info("""
            ┌─ [EMAIL STUB] $stubTitle (Fallback) ────────────────────────
            │  To:      $to
            │  Details: $stubDetail
            │  Message: $subject
            └────────────────────────────────────────────────────────────
        """.trimIndent())
    }
}
