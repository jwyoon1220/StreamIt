package io.github.jwyoon1220.streamit.web.auth

import io.github.jwyoon1220.streamit.security.IpBlocklist
import io.github.jwyoon1220.streamit.security.RateLimiter
import io.github.jwyoon1220.streamit.web.auth.dto.EmailVerificationRequest
import io.github.jwyoon1220.streamit.web.auth.dto.LoginRequest
import io.github.jwyoon1220.streamit.web.auth.dto.RefreshRequest
import io.github.jwyoon1220.streamit.web.auth.dto.SessionInfo
import io.github.jwyoon1220.streamit.web.auth.dto.SignupRequest
import io.github.jwyoon1220.streamit.web.auth.dto.WithdrawRequest
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import io.github.jwyoon1220.streamit.web.security.StreamItUserDetails
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/auth")
class AuthController(
    private val authService: AuthService,
    private val loginRateLimiter: RateLimiter,
    private val ipBlocklist: IpBlocklist
) {
    @PostMapping("/verify-email/request")
    fun requestVerification(
        @RequestBody @Valid request: EmailVerificationRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<Unit>> {
        val clientIp = extractClientIp(httpRequest)
        if (!loginRateLimiter.tryAcquire("otp-req:$clientIp"))
            throw AppException.TooManyRequests()
        authService.requestEmailVerification(request.email)
        return ResponseEntity.ok(ApiResponse.ok())
    }

    @PostMapping("/signup")
    fun signup(
        @RequestBody @Valid request: SignupRequest
    ): ResponseEntity<ApiResponse<Unit>> {
        authService.signup(request)
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.ok())
    }

    @PostMapping("/login")
    fun login(
        @RequestBody @Valid request: LoginRequest,
        httpRequest: HttpServletRequest,
        httpResponse: jakarta.servlet.http.HttpServletResponse
    ): ResponseEntity<ApiResponse<SessionInfo>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")

        if (ipBlocklist.isBlocked(clientIp)) throw AppException.TooManyRequests("IP temporarily blocked")
        if (!loginRateLimiter.tryAcquire(clientIp)) {
            ipBlocklist.recordViolation(clientIp)
            throw AppException.TooManyRequests()
        }

        val tokenResponse = authService.login(request, clientIp, userAgent)

        httpResponse.addHeader("Set-Cookie", "accessToken=${tokenResponse.accessToken}; Path=/; Max-Age=900; HttpOnly; Secure; SameSite=Strict")
        httpResponse.addHeader("Set-Cookie", "refreshToken=${tokenResponse.refreshToken}; Path=/; Max-Age=604800; HttpOnly; Secure; SameSite=Strict")

        return ResponseEntity.ok(ApiResponse.ok(SessionInfo(tokenResponse.userId, tokenResponse.role, expiresIn = tokenResponse.expiresIn, chzzkChannelId = tokenResponse.chzzkChannelId)))
    }

    @PostMapping("/refresh")
    fun refresh(
        @RequestBody(required = false) request: RefreshRequest?,
        httpRequest: HttpServletRequest,
        httpResponse: jakarta.servlet.http.HttpServletResponse
    ): ResponseEntity<ApiResponse<SessionInfo>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")

        val refreshToken = httpRequest.cookies?.find { it.name == "refreshToken" }?.value
            ?: request?.refreshToken
            ?: throw AppException.Unauthorized("Missing refresh token")

        val tokenResponse = authService.refresh(RefreshRequest(refreshToken), clientIp, userAgent)

        httpResponse.addHeader("Set-Cookie", "accessToken=${tokenResponse.accessToken}; Path=/; Max-Age=900; HttpOnly; Secure; SameSite=Strict")
        httpResponse.addHeader("Set-Cookie", "refreshToken=${tokenResponse.refreshToken}; Path=/; Max-Age=604800; HttpOnly; Secure; SameSite=Strict")

        return ResponseEntity.ok(ApiResponse.ok(SessionInfo(tokenResponse.userId, tokenResponse.role, expiresIn = tokenResponse.expiresIn)))
    }

    @PostMapping("/logout")
    fun logout(
        @RequestBody(required = false) request: RefreshRequest?,
        httpRequest: HttpServletRequest,
        httpResponse: jakarta.servlet.http.HttpServletResponse
    ): ResponseEntity<ApiResponse<Unit>> {
        val refreshToken = httpRequest.cookies?.find { it.name == "refreshToken" }?.value
            ?: request?.refreshToken

        if (refreshToken != null) {
            authService.logout(RefreshRequest(refreshToken))
        }

        // Clear HTTP-Only cookies by setting Max-Age=0
        httpResponse.addHeader("Set-Cookie", "accessToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict")
        httpResponse.addHeader("Set-Cookie", "refreshToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict")

        return ResponseEntity.ok(ApiResponse.ok())
    }

    @DeleteMapping("/me")
    fun withdraw(
        @RequestBody @Valid request: WithdrawRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails,
        httpRequest: HttpServletRequest,
        httpResponse: jakarta.servlet.http.HttpServletResponse
    ): ResponseEntity<ApiResponse<Unit>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")
        authService.withdraw(principal.userId, request, clientIp, userAgent)

        // Clear cookies on withdrawal
        httpResponse.addHeader("Set-Cookie", "accessToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict")
        httpResponse.addHeader("Set-Cookie", "refreshToken=; Path=/; Max-Age=0; HttpOnly; Secure; SameSite=Strict")

        return ResponseEntity.ok(ApiResponse.ok())
    }
}
