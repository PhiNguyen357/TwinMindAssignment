package com.example.twinmindassignment.network

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.delay

/**
 * Simple rate limiter to prevent too many concurrent API calls
 * Limits to 1 request at a time with minimum 3 second delay between requests
 */
object RateLimiter {
	private val mutex = Mutex()
	private var lastCallTime = 0L
	private const val MIN_DELAY_MS = 3_000L // 3 seconds between API calls
	
	suspend fun <T> throttle(block: suspend () -> T): T {
		mutex.withLock {
			val now = System.currentTimeMillis()
			val timeSinceLastCall = now - lastCallTime
			
			if (timeSinceLastCall < MIN_DELAY_MS) {
				val waitTime = MIN_DELAY_MS - timeSinceLastCall
				delay(waitTime)
			}
			
			lastCallTime = System.currentTimeMillis()
			return block()
		}
	}
}

