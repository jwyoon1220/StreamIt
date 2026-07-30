package io.github.jwyoon1220.streamit.web.security

import io.github.jwyoon1220.streamit.security.RsaJwtProvider
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import io.github.jwyoon1220.streamit.web.logging.AccessAuditFilter
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.core.context.SecurityContextHolder
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter

@Component
class JwtAuthFilter(private val rsaJwtProvider: RsaJwtProvider) : OncePerRequestFilter() {

    override fun doFilterInternal(
        request: HttpServletRequest,
        response: HttpServletResponse,
        filterChain: FilterChain
    ) {
        val token = extractToken(request)
        if (token != null) {
            val claims = rsaJwtProvider.validateAccessToken(token)
            if (claims != null) {
                val userId = claims.subject
                val role = claims["role"] as? String ?: ""

                // For admin roles, enforce IP binding
                if (role in ADMIN_ROLES) {
                    val tokenIp = claims["ip"] as? String
                    if (tokenIp != null && tokenIp != extractClientIp(request)) {
                        // IP mismatch: skip setting auth, let Spring Security rules decide
                        // permitAll paths (static files, public pages) still pass through
                        filterChain.doFilter(request, response)
                        return
                    }
                }

                val userDetails = StreamItUserDetails(userId, role)
                val auth = UsernamePasswordAuthenticationToken(userDetails, null, userDetails.authorities)
                SecurityContextHolder.getContext().authentication = auth
                // expose userId for AccessAuditFilter (SecurityContext is cleared before our filter reads it)
                request.setAttribute(AccessAuditFilter.ATTR_USER_ID, userId)
            }
        }
        filterChain.doFilter(request, response)
    }

    private fun extractToken(request: HttpServletRequest): String? {
        // Try Cookie first
        val cookies = request.cookies
        if (cookies != null) {
            val cookieToken = cookies.find { it.name == "accessToken" }?.value
            if (cookieToken != null) return cookieToken
        }
        // Fallback to Header
        val header = request.getHeader("Authorization") ?: return null
        if (!header.startsWith("Bearer ")) return null
        return header.removePrefix("Bearer ").trim()
    }

    companion object {
        private val ADMIN_ROLES = setOf("ROLE_ADMIN", "ROLE_SUPER_ADMIN")
    }
}
