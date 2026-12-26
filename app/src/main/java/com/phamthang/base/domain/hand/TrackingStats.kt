package com.phamthang.base.domain.hand

/** Sums up how hand tracking does on this phone, as phones differ a lot in speed. */
class TrackingStats {

    private var startMillis: Long? = null
    private var frames = 0
    private var framesWithHand = 0
    private var convertMillis = 0L
    private var detectMillis = 0L

    /** Returns a summary every few seconds, and null in between. */
    fun add(frame: CameraFrame, hasHand: Boolean, startedAt: Long, convertedAt: Long, detectedAt: Long): String? {
        val start = startMillis ?: startedAt.also { startMillis = it }
        frames++
        if (hasHand) framesWithHand++
        convertMillis += convertedAt - startedAt
        detectMillis += detectedAt - convertedAt
        val elapsed = detectedAt - start
        if (elapsed < MILLIS_BETWEEN_SUMMARIES) return null
        val summary = "${frame.width}x${frame.height} turned ${frame.rotation}, " +
            "${frames * 1_000L / elapsed} frames/s, " +
            "convert ${convertMillis / frames} ms, detect ${detectMillis / frames} ms, " +
            "hand in $framesWithHand of $frames frames"
        startMillis = null
        frames = 0
        framesWithHand = 0
        convertMillis = 0
        detectMillis = 0
        return summary
    }

    private companion object {
        const val MILLIS_BETWEEN_SUMMARIES = 5_000L
    }
}
