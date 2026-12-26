package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.Fingertips
import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameGlideTest {

    private val glide = FrameGlide()

    private fun frame(left: Float = 0.2f, right: Float = 0.8f) = HandFrame(
        first = Fingertips(index = ViewPoint(left, 0.3f), thumb = ViewPoint(left, 0.6f)),
        second = Fingertips(index = ViewPoint(right, 0.3f), thumb = ViewPoint(right, 0.6f))
    )

    private fun run(frame: HandFrame?, steps: Int): ShownFrame {
        var shown = glide.update(frame, STEP)
        repeat(steps - 1) { shown = glide.update(frame, STEP) }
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
        assertTrue(glide.update(frame(), STEP).presence in 0.001f..0.2f)
        assertEquals(1f, run(frame(), 20).presence, 0f)
        assertEquals(0f, run(null, 20).presence, 0f)
    }

    @Test
    fun `the edges never cross, whichever hand is on top`() {
        val flipped = HandFrame(
            first = Fingertips(index = ViewPoint(0.2f, 0.6f), thumb = ViewPoint(0.2f, 0.3f)),
            second = Fingertips(index = ViewPoint(0.8f, 0.3f), thumb = ViewPoint(0.8f, 0.6f))
        )
        assertEquals(2 * 0.6 * 0.3, area(run(flipped, 20).corners), 1e-4)
    }

    @Test
    fun `the corners are not delayed when detection is fast`() {
        run(frame(), 20)
        var shown = glide.update(frame(left = 0.21f), STEP)
        shown = glide.update(frame(left = 0.25f), STEP)
        assertEquals(0.25f, shown.corners.minOf { it.x }, 1e-4f)
    }

    @Test
    fun `the corners glide when detection is slow`() {
        val first = frame()
        run(first, 20)
        val second = frame(left = 0.3f)
        val next = glide.update(second, STEP).corners.minOf { it.x }
        assertTrue("$next", next > 0.2f && next < 0.29f)
        assertEquals(0.3f, run(second, 40).corners.minOf { it.x }, 1e-3f)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
