package com.phamthang.base.engine.camera

/** Decides how often to open a camera again that has failed, and how long to wait before. */
class ReopenPolicy {

    private var attempts = 0
    private var lastFailureMillis: Long? = null

    /** Returns the wait before the next try, or null when it is time to give up. */
    fun onFailure(timeMillis: Long): Long? {
        val isNewTrouble = lastFailureMillis?.let { timeMillis - it > CALM_MILLIS } ?: true
        if (isNewTrouble) attempts = 0
        lastFailureMillis = timeMillis
        return DELAYS_MILLIS.getOrNull(attempts++)
    }

    private companion object {
        val DELAYS_MILLIS = listOf(500L, 1_000L, 2_000L)

        /** A camera that ran for this long was fine in between. Closing a stuck one takes seconds. */
        const val CALM_MILLIS = 30_000L
    }
}
