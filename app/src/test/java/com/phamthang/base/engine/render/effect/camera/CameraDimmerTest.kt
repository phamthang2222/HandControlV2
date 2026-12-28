package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraDimmerTest {

    private val dimmer = CameraDimmer()

    private fun hand(gesture: HandGesture) = ViewPoint(0.5f, 0.5f).let {
        HandPose(gesture, it, it, it, it, 0.15f, up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f))
    }

    /** Returns the darkness after each frame. */
    private fun run(frames: Int, vararg gestures: HandGesture?): List<Float> = List(frames) {
        dimmer.update(STEP, gestures.map { gesture -> gesture?.let(::hand) })
        dimmer.darkness
    }

    @Test
    fun `a fist darkens the camera image smoothly and opening it brings the light back`() {
        val closing = run(60, HandGesture.FIST)
        assertEquals(closing.sorted(), closing)
        assertTrue("${closing.first()}", closing.first() < CameraDimmer.FIST_DARKNESS * 0.25f)
        assertEquals(CameraDimmer.FIST_DARKNESS, closing.last(), 0.01f)

        val opening = run(120, HandGesture.OPEN_PALM)
        assertEquals(opening.sortedDescending(), opening)
        assertTrue("${opening.first()}", opening.first() > CameraDimmer.FIST_DARKNESS * 0.75f)
        assertEquals(0f, opening.last(), 0.01f)
    }

    @Test
    fun `one fist of two hands is enough`() {
        assertEquals(CameraDimmer.FIST_DARKNESS, run(60, null, HandGesture.FIST).last(), 0.01f)
        assertEquals(CameraDimmer.FIST_DARKNESS, run(60, HandGesture.FIST, HandGesture.OPEN_PALM).last(), 0.01f)
    }

    @Test
    fun `other gestures leave the camera image as it is`() {
        for (gesture in HandGesture.entries - HandGesture.FIST) {
            assertEquals("$gesture", 0f, run(60, gesture).last(), 0f)
        }
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
