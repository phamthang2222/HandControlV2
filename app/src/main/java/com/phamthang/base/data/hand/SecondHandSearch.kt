package com.phamthang.base.data.hand

/**
 * Decides in which frames to look for two hands. That takes about twice as long as following one, so
 * while there is a single hand, it is only worth it now and then.
 */
class SecondHandSearch {

    private var handCount = 0
    private var lastSearchMillis = 0L
    private var framesSinceSearch = 0
    private var lastPairMillis: Long? = null

    fun isDue(timeMillis: Long): Boolean {
        // With no hand to follow, the whole image is searched anyway.
        if (handCount != 1) return true
        // One of two hands may drop out for a moment.
        val sawPairJustNow = lastPairMillis?.let { timeMillis - it < MILLIS_AFTER_PAIR } ?: false
        return sawPairJustNow || framesSinceSearch >= FRAMES_BETWEEN_SEARCHES &&
            timeMillis - lastSearchMillis >= MILLIS_BETWEEN_SEARCHES
    }

    fun onResult(handCount: Int, timeMillis: Long) {
        if (isDue(timeMillis)) {
            lastSearchMillis = timeMillis
            framesSinceSearch = 0
        } else {
            framesSinceSearch++
        }
        if (handCount > 1) lastPairMillis = timeMillis
        this.handCount = handCount
    }

    private companion object {
        const val MILLIS_BETWEEN_SEARCHES = 300L

        /** Slow phones would otherwise search in every other frame, and be slower still. */
        const val FRAMES_BETWEEN_SEARCHES = 4
        const val MILLIS_AFTER_PAIR = 1_000L
    }
}
