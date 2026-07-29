package io.github.jwyoon1220.streamit.security

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * In-memory refresh token store with TTL eviction and RTR (Refresh Token Rotation) support.
 *
 * Tokens are stored as their SHA-256 hash — plaintext is never retained.
 * Revoked tokens are kept until expiry so reuse attempts are detectable.
 * On server restart all tokens are lost and users must re-authenticate.
 */
class TokenStore(cleanupIntervalSeconds: Long = 60) {

    data class Entry(
        val userId: String,
        val familyId: String,
        val expiresAt: Long,
        val revoked: Boolean = false,
        val ipAddress: String? = null,
        val userAgent: String? = null
    )

    private val store = ConcurrentHashMap<String, Entry>()

    init {
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "token-store-cleanup").also { it.isDaemon = true }
        }.scheduleAtFixedRate(
            ::evictExpired,
            cleanupIntervalSeconds,
            cleanupIntervalSeconds,
            TimeUnit.SECONDS
        )
    }

    fun put(
        tokenHash: String,
        userId: String,
        familyId: String,
        ttlMs: Long,
        ipAddress: String? = null,
        userAgent: String? = null
    ) {
        store[tokenHash] = Entry(
            userId = userId,
            familyId = familyId,
            expiresAt = System.currentTimeMillis() + ttlMs,
            ipAddress = ipAddress,
            userAgent = userAgent
        )
    }

    // Returns null if token is not found OR has expired. Revoked entries are returned as-is for reuse detection.
    fun find(tokenHash: String): Entry? {
        val entry = store[tokenHash] ?: return null
        if (System.currentTimeMillis() > entry.expiresAt) {
            store.remove(tokenHash)
            return null
        }
        return entry
    }

    fun revoke(tokenHash: String) {
        store.computeIfPresent(tokenHash) { _, entry -> entry.copy(revoked = true) }
    }

    // RTR reuse detection: revoke every token in the same family so all sessions are invalidated.
    fun revokeFamily(familyId: String) {
        store.replaceAll { _, entry ->
            if (entry.familyId == familyId) entry.copy(revoked = true) else entry
        }
    }

    // Revoke all tokens belonging to a user — used on account withdrawal to kill every active session.
    fun revokeAllForUser(userId: String) {
        store.replaceAll { _, entry ->
            if (entry.userId == userId) entry.copy(revoked = true) else entry
        }
    }

    private fun evictExpired() {
        val now = System.currentTimeMillis()
        store.entries.removeIf { it.value.expiresAt < now }
    }
}
