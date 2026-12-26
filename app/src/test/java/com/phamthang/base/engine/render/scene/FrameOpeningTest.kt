package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.Fingertips
import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameOpeningTest {

    private val opening = FrameOpening()

    private fun frame(left: Float = 0.2f, right: Float = 0.8f) = HandFrame(
        first = Fingertips(index = ViewPoint(left, 0.3f), thumb = ViewPoint(left, 0.6f)),
        second = Fingertips(index = ViewPoint(right, 0.3f), thumb = ViewPoint(right, 0.6f)),
        timeMillis = 0
    )

    private fun run(frame: HandFrame?, steps: Int): ShownFrame {
        var shown = opening.update(frame, STEP)
        repeat(steps - 1) { shown = opening.update(frame, STEP) }
        return shown
    }

    /** Twice the area, from the corners in order. It is smaller when the edges cross. */
    private fun area(corners: List<ViewPoint>) = corners.indices.sumOf { index ->
        val a = corners[index]
        val b = corners[(index + 1) % corners.size]
        (a.x * b.y - b.x * a.y).toDouble()
    }.let(Math::abs)

    @Test
    fun `opens from nothing and closes again`() {
        assertEquals(0f, run(null, 5).presence, 0f)
        assertTrue(opening.update(frame(), STEP).presence in 0.001f..0.2f)
        assertEquals(1f, run(frame(), 20).presence, 0f)
        assertEquals(0f, run(null, 20).presence, 0f)
    }

    @Test
    fun `the edges never cross, whichever hand is on top`() {
        val flipped = HandFrame(
            first = Fingertips(index = ViewPoint(0.2f, 0.6f), thumb = ViewPoint(0.2f, 0.3f)),
            second = Fingertips(index = ViewPoint(0.8f, 0.3f), thumb = ViewPoint(0.8f, 0.6f)),
            timeMillis = 0
        )
        assertEquals(2 * 0.6 * 0.3, area(run(flipped, 20).corners), 1e-4)
    }

    @Test
    fun `the corners follow the fingertips at once`() {
        run(frame(), 20)
        val shown = opening.update(frame(left = 0.3f), STEP)
        assertEquals(0.3f, shown.corners.minOf { it.x }, 1e-4f)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
