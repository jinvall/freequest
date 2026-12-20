package com.example.freequest.crawler

import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.min
import kotlin.math.pow

/**
 * Per-domain politeness rate limiter with exponential backoff on 429/503 responses.
 */
class RateLimiter(
    private val defaultDelayMs: Long = 1_000L,
    private val maxBackoffMs: Long = 30_000L,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
    private val sleeper: suspend (Long) -> Unit = { delay(it) }
) {
    private val mutex = Mutex()
    private val lastRequestMs = mutableMapOf<String, Long>()
    private val domainDelayMs = mutableMapOf<String, Long>()
    private val backoffFailures = mutableMapOf<String, Int>()

    suspend fun setDomainDelay(domain: String, delayMs: Long) = mutex.withLock {
        domainDelayMs[domain.lowercase()] = delayMs.coerceAtLeast(300L)
    }

    suspend fun awaitSlot(domain: String): Long {
        val waitMs = mutex.withLock {
            val key = domain.lowercase()
            val now = clockMs()
            val last = lastRequestMs[key] ?: 0L
            val baseDelay = domainDelayMs[key] ?: defaultDelayMs
            val failures = backoffFailures[key] ?: 0
            val backoffBonus = if (failures > 0) {
                min((baseDelay * 2.0.pow(failures.toDouble())).toLong(), maxBackoffMs)
            } else {
                baseDelay
            }
            val elapsed = now - last
            val remaining = (backoffBonus - elapsed).coerceAtLeast(0L)
            lastRequestMs[key] = now + remaining
            remaining
        }
        if (waitMs > 0L) {
            sleeper(waitMs)
        }
        return waitMs
    }

    suspend fun recordRateLimit(domain: String) = mutex.withLock {
        val key = domain.lowercase()
        backoffFailures[key] = ((backoffFailures[key] ?: 0) + 1).coerceAtMost(5)
    }

    suspend fun recordSuccess(domain: String) = mutex.withLock {
        backoffFailures.remove(domain.lowercase())
    }
}
