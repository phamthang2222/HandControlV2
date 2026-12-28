package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FingerSpinTest {

    private class FakeModel : EffectModel {
        var isShown = false
        var center = Vec3(0f, 0f, 0f)
        var normal = Vec3(0f, 0f, 0f)
        var radius = 0f

        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            isShown = true
            this.center = center
            this.normal = normal
            this.radius = radius
            assertEquals(1f, (right cross up) dot normal, 0.01f)
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) = Unit

        override fun hide() {
            isShown = false
        }
    }

    private val space = ViewSpace(2f, 4f)
    private val lights = LightBatch()
    private val white = LightColor(1f, 1f, 1f)
    private val ring = FakeModel()
    private val finger = FakeModel()
    private var time = 0f

    private fun hand(gap: Float) = HandInSpace(
        HandPose(
            HandGesture.TWO_FINGERS, ViewPoint(0.5f, 0.5f), ViewPoint(0.5f, 0.3f), ViewPoint(0.5f + gap, 0.3f),
            ViewPoint(0.5f, 0.42f), 0.15f, up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
        ),
        space
    )

    private fun FingerSpin.run(frames: Int, hand: HandInSpace?) = repeat(frames) {
        time += STEP
        lights.clear()
        update(EffectFrame(time, STEP, hand, hand?.let { HandGesture.TWO_FINGERS }, space, CameraMesh()), lights)
    }

    /** How far the ring turns in one frame, seen from above. Below 0 it turns the other way. */
    private fun turnOf(spin: FingerSpin, hand: HandInSpace): Float {
        spin.run(40, hand)
        val before = ring.normal
        spin.run(1, hand)
        return before.z * ring.normal.x - before.x * ring.normal.z
    }

    @Test
    fun `the ring sits at the fingertip and goes with it`() {
        val spin = FingerSpin(ring, finger, Spin(radius = 0.3f, colors = white to white))
        val hand = hand(gap = 0.2f)
        spin.run(30, hand)
        assertTrue(ring.isShown && finger.isShown && lights.shapeCount > 0)
        assertTrue((ring.center - hand.indexTip).length < hand.size * 0.2f)
        assertEquals(0.3f * hand.size, ring.radius, 0.01f)
        spin.run(30, hand = null)
        assertFalse(ring.isShown || finger.isShown || lights.shapeCount > 0)
    }

    @Test
    fun `the two rings turn against each other`() {
        val spin = Spin(radius = 0.3f, colors = white to white)
        val index = turnOf(FingerSpin(ring, finger, spin), hand(gap = 0.2f))
        val middle = turnOf(FingerSpin(ring, finger, spin, isMiddle = true), hand(gap = 0.2f))
        assertTrue("$index $middle", index > 0.02f && middle < -0.02f)
    }

    @Test
    fun `two rings make room for each other`() {
        val spin = FingerSpin(ring, finger, Spin(radius = 0.3f, colors = white to white), isTwin = true)
        spin.run(30, hand(gap = 0.3f))
        val apart = ring.radius
        spin.run(30, hand(gap = 0.06f))
        assertTrue("$apart ${ring.radius}", ring.radius < apart * 0.7f && ring.radius > 0f)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
