package com.phamthang.base.domain.hand

/** A clock that never goes back. */
fun interface MonotonicClock {
    fun nowNanos(): Long

    fun nowMillis(): Long = nowNanos() / 1_000_000
}
