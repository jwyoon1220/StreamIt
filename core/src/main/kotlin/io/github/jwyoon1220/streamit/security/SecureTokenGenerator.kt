package io.github.jwyoon1220.streamit.security

import java.security.SecureRandom
import java.util.Base64

/**
 * Cryptographically secure token generator.
 *
 * Uses SecureRandom (non-blocking, DRBG-backed) for high throughput.
 * SecureRandom.getInstanceStrong() blocks on /dev/random on Linux — avoid it here.
 */
object SecureTokenGenerator {

    private val rng = SecureRandom()
    private val encoder = Base64.getUrlEncoder().withoutPadding()

    /** URL-safe base64, default 32 bytes = 256 bits of entropy */
    fun token(bytes: Int = 32): String {
        val buf = ByteArray(bytes)
        rng.nextBytes(buf)
        return encoder.encodeToString(buf)
    }

    /** Lowercase hex string, default 32 bytes = 64 hex chars */
    fun hex(bytes: Int = 32): String {
        val buf = ByteArray(bytes)
        rng.nextBytes(buf)
        return buildString(bytes * 2) {
            for (b in buf) append("%02x".format(b))
        }
    }

    /** Random numeric OTP of given digit length */
    fun otp(digits: Int = 6): String {
        val bound = Math.pow(10.0, digits.toDouble()).toLong()
        return rng.nextLong(bound).toString().padStart(digits, '0')
    }
}
