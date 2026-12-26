package com.phamthang.base.domain.hand

fun interface MonotonicClock {
    fun nowMillis(): Long
}
