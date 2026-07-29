package io.github.jwyoon1220.streamit.web.logging

import com.fasterxml.jackson.databind.ObjectMapper
import io.github.jwyoon1220.streamit.web.common.extractClientIp
import jakarta.servlet.FilterChain
import jakarta.servlet.http.HttpServletRequest
import jakarta.servlet.http.HttpServletResponse
import org.slf4j.LoggerFactory
import org.springframework.core.annotation.Order
import org.springframework.stereotype.Component
import org.springframework.web.filter.OncePerRequestFilter
import org.springframework.web.util.ContentCachingRequestWrapper
import org.springframework.web.util.ContentCachingResponseWrapper
import java.time.Instant
import java.util.UUID

// Runs before Spring Security (-100) to wrap the full request/response lifecycle.
@Component
@Order(-200)
class AccessAuditFilter : OncePerRequestFilter() {

    private val auditLog = LoggerFactory.getLogger("AUDIT")
    private val mapper = ObjectMapper()

    override fun doFilterInternal(req: HttpServletRequest, res: HttpServletResponse, chain: FilterChain) {
        val startMs = System.currentTimeMillis()
        val requestId = UUID.randomUUID().toString().replace("-", "").take(16)
        res.setHeader("X-Request-Id", requestId)

        val wrappedReq = ContentCachingRequestWrapper(req, REQUEST_BODY_CACHE_LIMIT)

        // Skip response buffering for clients that only accept binary content to prevent OOM on large payloads.
        val accept = req.getHeader("Accept") ?: ""
        val shouldBufferResponse = accept.isEmpty() || accept.contains("json") ||
            accept.contains("text") || accept.contains("*/*")

        if (!shouldBufferResponse) {
            try {
                chain.doFilter(wrappedReq, res)
            } finally {
                try {
                    recordUnbuffered(wrappedReq, res, requestId, System.currentTimeMillis() - startMs)
                } catch (_: Exception) { }
            }
            return
        }

        val wrappedRes = ContentCachingResponseWrapper(res)
        try {
            chain.doFilter(wrappedReq, wrappedRes)
        } finally {
            try {
                record(wrappedReq, wrappedRes, requestId, System.currentTimeMillis() - startMs)
            } catch (_: Exception) {
                // audit failure must never affect the main flow
            }
            wrappedRes.copyBodyToResponse()
        }
    }

    private fun record(
        req: ContentCachingRequestWrapper,
        res: ContentCachingResponseWrapper,
        requestId: String,
        durationMs: Long
    ) {
        val userId = req.getAttribute(ATTR_USER_ID) as? String

        val entry = linkedMapOf(
            "timestamp"      to Instant.now().toString(),
            "requestId"      to requestId,
            "method"         to req.method,
            "path"           to req.requestURI,
            "query"          to (req.queryString ?: ""),
            "clientIp"       to extractClientIp(req),
            "userAgent"      to (req.getHeader("User-Agent") ?: ""),
            "userId"         to userId,
            "requestBody"    to readBody(req.contentAsByteArray, req.contentType).let(::maskSensitive),
            "responseStatus" to res.status,
            "responseBody"   to readBody(res.contentAsByteArray, res.contentType).let(::maskSensitive),
            "durationMs"     to durationMs
        )

        auditLog.info(mapper.writeValueAsString(entry))
    }

    private fun recordUnbuffered(
        req: ContentCachingRequestWrapper,
        res: HttpServletResponse,
        requestId: String,
        durationMs: Long
    ) {
        val userId = req.getAttribute(ATTR_USER_ID) as? String
        val entry = linkedMapOf(
            "timestamp"      to Instant.now().toString(),
            "requestId"      to requestId,
            "method"         to req.method,
            "path"           to req.requestURI,
            "query"          to (req.queryString ?: ""),
            "clientIp"       to extractClientIp(req),
            "userAgent"      to (req.getHeader("User-Agent") ?: ""),
            "userId"         to userId,
            "requestBody"    to readBody(req.contentAsByteArray, req.contentType).let(::maskSensitive),
            "responseStatus" to res.status,
            "responseBody"   to "[not buffered]",
            "durationMs"     to durationMs
        )
        auditLog.info(mapper.writeValueAsString(entry))
    }

    private fun readBody(bytes: ByteArray, contentType: String?): String {
        if (bytes.isEmpty()) return ""
        val ct = contentType?.lowercase() ?: ""
        return if (ct.contains("json") || ct.startsWith("text/")) {
            String(bytes, Charsets.UTF_8).take(BODY_LOG_LIMIT)
        } else {
            "[binary: ${bytes.size} bytes]"
        }
    }

    companion object {
        // JwtAuthFilter writes the authenticated userId here so we can read it after chain.doFilter()
        const val ATTR_USER_ID = "audit.userId"

        private const val BODY_LOG_LIMIT = 4096
        private const val REQUEST_BODY_CACHE_LIMIT = 4096

        private val SENSITIVE_FIELDS = listOf(
            "password", "refreshToken", "accessToken", "invitationToken", "token"
        )
        private val MASK_PATTERNS = SENSITIVE_FIELDS.map { field ->
            Regex(""""${Regex.escape(field)}"\s*:\s*"[^"]*"""") to """"$field":"***""""
        }

        fun maskSensitive(json: String): String {
            var result = json
            for ((pattern, replacement) in MASK_PATTERNS) {
                result = pattern.replace(result, replacement)
            }
            return result
        }
    }
}
