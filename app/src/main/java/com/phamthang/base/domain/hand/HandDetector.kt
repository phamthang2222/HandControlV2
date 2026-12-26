package com.phamthang.base.domain.hand

/** What the hands are needed for. */
enum class HandSearch {
    /** Up to two hands, exact enough to tell which fingers are straight. */
    GESTURES,

    /** The fingertips of both hands, as quickly as possible. */
    FINGERTIPS
}

/** Finds up to two hands in camera images. Call it from one background thread. */
interface HandDetector {
    /** Loads the model, which takes seconds on slow phones. Without this, the first [detect] does it. */
    fun load(search: HandSearch): Result<Unit>

    fun detect(image: UprightImage, timeMillis: Long, search: HandSearch): Result<List<HandObservation>>

    /** Frees the model. The next [detect] loads it again. */
    fun close()
}
