package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.ViewPoint
import kotlin.math.atan2
import kotlin.math.exp

/**
 * What to draw of the frame between the hands.
 *
 * @property corners the four corners in order around the frame, in the view
 * @property presence 0 while there is no frame, 1 while there is, and in between on the way
 */
class ShownFrame(val corners: List<ViewPoint>, val presence: Float)

/**
 * Moves the frame smoothly from one hand detection to the next, opens it when both hands appear and
 * closes it when they are gone.
 *
 * Slow phones detect hands only a few times a second. Where detection keeps up with the camera, the
 * corners are not delayed.
 */
class FrameGlide {

    private var target: HandFrame? = null
    private var shown = List(4) { CENTER }
    private var progress = 0f
    private var secondsSinceTarget = 0f
    private var interval = 0f

    /** @param step seconds since the last call */
    fun update(frame: HandFrame?, step: Float): ShownFrame {
        secondsSinceTarget += step
        if (frame !== target) {
            interval = if (target == null) 0f else secondsSinceTarget.coerceAtMost(MAX_INTERVAL)
            secondsSinceTarget = 0f
            target = frame
        }
        if (frame != null) {
            val easing = (interval - SMOOTH_INTERVAL) * EASING
            val part = if (progress == 0f || easing <= 0f) 1f else 1 - exp(-step / easing)
            shown = shown.zip(frame.points()) { from, to ->
                ViewPoint(from.x + (to.x - from.x) * part, from.y + (to.y - from.y) * part)
            }
        }
        val change = step / SECONDS_TO_OPEN
        progress = (progress + if (frame != null) change else -change).coerceIn(0f, 1f)
        val presence = progress * progress * (3 - 2 * progress)
        return ShownFrame(outline(shown, presence), presence)
    }

    private fun HandFrame.points() = listOf(first.index, first.thumb, second.index, second.thumb)

    /** The corners in order, so that the edges never cross, however the hands are turned. */
    private fun outline(points: List<ViewPoint>, presence: Float): List<ViewPoint> {
        val x = points.map(ViewPoint::x).average().toFloat()
        val y = points.map(ViewPoint::y).average().toFloat()
        return points.sortedBy { atan2(it.y - y, it.x - x) }
            .map { ViewPoint(x + (it.x - x) * presence, y + (it.y - y) * presence) }
    }

    private companion object {
        val CENTER = ViewPoint(0.5f, 0.5f)
        const val SECONDS_TO_OPEN = 0.35f

        /** Detections this many seconds apart look smooth as they are. */
        const val SMOOTH_INTERVAL = 0.07f
        const val MAX_INTERVAL = 0.4f

        /** Part of the interval. More is smoother but trails further behind the hands. */
        const val EASING = 0.4f
    }
}
