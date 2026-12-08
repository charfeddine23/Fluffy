package com.example.utils

import java.util.concurrent.atomic.AtomicLong

/**
 * Coordinates temporary suppression of the automatic ON_STOP biometric lock when Fluffy Notes
 * launches an in-app system flow (such as ML Kit Document Scanner, file/photo/folder pickers,
 * permission prompts, or the Android share sheet) that temporarily backgrounds [MainActivity].
 */
object AppLockSuppression {
    private const val DEFAULT_TIMEOUT_MS = 5 * 60_000L
    private val suppressUntilMs = AtomicLong(0L)

    fun markExternalSystemFlow(
        timeoutMs: Long = DEFAULT_TIMEOUT_MS,
        nowMs: Long = System.currentTimeMillis()
    ) {
        val target = nowMs + timeoutMs
        while (true) {
            val prev = suppressUntilMs.get()
            if (prev >= target || suppressUntilMs.compareAndSet(prev, target)) break
        }
    }

    fun shouldSuppressLockOnStop(nowMs: Long = System.currentTimeMillis()): Boolean {
        return suppressUntilMs.get() > nowMs
    }

    fun clearOnResume() {
        suppressUntilMs.set(0L)
    }
}
