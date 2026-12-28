package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandsFollowerTest {

    private val follower = HandsFollower()
    private var time = 0L

    private fun onFrame(frame: CameraFrame): Long {
        time += 33
        return follower.onFrame(frame, time)
    }

    private fun poseAt(x: Float, y: Float = 0.5f, size: Float = 0.3f, gesture: HandGesture = HandGesture.ONE_FINGER) = HandPose(
        gesture, ViewPoint(x, y), ViewPoint(x - 0.05f, y - 0.3f), ViewPoint(x, y - 0.1f), ViewPoint(x - 0.04f, y - 0.1f),
        size, up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
    )

    private fun hands(viewAspect: Float = VIEW) = follower.poses(viewAspect)

    @Test
    fun `shows a hand where it was detected`() {
        follower.onDetected(listOf(poseAt(0.4f), null), onFrame(pictureFrame()), VIEW)
        val pose = checkNotNull(hands()[0])
        assertEquals(0.4f, pose.center.x, 1e-3f)
        assertEquals(0.5f, pose.center.y, 1e-3f)
        assertEquals(0.35f, pose.indexTip.x, 1e-3f)
        assertEquals(0.2f, pose.indexTip.y, 1e-3f)
        assertEquals(0.3f, pose.size, 1e-3f)
        assertNull(hands()[1])
    }

    @Test
    fun `moves the hands with every camera frame between detections`() {
        follower.onDetected(listOf(poseAt(0.3f), poseAt(0.7f)), onFrame(pictureFrame()), VIEW)
        for (step in 1..6) {
            onFrame(pictureFrame(movedX = step * 8f, movedY = step * 3f))
            assertEquals(0.3f + step * 8f / 640, checkNotNull(hands()[0]).center.x, 0.015f)
        }
        // It looks one step ahead, to where the hands are by the time they are drawn.
        val (first, second) = hands().map { checkNotNull(it) }
        assertEquals(0.3f + 7 * 8f / 640, first.center.x, 0.006f)
        assertEquals(0.5f + 7 * 3f / 360, first.center.y, 0.006f)
        assertEquals(0.25f + 7 * 8f / 640, first.indexTip.x, 0.006f)
        assertEquals(0.7f + 7 * 8f / 640, second.center.x, 0.006f)
    }

    @Test
    fun `makes up for the time that the detection took`() {
        val number = onFrame(pictureFrame())
        for (step in 1..10) onFrame(pictureFrame(movedX = step * 8f))
        follower.onDetected(listOf(poseAt(0.3f), null), number, VIEW)
        assertEquals(0.3f + 11 * 8f / 640, checkNotNull(hands()[0]).center.x, 0.006f)
    }

    @Test
    fun `follows upright and mirrored like the preview`() {
        val turned = { step: Int -> pictureFrame(movedX = step * 8f, rotation = 270, isMirrored = true) }
        follower.onDetected(listOf(poseAt(0.5f, size = 0.2f), null), onFrame(turned(0)), TALL_VIEW)
        for (step in 1..6) onFrame(turned(step))
        val pose = checkNotNull(hands(TALL_VIEW)[0])
        // The right of the sensor is the top of the preview.
        assertEquals(0.5f - 7 * 8f / 640, pose.center.y, 0.006f)
        assertEquals(0.5f, pose.center.x, 0.006f)
    }

    @Test
    fun `a new gesture shows at once, and a correction does not jump`() {
        follower.onDetected(listOf(poseAt(0.4f), null), onFrame(pictureFrame()), VIEW)
        val number = onFrame(pictureFrame())
        follower.onDetected(listOf(poseAt(0.44f, gesture = HandGesture.FIST), null), number, VIEW)
        val pose = checkNotNull(hands()[0])
        assertEquals(HandGesture.FIST, pose.gesture)
        assertEquals(0.4f, pose.center.x, 0.003f)
        repeat(12) { onFrame(pictureFrame()) }
        assertTrue(checkNotNull(hands()[0]).center.x > 0.43f)
    }

    @Test
    fun `lets go of a hand that is gone, and of all hands when the camera turns`() {
        follower.onDetected(listOf(poseAt(0.3f), poseAt(0.7f)), onFrame(pictureFrame()), VIEW)
        follower.onDetected(listOf(null, poseAt(0.7f)), onFrame(pictureFrame()), VIEW)
        assertEquals(listOf(false, true), hands().map { it != null })
        onFrame(pictureFrame(rotation = 180))
        assertEquals(listOf(null, null), hands())
    }

    private companion object {
        const val VIEW = 16 / 9f
        const val TALL_VIEW = 9 / 16f
    }
}
