package io.github.jwyoon1220.streamit.web.profile

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.RsaJwtProvider
import io.github.jwyoon1220.streamit.security.SecureTokenGenerator
import io.github.jwyoon1220.streamit.security.TokenStore
import io.github.jwyoon1220.streamit.web.audit.AuditService
import io.github.jwyoon1220.streamit.web.auth.dto.TokenResponse
import io.github.jwyoon1220.streamit.web.common.AppException
import io.github.jwyoon1220.streamit.web.common.getString
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.common.sha256Hex
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonElement
import org.springframework.beans.factory.annotation.Value
import org.springframework.stereotype.Service
import java.time.Instant
import java.util.UUID

@Service
class ProfileService(
    private val udsClient: UdsClient,
    private val rsaJwtProvider: RsaJwtProvider,
    private val aesGcmCipher: AesGcmCipher,
    private val tokenStore: TokenStore,
    private val auditService: AuditService
) {
    @Value("\${jwt.access-expiration-ms:900000}")
    private var accessExpirationMs: Long = 900_000L

    @Value("\${jwt.refresh-expiration-ms:604800000}")
    private var refreshExpirationMs: Long = 604_800_000L

    fun becomeStreamer(
        userId: String,
        chzzkChannelUrl: String,
        clientIp: String?,
        userAgent: String?
    ): TokenResponse {
        val chzzkChannelId = chzzkChannelUrl.removePrefix("https://chzzk.naver.com/")

        val existing = queryRows("FindUserByChzzkChannelId", "chzzkChannelId" to chzzkChannelId)
        if (existing.isNotEmpty() && existing.first().getString("id") != userId) {
            throw AppException.Conflict("이미 다른 계정에 등록된 치지직 채널입니다")
        }

        val (chzzkEnc, chzzkIv) = aesGcmCipher.encrypt(chzzkChannelUrl)
        execute("SetChzzkChannelId",
            "chzzkChannelId" to chzzkChannelId,
            "chzzkEnc" to chzzkEnc,
            "chzzkIv" to chzzkIv,
            "id" to userId
        )
        execute("UpdateUserRole", "role" to "ROLE_STREAMER", "id" to userId)

        tokenStore.revokeAllForUser(userId)

        val claims = mapOf<String, Any>("role" to "ROLE_STREAMER")
        val accessToken = rsaJwtProvider.generateAccessToken(userId, claims)
        val refreshToken = SecureTokenGenerator.hex(32)
        val tokenHash = sha256Hex(refreshToken)
        tokenStore.put(tokenHash, userId, UUID.randomUUID().toString(), refreshExpirationMs, clientIp, userAgent)

        auditService.log("BECOME_STREAMER", userId = userId, ip = clientIp)
        return TokenResponse(accessToken, refreshToken, expiresIn = accessExpirationMs / 1000, userId = userId, role = "ROLE_STREAMER")
    }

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
}
