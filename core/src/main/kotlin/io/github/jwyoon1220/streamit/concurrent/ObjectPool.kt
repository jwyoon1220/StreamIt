package io.github.jwyoon1220.streamit.concurrent

import org.jctools.queues.MpmcArrayQueue

/**
 * Lock-free object pool backed by JCTools MpmcArrayQueue.
 *
 * Eliminates GC pressure for expensive-to-allocate objects (buffers, parsers,
 * DB connections, codec instances). borrow()/release() are wait-free under
 * the common case (pool has objects).
 *
 * If the pool is empty, [factory] is called — the pool never blocks.
 * If the pool is full on release, the object is discarded (let GC collect it).
 *
 * @param capacity  Max pooled objects. Should be >= max concurrent borrowers.
 * @param factory   Creates a new instance when pool is empty.
 * @param reset     Called on release to clear per-use state. Keep it cheap.
 */
class ObjectPool<T : Any>(
    capacity: Int,
    private val factory: () -> T,
    private val reset: (T) -> Unit = {}
) : AutoCloseable {

    private val pool = MpmcArrayQueue<T>(capacity)

    init {
        repeat(capacity) { pool.offer(factory()) }
    }

    fun borrow(): T = pool.poll() ?: factory()

    fun release(obj: T) {
        reset(obj)
        pool.offer(obj)  // silently discards if pool is full
    }

    inline fun <R> use(block: (T) -> R): R {
        val obj = borrow()
        return try {
            block(obj)
        } finally {
            release(obj)
        }
    }

    override fun close() = pool.clear()
}
