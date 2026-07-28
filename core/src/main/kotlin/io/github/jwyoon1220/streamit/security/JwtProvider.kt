package io.github.jwyoon1220.streamit.security

import io.jsonwebtoken.Claims
import io.jsonwebtoken.JwtParser
import io.jsonwebtoken.Jwts
import io.jsonwebtoken.security.Keys
import java.time.Instant
import java.util.Date
import javax.crypto.SecretKey

class JwtProvider(secret: String, private val expirationMs: Long) {

    private val key: SecretKey = run {
        val bytes = secret.toByteArray(Charsets.UTF_8)
        // HS256 requires minimum 256 bits (32 bytes)
        val padded = if (bytes.size < 32) bytes.copyOf(32) else bytes
        Keys.hmacShaKeyFor(padded)
    }

    private val parser: JwtParser = Jwts.parser().verifyWith(key).build()

    fun generate(subject: String, claims: Map<String, Any> = emptyMap()): String {
        val now = Instant.now()
        return Jwts.builder()
            .subject(subject)
            .claims(claims)
            .issuedAt(Date.from(now))
            .expiration(Date.from(now.plusMillis(expirationMs)))
            .signWith(key)
            .compact()
    }

    fun validate(token: String): Claims? = runCatching {
        parser.parseSignedClaims(token).payload
    }.getOrNull()

    fun subject(token: String): String? = validate(token)?.subject

    fun isExpired(token: String): Boolean {
        val claims = validate(token) ?: return true
        return claims.expiration.before(Date.from(Instant.now()))
    }
}
