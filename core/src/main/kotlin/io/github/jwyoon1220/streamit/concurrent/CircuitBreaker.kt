package io.github.jwyoon1220.streamit.concurrent

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import java.util.concurrent.atomic.AtomicReference

/**
 * Lock-free circuit breaker with three states: CLOSED → OPEN → HALF_OPEN → CLOSED.
 *
 * All state transitions use CAS — no locks, safe under high concurrency.
 *
 *  CLOSED    → normal operation, failures counted
 *  OPEN      → all calls rejected immediately (fast-fail)
 *  HALF_OPEN → trial mode after [openDurationMs], allows limited calls through
 *
 * @param failureThreshold   Consecutive failures before opening.
 * @param successThreshold   Consecutive successes in HALF_OPEN before closing.
 * @param openDurationMs     Time to stay OPEN before probing with HALF_OPEN.
 */
class CircuitBreaker(
    private val failureThreshold: Int = 5,
    private val successThreshold: Int = 2,
    private val openDurationMs: Long = 30_000L
) {

    enum class State { CLOSED, OPEN, HALF_OPEN }

    private val state = AtomicReference(State.CLOSED)
    private val failures = AtomicInteger(0)
    private val successes = AtomicInteger(0)
    private val openedAt = AtomicLong(0L)

    fun <T> execute(block: () -> T): T {
        when (state.get()) {
            State.OPEN -> {
                val elapsed = System.currentTimeMillis() - openedAt.get()
                if (elapsed >= openDurationMs && state.compareAndSet(State.OPEN, State.HALF_OPEN)) {
                    successes.set(0)
                } else if (state.get() == State.OPEN) {
                    throw CircuitOpenException("Circuit is OPEN — fast-failing")
                }
            }
            else -> {}
        }

        return try {
            val result = block()
            recordSuccess()
            result
        } catch (e: Exception) {
            recordFailure()
            throw e
        }
    }

    val currentState: State get() = state.get()

    fun reset() {
        state.set(State.CLOSED)
        failures.set(0)
        successes.set(0)
    }

    private fun recordSuccess() {
        failures.set(0)
        if (state.get() == State.HALF_OPEN) {
            if (successes.incrementAndGet() >= successThreshold) {
                state.compareAndSet(State.HALF_OPEN, State.CLOSED)
            }
        }
    }

    private fun recordFailure() {
        if (failures.incrementAndGet() >= failureThreshold) {
            openedAt.set(System.currentTimeMillis())
            state.set(State.OPEN)
            failures.set(0)
        }
    }
}

class CircuitOpenException(message: String) : RuntimeException(message)
