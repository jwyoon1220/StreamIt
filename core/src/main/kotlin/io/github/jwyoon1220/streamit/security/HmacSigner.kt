package io.github.jwyoon1220.streamit.security

import java.util.Base64
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

/**
 * HMAC-SHA256 signer for internal API call signing / webhook verification.
 *
 * Thread-safe: creates a new Mac instance per call to avoid contention
 * (Mac is not thread-safe; ThreadLocal causes pinning issues on virtual threads).
 * Mac.getInstance() is ~100ns — negligible compared to network I/O.
 *
 * verify() uses constant-time XOR comparison to prevent timing attacks.
 */
class HmacSigner(secret: String) {

    private val keySpec = SecretKeySpec(secret.toByteArray(Charsets.UTF_8), ALGORITHM)

    fun sign(data: String): String {
        val mac = Mac.getInstance(ALGORITHM)
        mac.init(keySpec)
        return ENCODER.encodeToString(mac.doFinal(data.toByteArray(Charsets.UTF_8)))
    }

    fun verify(data: String, signature: String): Boolean {
        val expected = sign(data).toByteArray(Charsets.UTF_8)
        val actual = signature.toByteArray(Charsets.UTF_8)
        if (expected.size != actual.size) return false
        var diff = 0
        for (i in expected.indices) diff = diff or (expected[i].toInt() xor actual[i].toInt())
        return diff == 0
    }

    companion object {
        private const val ALGORITHM = "HmacSHA256"
        private val ENCODER: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
    }
}
