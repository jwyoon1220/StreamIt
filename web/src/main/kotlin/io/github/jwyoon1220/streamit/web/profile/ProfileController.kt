package io.github.jwyoon1220.streamit.web.profile

import io.github.jwyoon1220.streamit.web.auth.dto.SessionInfo
import io.github.jwyoon1220.streamit.web.common.ApiResponse
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import io.github.jwyoon1220.streamit.web.profile.dto.BecomeStreamerRequest
import io.github.jwyoon1220.streamit.web.security.StreamItUserDetails
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import jakarta.validation.Valid
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/profile")
class ProfileController(private val profileService: ProfileService) {

    @PostMapping("/become-streamer")
    fun becomeStreamer(
        @RequestBody @Valid request: BecomeStreamerRequest,
        @AuthenticationPrincipal principal: StreamItUserDetails,
        httpRequest: HttpServletRequest,
        httpResponse: HttpServletResponse
    ): ResponseEntity<ApiResponse<SessionInfo>> {
        val clientIp = extractClientIp(httpRequest)
        val userAgent = httpRequest.getHeader("User-Agent")

        val tokenResponse = profileService.becomeStreamer(
            principal.userId, request.chzzkChannelUrl, clientIp, userAgent
        )

        httpResponse.addHeader("Set-Cookie", "accessToken=${tokenResponse.accessToken}; Path=/; Max-Age=900; HttpOnly; Secure; SameSite=Strict")
        httpResponse.addHeader("Set-Cookie", "refreshToken=${tokenResponse.refreshToken}; Path=/; Max-Age=604800; HttpOnly; Secure; SameSite=Strict")

        return ResponseEntity.ok(ApiResponse.ok(
            SessionInfo(tokenResponse.userId, tokenResponse.role, expiresIn = tokenResponse.expiresIn)
        ))
    }
}
