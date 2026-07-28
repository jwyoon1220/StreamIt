package io.github.jwyoon1220.streamit.security

import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.SecretKeySpec

class AesGcmCipher(keyBytes: ByteArray) {

    init {
        require(keyBytes.size == 32) { "AES-256 requires exactly 32-byte key, got ${keyBytes.size}" }
    }

    private val secretKey = SecretKeySpec(keyBytes, "AES")
    private val random = SecureRandom()

    data class EncryptedData(val ciphertext: String, val iv: String)

    fun encrypt(plaintext: String): EncryptedData {
        val iv = ByteArray(IV_BYTES).also { random.nextBytes(it) }
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
        val encrypted = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        return EncryptedData(
            ciphertext = ENCODER.encodeToString(encrypted),
            iv = ENCODER.encodeToString(iv)
        )
    }

    fun decrypt(data: EncryptedData): String {
        val iv = DECODER.decode(data.iv)
        val ciphertext = DECODER.decode(data.ciphertext)
        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(TAG_BITS, iv))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    companion object {
        private const val ALGORITHM = "AES/GCM/NoPadding"
        private const val TAG_BITS = 128
        private const val IV_BYTES = 12
        private val ENCODER: Base64.Encoder = Base64.getUrlEncoder().withoutPadding()
        private val DECODER: Base64.Decoder = Base64.getUrlDecoder()

        fun fromBase64(base64Key: String): AesGcmCipher =
            AesGcmCipher(Base64.getDecoder().decode(base64Key.trim()))
    }
}
