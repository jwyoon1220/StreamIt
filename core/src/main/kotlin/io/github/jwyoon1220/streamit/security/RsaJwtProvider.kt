package io.github.jwyoon1220.streamit.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtParser
import io.jsonwebtoken.Jwts
import java.security.KeyFactory
import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.interfaces.RSAPrivateKey
import java.security.interfaces.RSAPublicKey
import java.security.spec.PKCS8EncodedKeySpec
import java.security.spec.X509EncodedKeySpec
import java.time.Instant
import java.util.Base64
import java.util.Date

class RsaJwtProvider(
    private val privateKey: RSAPrivateKey,
    private val publicKey: RSAPublicKey,
    private val accessExpirationMs: Long
) {
    private val parser: JwtParser = Jwts.parser().verifyWith(publicKey).build()

    fun generateAccessToken(subject: String, claims: Map<String, Any> = emptyMap()): String {
        val now = Instant.now()
        val builder = Jwts.builder()
            .subject(subject)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(accessExpirationMs)))
        claims.forEach { (k, v) -> builder.claim(k, v) }
        return builder.signWith(privateKey, Jwts.SIG.RS256).compact()
    }

    fun validateAccessToken(token: String): Claims? = runCatching {
        parser.parseSignedClaims(token).payload
    }.getOrNull()

    fun subject(token: String): String? = validateAccessToken(token)?.subject

    companion object {
        fun generateKeyPair(): KeyPair {
            val kpg = KeyPairGenerator.getInstance("RSA")
            kpg.initialize(2048)
            return kpg.generateKeyPair()
        }

        // Parses PKCS#8 private key + X.509 public key from PEM strings.
        // Generate with: openssl genpkey -algorithm RSA -pkeyopt rsa_keygen_bits:2048 | openssl pkcs8 -topk8 -nocrypt
        fun fromPem(privatePem: String, publicPem: String): Pair<RSAPrivateKey, RSAPublicKey> {
            val kf = KeyFactory.getInstance("RSA")
            val privateKey = kf.generatePrivate(PKCS8EncodedKeySpec(decodePem(privatePem))) as RSAPrivateKey
            val publicKey = kf.generatePublic(X509EncodedKeySpec(decodePem(publicPem))) as RSAPublicKey
            return privateKey to publicKey
        }

        private fun decodePem(pem: String): ByteArray {
            val stripped = pem
                .replace(Regex("-----BEGIN.*?-----"), "")
                .replace(Regex("-----END.*?-----"), "")
                .replace(Regex("\\s"), "")
            return Base64.getDecoder().decode(stripped)
        }
    }
}
