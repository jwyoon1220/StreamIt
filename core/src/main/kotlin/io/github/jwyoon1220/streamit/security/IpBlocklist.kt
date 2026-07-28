package io.github.jwyoon1220.streamit.security

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger

/**
 * Thread-safe IP blocklist with TTL-based expiry and auto-ban on repeated violations.
 *
 * isBlocked() is O(1) — single ConcurrentHashMap lookup, no locking.
 */
class IpBlocklist(
    private val defaultBlockDurationMs: Long = 3_600_000L,
    private val autoBanThreshold: Int = 10,
    cleanupIntervalSeconds: Long = 60
) {

    private data class Entry(val expiresAt: Long)

    private val blocked = ConcurrentHashMap<String, Entry>()
    private val violations = ConcurrentHashMap<String, AtomicInteger>()

    init {
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "ip-blocklist-cleanup").also { it.isDaemon = true }
        }.scheduleAtFixedRate(
            ::evictExpired,
            cleanupIntervalSeconds,
            cleanupIntervalSeconds,
            TimeUnit.SECONDS
        )
    }

    fun isBlocked(ip: String): Boolean {
        val entry = blocked[ip] ?: return false
        if (System.currentTimeMillis() > entry.expiresAt) {
            blocked.remove(ip)
            return false
        }
        return true
    }

    fun block(ip: String, durationMs: Long = defaultBlockDurationMs) {
        blocked[ip] = Entry(System.currentTimeMillis() + durationMs)
    }

    fun unblock(ip: String) {
        blocked.remove(ip)
        violations.remove(ip)
    }

    /** Record a violation; auto-bans when threshold is exceeded. Returns true if auto-banned. */
    fun recordViolation(ip: String): Boolean {
        val count = violations.computeIfAbsent(ip) { AtomicInteger(0) }.incrementAndGet()
        if (count >= autoBanThreshold) {
            block(ip)
            violations.remove(ip)
            return true
        }
        return false
    }

    fun violationCount(ip: String): Int = violations[ip]?.get() ?: 0

    private fun evictExpired() {
        val now = System.currentTimeMillis()
        blocked.entries.removeIf { it.value.expiresAt < now }
    }
}
