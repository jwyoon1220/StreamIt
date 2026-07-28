package io.github.jwyoon1220.streamit.web.auth

import io.github.jwyoon1220.streamit.security.IpBlocklist
import io.github.jwyoon1220.streamit.security.RateLimiter
import io.github.jwyoon1220.streamit.web.auth.dto.LoginRequest
import io.github.jwyoon1220.streamit.web.auth.dto.RefreshRequest
import io.github.jwyoon1220.streamit.web.auth.dto.SignupRequest
import io.github.jwyoon1220.streamit.web.auth.dto.TokenResponse
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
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
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<TokenResponse>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")

        if (ipBlocklist.isBlocked(clientIp)) throw AppException.TooManyRequests("IP temporarily blocked")
        if (!loginRateLimiter.tryAcquire(clientIp)) {
            ipBlocklist.recordViolation(clientIp)
            throw AppException.TooManyRequests()
        }

        val tokenResponse = authService.login(request, clientIp, userAgent)
        return ResponseEntity.ok(ApiResponse.ok(tokenResponse))
    }

    @PostMapping("/refresh")
    fun refresh(
        @RequestBody @Valid request: RefreshRequest,
        httpRequest: HttpServletRequest
    ): ResponseEntity<ApiResponse<TokenResponse>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")
        return ResponseEntity.ok(ApiResponse.ok(authService.refresh(request, clientIp, userAgent)))
    }

    @PostMapping("/logout")
    fun logout(@RequestBody @Valid request: RefreshRequest): ResponseEntity<ApiResponse<Unit>> {
        authService.logout(request)
        return ResponseEntity.ok(ApiResponse.ok())
    }
}
