package com.phamthang.base.domain.hand

import javax.inject.Inject
import kotlin.math.hypot

/**
 * Follows the [HandFrame] between two hands, whatever gesture they make.
 *
 * Not thread-safe: call it from one thread.
 */
class HandFrameTracker @Inject constructor() {

    /** One hand, with the length of its palm in units of the image height. */
    private class Seen(val tips: Fingertips, val palmX: Float, val palmY: Float, val palmSize: Float)

    private val filters = List(COORDINATES) { OneEuroFilter(POSITION_CUTOFF, POSITION_BETA) }
    private var frame: HandFrame? = null
    private var lastSeenMillis = 0L
    private var missedFrames = 0

    /**
     * Returns null while there are fewer than two hands. The parameters are those of
     * [HandTracker.update].
     */
    fun update(
        hands: List<HandObservation>,
        imageAspect: Float,
        viewAspect: Float,
        timeMillis: Long
    ): HandFrame? {
        val raw = pair(hands.map { it.seen(imageAspect, viewAspect) })
        if (raw == null) {
            missedFrames++
            // Slow phones take long for a single frame, so time alone does not tell.
            if (missedFrames >= FRAMES_TO_LOSE && timeMillis - lastSeenMillis > HOLD_MILLIS) reset()
            return frame
        }
        val seconds = (timeMillis - lastSeenMillis).coerceIn(0L, MAX_STEP_MILLIS) / 1000f
        lastSeenMillis = timeMillis
        missedFrames = 0
        return smooth(inOrder(raw), seconds).also { frame = it }
    }

    fun reset() {
        frame = null
        missedFrames = 0
        filters.forEach(OneEuroFilter::reset)
    }

    /** The detector sometimes finds one hand twice. */
    private fun pair(seen: List<Seen>): HandFrame? {
        val first = seen.firstOrNull() ?: return null
        val second = seen.drop(1).firstOrNull {
            hypot(it.palmX - first.palmX, it.palmY - first.palmY) >= SAME_HAND * maxOf(it.palmSize, first.palmSize)
        } ?: return null
        return HandFrame(first.tips, second.tips)
    }

    /** Detections come in any order. Each hand keeps the place it had before. */
    private fun inOrder(raw: HandFrame): HandFrame {
        val before = frame ?: return raw
        val swapped = HandFrame(raw.second, raw.first)
        return if (distance(before, swapped) < distance(before, raw)) swapped else raw
    }

    private fun distance(a: HandFrame, b: HandFrame): Float =
        a.coordinates().zip(b.coordinates()) { from, to -> (from - to) * (from - to) }.sum()

    private fun smooth(raw: HandFrame, seconds: Float): HandFrame {
        val values = raw.coordinates().mapIndexed { index, value -> filters[index].filter(value, seconds) }
        fun point(index: Int) = ViewPoint(values[index], values[index + 1])
        return HandFrame(Fingertips(point(0), point(2)), Fingertips(point(4), point(6)))
    }

    private fun HandFrame.coordinates(): List<Float> =
        listOf(first.index, first.thumb, second.index, second.thumb).flatMap { listOf(it.x, it.y) }

    private fun HandObservation.seen(imageAspect: Float, viewAspect: Float): Seen {
        // The view crops the image at the sides or at the top and bottom.
        val visibleWidth = minOf(1f, viewAspect / imageAspect)
        val visibleHeight = minOf(1f, imageAspect / viewAspect)
        fun view(index: Int) = ViewPoint(
            x = (points[index].x - 0.5f) / visibleWidth + 0.5f,
            y = (points[index].y - 0.5f) / visibleHeight + 0.5f
        )
        val wrist = points[HandPoint.WRIST]
        val knuckle = points[HandPoint.MIDDLE_BASE]
        return Seen(
            tips = Fingertips(view(HandPoint.INDEX_TIP), view(HandPoint.THUMB_TIP)),
            palmX = (wrist.x + knuckle.x) / 2 * imageAspect,
            palmY = (wrist.y + knuckle.y) / 2,
            palmSize = hypot((wrist.x - knuckle.x) * imageAspect, wrist.y - knuckle.y)
        )
    }

    private companion object {
        const val COORDINATES = 8
        const val POSITION_CUTOFF = 2.5f
        const val POSITION_BETA = 12f

        const val HOLD_MILLIS = 300L
        const val FRAMES_TO_LOSE = 3
        const val MAX_STEP_MILLIS = 500L

        /** In palm lengths. */
        const val SAME_HAND = 0.35f
    }
}
