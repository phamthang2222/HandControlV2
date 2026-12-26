package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PoseGlideTest {

    private val glide = PoseGlide()

    private fun pose(x: Float): HandPose {
        val point = ViewPoint(x, 0.5f)
        return HandPose(
            gesture = HandGesture.OPEN_PALM,
            center = point,
            indexTip = point,
            middleTip = point,
            indexBase = point,
            size = 0.2f,
            up = Vec3(0f, 1f, 0f),
            normal = Vec3(0f, 0f, 1f)
        )
    }

    /** Moves the hand by [move] with every detection, and returns where each drawn frame shows it. */
    private fun follow(framesPerDetection: Int, move: Float): List<Float> = (0 until 5).flatMap { detection ->
        val pose = pose(0.1f + detection * move)
        (0 until framesPerDetection).map { requireNotNull(glide.update(pose, FRAME)).center.x }
    }

    @Test
    fun `changes nothing where detection is fast`() {
        val shown = follow(framesPerDetection = 2, move = 0.1f)
        assertEquals(0.5f, shown.last(), 1e-6f)
        assertEquals(0.4f, shown[6], 1e-6f)
    }

    @Test
    fun `does not hop where detection is slow`() {
        val shown = follow(framesPerDetection = 15, move = 0.1f)
        assertTrue(shown.zipWithNext().all { (a, b) -> b - a in 0f..0.03f })
        assertEquals(0.5f, shown.last(), 0.02f)
    }

    @Test
    fun `starts right at a new hand`() {
        follow(framesPerDetection = 15, move = 0.1f)
        assertNull(glide.update(null, FRAME))
        assertEquals(0.9f, requireNotNull(glide.update(pose(0.9f), FRAME)).center.x, 1e-6f)
    }

    private companion object {
        const val FRAME = 1 / 60f
    }
}
