package com.example.core

import java.util.ArrayDeque

/**
 * Thread-safe sliding-window rate limiter enforced on URL analyzer and download requests.
 */
class SlidingWindowRateLimiter(
    @Volatile var maxRequestsPerMinute: Int = 30
) {
    private val timestamps = ArrayDeque<Long>()

    @Synchronized
    fun tryAcquire(nowMs: Long = System.currentTimeMillis()): Boolean {
        prune(nowMs)
        val limit = maxRequestsPerMinute.coerceIn(1, 300)
        if (timestamps.size >= limit) return false
        timestamps.addLast(nowMs)
        return true
    }

    @Synchronized
    fun remaining(nowMs: Long = System.currentTimeMillis()): Int {
        prune(nowMs)
        val limit = maxRequestsPerMinute.coerceIn(1, 300)
        return (limit - timestamps.size).coerceAtLeast(0)
    }

    @Synchronized
    fun usedInWindow(nowMs: Long = System.currentTimeMillis()): Int {
        prune(nowMs)
        return timestamps.size
    }

    private fun prune(nowMs: Long) {
        val cutoff = nowMs - 60_000L
        while (timestamps.isNotEmpty() && timestamps.peekFirst() < cutoff) {
            timestamps.removeFirst()
        }
    }
}
