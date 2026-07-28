package io.github.jwyoon1220.streamit.web.config

import io.github.jwyoon1220.streamit.security.RsaJwtProvider
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey

@Configuration
class RsaJwtConfig {

    private val log = LoggerFactory.getLogger(RsaJwtConfig::class.java)

    @Value("\${jwt.private-key:}")
    private lateinit var privateKeyPem: String

    @Value("\${jwt.public-key:}")
    private lateinit var publicKeyPem: String

    @Value("\${jwt.access-expiration-ms:900000}")
    private var accessExpirationMs: Long = 900_000L

    @Bean
    fun rsaJwtProvider(): RsaJwtProvider {
        val privateKey: RSAPrivateKey
        val publicKey: RSAPublicKey

        if (privateKeyPem.isBlank() || publicKeyPem.isBlank()) {
            log.warn("JWT_PRIVATE_KEY_PEM / JWT_PUBLIC_KEY_PEM not set — generating ephemeral RSA-2048 key pair. All tokens will be invalidated on restart!")
            val kp = RsaJwtProvider.generateKeyPair()
            privateKey = kp.private as RSAPrivateKey
            publicKey = kp.public as RSAPublicKey
        } else {
            val (priv, pub) = RsaJwtProvider.fromPem(privateKeyPem, publicKeyPem)
            privateKey = priv
            publicKey = pub
        }

        return RsaJwtProvider(privateKey, publicKey, accessExpirationMs)
    }
}
