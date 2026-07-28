package io.github.jwyoon1220.streamit.concurrent

import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import java.util.concurrent.ForkJoinPool
import java.util.concurrent.TimeUnit

/**
 * Dual-pool executor strategy for Java 21 virtual threads.
 *
 * [io]  → virtual threads, unbounded. For I/O-bound work (HTTP, DB, file, WebSocket).
 *         Virtual threads park instead of blocking carrier threads, so unbounded is safe.
 *
 * [cpu] → platform threads, fixed at processor count. For CPU-bound work (encoding,
 *         hashing, compression). Virtual threads that hit synchronized blocks pin to
 *         carrier threads, negating the benefit — use platform threads for CPU work.
 *
 * [forkJoin] → common ForkJoinPool. For parallel streams and recursive tasks.
 */
object VirtualThreadPool {

    val io: ExecutorService = Executors.newVirtualThreadPerTaskExecutor()

    val cpu: ExecutorService = Executors.newFixedThreadPool(
        Runtime.getRuntime().availableProcessors(),
        Thread.ofPlatform()
            .name("cpu-worker-", 0)
            .daemon(true)
            .factory()
    )

    val forkJoin: ForkJoinPool = ForkJoinPool.commonPool()

    fun shutdown(awaitSeconds: Long = 10) {
        io.shutdown()
        cpu.shutdown()
        io.awaitTermination(awaitSeconds, TimeUnit.SECONDS)
        cpu.awaitTermination(awaitSeconds, TimeUnit.SECONDS)
    }
}
