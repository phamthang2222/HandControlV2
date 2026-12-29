package com.phamthang.base.engine.render.effect.party

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.effect.EffectDirector
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.shared.Joint
import com.phamthang.base.engine.render.effect.shared.LightBatch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GoldenGoatFormsTest {

    private class FakeModel(val part: String) : EffectModel {
        var isShown = false
        var center = Vec3(0f, 0f, 0f)
        var phase = 0f
        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            isShown = true
            this.center = center
            this.phase = phase
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) = Unit

        override fun hide() {
            isShown = false
        }
    }

    private val models = mutableListOf<FakeModel>()
    private val space = ViewSpace(2f, 4f)
    private val lights = LightBatch()
    private val camera = CameraMesh()
    private var frame = 0
    private val director = EffectDirector { goldenGoatForms { FakeModel(it).also(models::add) } }

    private fun run(seconds: Float, gesture: HandGesture, x: Float = 0.5f) = repeat((seconds * 30).toInt()) {
        val hand = HandPose(
            gesture, ViewPoint(x, 0.5f), ViewPoint(x, 0.4f), ViewPoint(x + 0.1f, 0.4f), ViewPoint(x, 0.47f), 0.15f,
            up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
        )
        lights.clear()
        camera.clear(space)
        director.update(frame++ / 30f, 1 / 30f, hand, other = null, Effect.GOLDEN_GOAT, space, lights, camera)
    }

    private fun shown(part: String) = models.filter { it.part == part && it.isShown }

    @Test
    fun `the 6 waits, turns into a 7 and stays one until the fingers are shown again`() {
        run(0.8f, HandGesture.TWO_FINGERS)
        val last = shown("two_fingers_last").single()
        assertEquals(0f, last.phase, 0f)
        run(1.5f, HandGesture.TWO_FINGERS)
        assertTrue("${last.phase}", last.phase in 1f..9f)
        run(4f, HandGesture.TWO_FINGERS)
        assertEquals(TET_LOOP_END, last.phase, 0.001f)
        run(1f, HandGesture.ONE_FINGER)
        run(0.8f, HandGesture.TWO_FINGERS)
        assertEquals(0f, last.phase, 0f)
    }

    @Test
    fun `the numbers stay in the view at its edge`() {
        run(1f, HandGesture.ONE_FINGER, x = 0.98f)
        assertTrue("${shown("one_finger").single().center.x}", shown("one_finger").single().center.x < 0.1f)
    }

    @Test
    fun `the firecrackers go off one after the other from the bottom, and a new string follows`() {
        run(0.5f, HandGesture.FIST)
        assertEquals(20, shown("fist_cracker").size)
        run(1.5f, HandGesture.FIST)
        val left = shown("fist_cracker")
        assertTrue("${left.size}", left.size in 7..13)
        val lowest = left.minOf { it.center.y }
        run(0.6f, HandGesture.FIST)
        assertTrue(shown("fist_cracker").minOf { it.center.y } > lowest)
        run(1.2f, HandGesture.FIST)
        assertEquals(0, shown("fist_cracker").size)
        run(1.1f, HandGesture.FIST)
        assertTrue(shown("fist_cracker").isNotEmpty())
    }

    @Test
    fun `opening the hand shows the greeting in the middle, and then the goat`() {
        run(2f, HandGesture.FIST)
        run(2f, HandGesture.OPEN_PALM)
        val greeting = shown("fist_letter").single()
        assertEquals(Vec3(0f, 0f, 0f), greeting.center)
        assertEquals(TET_LOOP_END, greeting.phase, 0.001f)
        assertEquals(0, shown("fist_cracker").size)
        assertEquals(0, shown("open_palm_goat").size)
        run(4f, HandGesture.OPEN_PALM)
        assertFalse(greeting.isShown)
        assertEquals(1, shown("open_palm_goat").size)
    }

    @Test
    fun `another gesture does not have to wait for the greeting to end`() {
        run(2f, HandGesture.FIST)
        run(1f, HandGesture.OPEN_PALM)
        run(1f, HandGesture.ONE_FINGER)
        assertEquals(0, shown("fist_letter").size)
        assertEquals(1, shown("one_finger").size)
    }
}
