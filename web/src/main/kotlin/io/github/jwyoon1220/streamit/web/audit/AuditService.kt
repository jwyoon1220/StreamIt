package io.github.jwyoon1220.streamit.web.audit

import io.github.jwyoon1220.streamit.concurrent.VirtualThreadPool
import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import io.github.jwyoon1220.streamit.web.common.jsonParams
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

@Component
class AuditService(private val udsClient: UdsClient) {

    private val log = LoggerFactory.getLogger(AuditService::class.java)

    fun log(
        eventType: String,
        userId: String? = null,
        performingAdminId: String? = null,
        ip: String? = null,
        userAgent: String? = null,
        details: Map<String, String> = emptyMap()
    ) {
        VirtualThreadPool.io.submit {
            runCatching {
                udsClient.send(
                    DbRequest(
                        op = "CreateAuditLog",
                        params = jsonParams(
                            "id" to UUID.randomUUID().toString(),
                            "eventType" to eventType,
                            "userId" to userId,
                            "performingAdminId" to performingAdminId,
                            "ipAddress" to ip,
                            "userAgent" to userAgent,
                            "createdAt" to Instant.now().toString(),
                            "details" to if (details.isEmpty()) null
                                         else details.entries.joinToString(",") { "\"${it.key}\":\"${it.value}\"" }
                                              .let { "{$it}" }
                        )
                    )
                )
            }.onFailure { log.error("[Audit] Failed to write audit log for event=$eventType: ${it.message}") }
        }
    }
}
