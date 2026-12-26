package com.phamthang.base.domain.hand

/** Finds up to two hands in camera images. Call it from one background thread. */
interface HandDetector {
    fun detect(image: UprightImage, timeMillis: Long): Result<List<HandObservation>>

    /** Frees the model. The next [detect] loads it again. */
    fun close()
}
