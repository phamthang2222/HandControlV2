package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.ViewPoint
import kotlin.math.atan2

/**
 * What to draw of the frame between the hands.
 *
 * @property corners the four corners in order around the frame, in the view
 * @property presence 0 while there is no frame, 1 while there is, and in between on the way
 */
class ShownFrame(val corners: List<ViewPoint>, val presence: Float)

/**
 * Opens the frame when both hands appear and closes it when they are gone. In between, the corners are
 * exactly where the fingertips are.
 */
class FrameOpening {

    private var shown = List(4) { CENTER }
    private var progress = 0f

    /** @param step seconds since the last call */
    fun update(frame: HandFrame?, step: Float): ShownFrame {
        if (frame != null) shown = frame.points()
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

        /** Short, because it holds up the first sight of the frame. */
        const val SECONDS_TO_OPEN = 0.25f
    }
}
