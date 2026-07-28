package io.github.jwyoon1220.streamit.concurrent

import org.jctools.queues.MpmcArrayQueue
import org.jctools.queues.MpscArrayQueue
import org.jctools.queues.MpscUnboundedArrayQueue
import org.jctools.queues.SpscArrayQueue

/**
 * Factory for JCTools lock-free queues. Pick the narrowest producer/consumer model
 * that fits — tighter model = fewer CAS operations = higher throughput.
 *
 *  SPSC → 1 producer, 1 consumer   (fastest — single CAS, cache-line aligned)
 *  MPSC → N producers, 1 consumer  (best for fan-in pipelines, event loops)
 *  MPMC → N producers, N consumers (most flexible, highest overhead)
 *
 * All queues are array-backed and cache-line padded to eliminate false sharing.
 * Capacity must be a power of two (JCTools rounds up automatically).
 */
object LockFreeQueues {

    /** Fastest. Single producer → single consumer. */
    fun <T : Any> spsc(capacity: Int): SpscArrayQueue<T> = SpscArrayQueue(capacity)

    /** Many writers → single dispatcher/event-loop. */
    fun <T : Any> mpsc(capacity: Int): MpscArrayQueue<T> = MpscArrayQueue(capacity)

    /** Many writers → single dispatcher, grows automatically when full. */
    fun <T : Any> mpscUnbounded(chunkSize: Int = 1024): MpscUnboundedArrayQueue<T> =
        MpscUnboundedArrayQueue(chunkSize)

    /** Many writers → many workers (work-stealing pool, general fan-out). */
    fun <T : Any> mpmc(capacity: Int): MpmcArrayQueue<T> = MpmcArrayQueue(capacity)
}
