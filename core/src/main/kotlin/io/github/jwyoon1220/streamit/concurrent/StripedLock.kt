package io.github.jwyoon1220.streamit.concurrent

import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

/**
 * Striped locking — reduces lock contention by spreading keys across [stripes] independent locks.
 *
 * Instead of one global lock (100% contention) or per-key locks (unbounded memory),
 * StripedLock hashes keys into a fixed pool. With 64 stripes, probability of two
 * random keys colliding is ~1/64 — good throughput at fixed memory cost.
 *
 * Uses ReentrantLock (not synchronized) so virtual threads don't pin to carrier threads.
 * Stripe count is rounded up to the nearest power of two for bitmask indexing.
 *
 * Usage:
 *   val locks = StripedLock()
 *   locks.withLock(userId) { /* critical section */ }
 */
class StripedLock(stripes: Int = 64) {

    private val locks: Array<ReentrantLock>

    init {
        val size = nextPowerOfTwo(stripes.coerceAtLeast(2))
        locks = Array(size) { ReentrantLock() }
    }

    private val mask = locks.size - 1

    fun lockFor(key: Any): ReentrantLock = locks[spread(key.hashCode()) and mask]

    inline fun <T> withLock(key: Any, block: () -> T): T = lockFor(key).withLock(block)

    fun tryLock(key: Any): Boolean = lockFor(key).tryLock()

    fun unlock(key: Any) = lockFor(key).unlock()

    // Wang/Jenkins hash to reduce clustering from poor hashCode() implementations
    private fun spread(h: Int): Int {
        var x = h xor (h ushr 16)
        x *= -0x7ee3779b
        x = x xor (x ushr 13)
        x *= -0x3923cccd  // 0xc2b2ae35
        return x xor (x ushr 16)
    }

    private fun nextPowerOfTwo(n: Int): Int {
        var v = n - 1
        v = v or (v ushr 1)
        v = v or (v ushr 2)
        v = v or (v ushr 4)
        v = v or (v ushr 8)
        v = v or (v ushr 16)
        return v + 1
    }
}
