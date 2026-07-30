package io.github.jwyoon1220.streamit.web.config

import io.github.jwyoon1220.streamit.security.AesGcmCipher
import io.github.jwyoon1220.streamit.security.HmacSigner
import io.github.jwyoon1220.streamit.security.IpBlocklist
import io.github.jwyoon1220.streamit.security.RateLimiter
import io.github.jwyoon1220.streamit.security.SecureTokenGenerator
import io.github.jwyoon1220.streamit.security.TokenStore
import org.slf4j.LoggerFactory
import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import java.security.SecureRandom
import java.util.Base64

@Configuration
class CryptoConfig {

    private val log = LoggerFactory.getLogger(CryptoConfig::class.java)

    @Value("\${crypto.data-encryption-key:}")
    private lateinit var dataEncryptionKey: String

    @Value("\${crypto.email-hmac-key:}")
    private lateinit var emailHmacKey: String

    @Bean
    fun aesGcmCipher(): AesGcmCipher {
        val keyBytes = if (dataEncryptionKey.isBlank()) {
            log.warn("DATA_ENCRYPTION_KEY not set — using ephemeral AES key. Encrypted data will be unreadable after restart!")
            ByteArray(32).also { SecureRandom().nextBytes(it) }
        } else {
            Base64.getDecoder().decode(dataEncryptionKey.trim())
        }
        return AesGcmCipher(keyBytes)
    }

    @Bean
    fun emailHmacSigner(): HmacSigner {
        val key = if (emailHmacKey.isBlank()) {
            log.warn("EMAIL_HMAC_KEY not set — using ephemeral HMAC key. Email lookups will fail after restart!")
            SecureTokenGenerator.hex(32)
        } else {
            emailHmacKey
        }
        return HmacSigner(key)
    }

    @Bean fun tokenStore(): TokenStore = TokenStore()

    // 10 login attempts per 10 seconds per IP; refills at 1 token/sec
    @Bean fun loginRateLimiter(): RateLimiter = RateLimiter(maxTokens = 10, refillRatePerSecond = 1)

    // 5 burst song requests per IP, refills 1/sec (prevents rapid spam)
    @Bean fun requestRateLimiter(): RateLimiter = RateLimiter(maxTokens = 5, refillRatePerSecond = 1)

    // 3 burst form submissions per IP, refills 1/sec
    @Bean fun formSubmitRateLimiter(): RateLimiter = RateLimiter(maxTokens = 3, refillRatePerSecond = 1)

    @Bean fun ipBlocklist(): IpBlocklist = IpBlocklist()
}
