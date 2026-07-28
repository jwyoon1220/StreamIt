package io.github.jwyoon1220.streamit.security

import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * Lock-free token bucket rate limiter.
 *
 * Each key gets an independent bucket. Tokens refill at [refillRatePerSecond] up to [maxTokens].
 * CAS loop guarantees no lost updates under high contention without locks.
 */
class RateLimiter(
    private val maxTokens: Long,
    private val refillRatePerSecond: Long,
    cleanupIntervalSeconds: Long = 300
) {

    data class Bucket(val tokens: Long, val lastRefillNs: Long)

    private val buckets = ConcurrentHashMap<String, AtomicReference<Bucket>>()

    init {
        Executors.newSingleThreadScheduledExecutor { r ->
            Thread(r, "rate-limiter-cleanup").also { it.isDaemon = true }
        }.scheduleAtFixedRate(
            ::evictStale,
            cleanupIntervalSeconds,
            cleanupIntervalSeconds,
            TimeUnit.SECONDS
        )
    }

    fun tryAcquire(key: String): Boolean {
        val ref = buckets.computeIfAbsent(key) {
            AtomicReference(Bucket(maxTokens, System.nanoTime()))
        }

        while (true) {
            val cur = ref.get()
            val now = System.nanoTime()
            val elapsedSec = (now - cur.lastRefillNs) / 1_000_000_000L
            val refilled = minOf(maxTokens, cur.tokens + elapsedSec * refillRatePerSecond)

            if (refilled < 1L) return false

            val next = Bucket(
                tokens = refilled - 1L,
                lastRefillNs = if (elapsedSec > 0L) now else cur.lastRefillNs
            )
            if (ref.compareAndSet(cur, next)) return true
        }
    }

    fun remaining(key: String): Long {
        val ref = buckets[key] ?: return maxTokens
        val cur = ref.get()
        val elapsed = (System.nanoTime() - cur.lastRefillNs) / 1_000_000_000L
        return minOf(maxTokens, cur.tokens + elapsed * refillRatePerSecond)
    }

    fun reset(key: String) = buckets.remove(key)

    // Remove buckets that have been full for more than 10 minutes (idle keys)
    private fun evictStale() {
        val staleNs = System.nanoTime() - TimeUnit.MINUTES.toNanos(10)
        buckets.entries.removeIf { (_, ref) ->
            val b = ref.get()
            b.tokens >= maxTokens && b.lastRefillNs < staleNs
        }
    }
}
