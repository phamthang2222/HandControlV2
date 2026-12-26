package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraDimmerTest {

    private val dimmer = CameraDimmer()
    private val dark = Effect.entries.first { it.design.fistDarkness > 0f }
    private val plain = Effect.entries.first { it.design.fistDarkness == 0f }

    private fun hand(gesture: HandGesture) = ViewPoint(0.5f, 0.5f).let {
        HandPose(gesture, it, it, it, it, 0.15f, up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f))
    }

    /** Returns the darkness after each frame. */
    private fun run(frames: Int, effect: Effect, vararg gestures: HandGesture?): List<Float> = List(frames) {
        dimmer.update(STEP, gestures.map { gesture -> gesture?.let(::hand) }, effect)
        dimmer.darkness
    }

    @Test
    fun `a fist darkens the camera image smoothly and opening it brings the light back`() {
        val closing = run(60, dark, HandGesture.FIST)
        assertEquals(closing.sorted(), closing)
        assertTrue("${closing.first()}", closing.first() < dark.design.fistDarkness * 0.25f)
        assertEquals(dark.design.fistDarkness, closing.last(), 0.01f)

        val opening = run(120, dark, HandGesture.OPEN_PALM)
        assertEquals(opening.sortedDescending(), opening)
        assertTrue("${opening.first()}", opening.first() > dark.design.fistDarkness * 0.75f)
        assertEquals(0f, opening.last(), 0.01f)
    }

    @Test
    fun `one fist of two hands is enough`() {
        assertEquals(dark.design.fistDarkness, run(60, dark, null, HandGesture.FIST).last(), 0.01f)
        assertEquals(dark.design.fistDarkness, run(60, dark, HandGesture.FIST, HandGesture.OPEN_PALM).last(), 0.01f)
    }

    @Test
    fun `other gestures and other effects leave the camera image as it is`() {
        for (gesture in HandGesture.entries - HandGesture.FIST) {
            assertEquals("$gesture", 0f, run(60, dark, gesture).last(), 0f)
        }
        assertEquals(0f, run(60, plain, HandGesture.FIST).last(), 0f)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
