package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandFrameFollowerTest {

    private val follower = HandFrameFollower()
    private var time = 0L

    private fun onFrame(frame: CameraFrame, milliseconds: Long = 33): Long {
        time += milliseconds
        return follower.onFrame(frame, time)
    }

    private fun frame(viewAspect: Float = 16 / 9f) = follower.frame(viewAspect)

    @Test
    fun `two hands make a frame of their fingertips`() {
        val number = onFrame(pictureFrame())
        assertNull(frame())
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), number)
        val frame = checkNotNull(frame())
        assertEquals(0.25f, frame.first.index.x, 1e-3f)
        assertEquals(0.3f, frame.first.index.y, 1e-3f)
        assertEquals(0.3f, frame.first.thumb.x, 1e-3f)
        assertEquals(0.75f, frame.second.index.x, 1e-3f)
        assertEquals(time, frame.timeMillis)
    }

    @Test
    fun `one hand makes no frame, even when it is found twice`() {
        val number = onFrame(pictureFrame())
        follower.onDetected(listOf(handAt(0.2f)), number)
        follower.onDetected(listOf(handAt(0.2f), handAt(0.21f)), number)
        assertNull(frame())
    }

    @Test
    fun `follows the fingers between detections`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        for (step in 1..6) onFrame(pictureFrame(movedX = step * 8f, movedY = step * -3f))
        val frame = checkNotNull(frame())
        // It looks one step ahead, to where the hands are by the time it is drawn.
        assertEquals(0.25f + 7 * 8f / 640, frame.first.index.x, 0.006f)
        assertEquals(0.3f - 7 * 3f / 360, frame.first.index.y, 0.006f)
        assertEquals(0.75f + 7 * 8f / 640, frame.second.index.x, 0.006f)
    }

    @Test
    fun `makes up for the time that the detection took`() {
        val number = onFrame(pictureFrame())
        for (step in 1..6) onFrame(pictureFrame(movedX = step * 8f))
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), number)
        assertEquals(0.25f + 7 * 8f / 640, checkNotNull(frame()).first.index.x, 0.006f)
    }

    @Test
    fun `follows upright and mirrored like the preview`() {
        val turned = { step: Int -> pictureFrame(movedX = step * 8f, rotation = 270, isMirrored = true) }
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(turned(0)))
        for (step in 1..6) onFrame(turned(step))
        val frame = checkNotNull(frame(viewAspect = 9 / 16f))
        // The right of the sensor is the top of the preview.
        assertEquals(0.3f - 7 * 8f / 640, frame.first.index.y, 0.006f)
        assertEquals(0.25f, frame.first.index.x, 0.006f)
    }

    @Test
    fun `a change of brightness does not move the frame`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        for (step in 1..5) onFrame(pictureFrame(brighter = step * 6))
        assertEquals(0.25f, checkNotNull(frame()).first.index.x, 0.003f)
    }

    @Test
    fun `a small correction does not make the frame jump`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        val before = checkNotNull(frame()).first.index.x
        val shifted = ViewPoint(0.02f, 0f)
        val number = onFrame(pictureFrame())
        val strayed = follower.onDetected(listOf(handAt(0.2f, moved = shifted), handAt(0.7f, moved = shifted)), number)
        assertEquals(0.02f, checkNotNull(strayed), 1e-3f)
        assertEquals(before, checkNotNull(frame()).first.index.x, 1e-3f)
        repeat(10) { onFrame(pictureFrame()) }
        assertTrue(checkNotNull(frame()).first.index.x > before + 0.01f)
    }

    @Test
    fun `hands keep their places when the detector swaps them`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        follower.onDetected(listOf(handAt(0.7f), handAt(0.2f)), onFrame(pictureFrame()))
        assertEquals(0.25f, checkNotNull(frame()).first.index.x, 1e-3f)
    }

    @Test
    fun `the frame outlasts a short dropout but not a long one`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        repeat(3) { follower.onDetected(listOf(handAt(0.2f)), onFrame(pictureFrame())) }
        assertNotNull(frame())
        repeat(8) { follower.onDetected(emptyList(), onFrame(pictureFrame())) }
        assertNull(frame())
    }

    @Test
    fun `slow detection alone does not lose the frame`() {
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), onFrame(pictureFrame()))
        repeat(2) { follower.onDetected(emptyList(), onFrame(pictureFrame(), milliseconds = 400)) }
        assertNotNull(frame())
    }

    @Test
    fun `starts afresh with the other camera`() {
        val number = onFrame(pictureFrame())
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), number)
        onFrame(pictureFrame(rotation = 180, isMirrored = true))
        assertNull(frame())
        // A detection that was still running belongs to the camera from before.
        follower.onDetected(listOf(handAt(0.2f), handAt(0.7f)), number)
        assertNull(frame())
    }

    @Test
    fun `the view shows only the middle of a wide picture`() {
        follower.onDetected(listOf(handAt(0.3f), handAt(0.6f)), onFrame(pictureFrame()))
        assertEquals((0.35f - 0.5f) * 2 + 0.5f, checkNotNull(frame(viewAspect = 8 / 9f)).first.index.x, 2e-3f)
    }
}
