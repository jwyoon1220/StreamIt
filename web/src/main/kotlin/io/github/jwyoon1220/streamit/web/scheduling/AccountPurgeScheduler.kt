package io.github.jwyoon1220.streamit.web.scheduling

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonElement
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Instant

@Component
class AccountPurgeScheduler(private val udsClient: UdsClient) {

    private val log = LoggerFactory.getLogger(AccountPurgeScheduler::class.java)

    // Runs daily at 03:00 AM server time.
    @Scheduled(cron = "0 0 3 * * *")
    fun purgeExpiredWithdrawnAccounts() {
        val cutoff = Instant.now().minusSeconds(RETENTION_SECONDS).toString()
        val expired = queryRows("FindWithdrawnExpired", "withdrawnBefore" to cutoff)

        if (expired.isEmpty()) return

        var deleted = 0
        for (row in expired) {
            val id = row.getString("id")
            try {
                execute("DeleteUser", "id" to id)
                deleted++
            } catch (e: Exception) {
                log.error("[Purge] Failed to delete expired withdrawn account id=$id: ${e.message}")
            }
        }

        log.info("[Purge] Deleted $deleted expired withdrawn account(s) (cutoff=$cutoff)")
    }

    private fun queryRows(op: String, vararg params: Pair<String, Any?>): List<Map<String, JsonElement>> {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        return when (response) {
            is DbResponse.Rows -> response.rows
            is DbResponse.Failure -> { log.error("[Purge] DB error on $op: ${response.message}"); emptyList() }
            else -> emptyList()
        }
    }

    private fun execute(op: String, vararg params: Pair<String, Any?>) {
        val response = udsClient.send(DbRequest(op, jsonParams(*params)))
        if (response is DbResponse.Failure) throw RuntimeException(response.message)
    }

    companion object {
        private const val RETENTION_SECONDS = 30L * 24 * 3600  // 30 days
    }
}
