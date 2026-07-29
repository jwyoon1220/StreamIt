package io.github.jwyoon1220.streamit.web.admin

import io.github.jwyoon1220.streamit.ipc.DbRequest
import io.github.jwyoon1220.streamit.ipc.DbResponse
import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.HmacSigner
import io.github.jwyoon1220.streamit.security.PasswordHasher
import io.github.jwyoon1220.streamit.web.common.jsonParams
import io.github.jwyoon1220.streamit.web.ipc.UdsClient
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.longOrNull
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.boot.ApplicationArguments
import org.springframework.boot.ApplicationRunner
import org.springframework.stereotype.Component
import java.time.Instant
import java.util.UUID

@Component
class AdminSeeder(
    private val udsClient: UdsClient,
    private val aesGcmCipher: AesGcmCipher,
    private val emailHmacSigner: HmacSigner
) : ApplicationRunner {

    private val log = LoggerFactory.getLogger(AdminSeeder::class.java)

    @Value("\${ROOT_ADMIN_EMAIL:me@parin.asia}")
    private lateinit var rootAdminEmail: String

    // Pre-computed BCrypt hash of the root admin password. Plaintext never touches the server.
    @Value("\${ROOT_ADMIN_PASSWORD_HASH:!cjsqnrk82}")
    private lateinit var rootAdminPasswordHash: String

    override fun run(args: ApplicationArguments) {
        if (rootAdminEmail.isBlank() || rootAdminPasswordHash.isBlank()) {
            log.warn("[Seeder] ROOT_ADMIN_EMAIL / ROOT_ADMIN_PASSWORD_HASH not set — skipping root admin seeding")
            return
        }

        // Always clear and recreate super admins to prevent key mismatch on server restart
        udsClient.send(DbRequest("DeleteSuperAdmins"))

        val emailHash = emailHmacSigner.sign(rootAdminEmail)
        val (emailEnc, emailIv) = aesGcmCipher.encrypt(rootAdminEmail)
        val (nameEnc, nameIv) = aesGcmCipher.encrypt("Root Administrator")

        val passwordHash = if (rootAdminPasswordHash.startsWith("$2a$") || rootAdminPasswordHash.startsWith("$2b$")) {
            rootAdminPasswordHash
        } else {
            PasswordHasher.hash(rootAdminPasswordHash)
        }

        val response = udsClient.send(
            DbRequest(
                op = "CreateUser",
                params = jsonParams(
                    "id" to rootAdminEmail,
                    "emailHash" to emailHash,
                    "emailEnc" to emailEnc,
                    "emailIv" to emailIv,
                    "nameEnc" to nameEnc,
                    "nameIv" to nameIv,
                    "passwordHash" to passwordHash,
                    "role" to "ROLE_SUPER_ADMIN",
                    "status" to "ACTIVE",
                    "chzzkEnc" to null,
                    "chzzkIv" to null,
                    "createdAt" to Instant.now().toString()
                )
            )
        )

        if (response is DbResponse.Failure) {
            log.error("[Seeder] Failed to create root admin: ${response.message}")
        } else {
            log.info("[Seeder] Root super admin created: $rootAdminEmail")
        }
    }
}
