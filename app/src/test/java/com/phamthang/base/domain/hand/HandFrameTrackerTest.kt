package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class HandFrameTrackerTest {

    private val tracker = HandFrameTracker()

    /** A hand whose wrist is at [x], with the thumb and index finger spread to the right. */
    private fun hand(x: Float, y: Float = 0.6f) = HandObservation(
        List(HandPoint.COUNT) { index ->
            when (index) {
                HandPoint.INDEX_TIP -> Vec3(x + 0.05f, y - 0.3f, 0f)
                HandPoint.THUMB_TIP -> Vec3(x + 0.1f, y - 0.1f, 0f)
                HandPoint.MIDDLE_BASE -> Vec3(x, y - 0.15f, 0f)
                else -> Vec3(x, y, 0f)
            }
        }
    )

    private fun update(timeMillis: Long, vararg hands: HandObservation, imageAspect: Float = 0.5f) =
        tracker.update(hands.toList(), imageAspect, viewAspect = 0.5f, timeMillis)

    @Test
    fun `two hands make a frame of their fingertips`() {
        val frame = checkNotNull(update(0, hand(0.2f), hand(0.7f)))
        assertEquals(0.25f, frame.first.index.x, 1e-4f)
        assertEquals(0.3f, frame.first.index.y, 1e-4f)
        assertEquals(0.3f, frame.first.thumb.x, 1e-4f)
        assertEquals(0.75f, frame.second.index.x, 1e-4f)
    }

    @Test
    fun `one hand makes no frame, even when it is found twice`() {
        assertNull(update(0, hand(0.2f)))
        assertNull(update(33, hand(0.2f), hand(0.21f)))
    }

    @Test
    fun `hands keep their places when the detector swaps them`() {
        update(0, hand(0.2f), hand(0.7f))
        val frame = checkNotNull(update(33, hand(0.7f), hand(0.2f)))
        assertEquals(0.25f, frame.first.index.x, 1e-3f)
    }

    @Test
    fun `the frame outlasts a short dropout but not a long one`() {
        update(0, hand(0.2f), hand(0.7f))
        assertNotNull(update(33, hand(0.2f)))
        assertNotNull(update(66))
        assertNull(update(500))
    }

    @Test
    fun `slow detection alone does not lose the frame`() {
        update(0, hand(0.2f), hand(0.7f))
        assertNotNull(update(400))
        assertNotNull(update(800, hand(0.2f), hand(0.7f)))
    }

    @Test
    fun `points follow the part of the image that the view shows`() {
        // The view is half as wide as the image, so its left edge is a quarter into the image.
        val frame = checkNotNull(update(0, hand(0.2f), hand(0.7f), imageAspect = 1f))
        assertEquals(0f, frame.first.index.x, 1e-4f)
        assertEquals(0.3f, frame.first.index.y, 1e-4f)
    }
}
