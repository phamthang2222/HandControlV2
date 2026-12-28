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
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FloatersTest {

    private class FakeModel : EffectModel {
        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            for (axis in listOf(right, up, normal)) assertEquals(1f, axis.length, 0.01f)
            assertEquals(0f, right dot up, 0.01f)
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) = Unit
        override fun hide() = Unit
    }

    private val space = ViewSpace(2f, 4f)
    private val fist = HandInSpace(
        HandPose(
            HandGesture.FIST, ViewPoint(0.5f, 0.5f), ViewPoint(0.5f, 0.4f), ViewPoint(0.6f, 0.4f), ViewPoint(0.5f, 0.47f), 0.12f,
            up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
        ),
        space
    )
    private val camera = CameraMesh()
    private var time = 0f

    private fun Floaters.run(seconds: Float, hand: HandInSpace?, step: Float = 1 / 30f, isChosen: Boolean = true) =
        repeat((seconds / step).toInt()) {
            time += step
            update(EffectFrame(time, step, hand, HandGesture.FIST, space, camera, isChosen = isChosen), hand, level = 1f)
        }

    private fun floaters(drift: Drift = Drift(size = 0.4f)) = Floaters(List(COUNT) { FakeModel() }, Random(4), drift)

    /** How far the furthest one is from the fist, in palm lengths. */
    private fun Floaters.reach() = shown.maxOf { (it.center - fist.center).length } / fist.size

    @Test
    fun `a fist gathers them and lets them spread over the screen`() {
        val floaters = floaters()
        floaters.run(2f, fist)
        assertEquals(COUNT, floaters.shown.size)
        assertTrue("${floaters.reach()}", floaters.reach() < 2f)
        floaters.release(fist, space)
        floaters.run(3f, hand = null)
        assertEquals(COUNT, floaters.shown.size)
        assertTrue(floaters.shown.maxOf { it.center.y } > space.height * 0.2f)
        assertTrue(floaters.shown.minOf { it.center.y } < -space.height * 0.2f)
        assertTrue(floaters.shown.maxOf { it.center.x } > space.width * 0.15f)
        assertTrue(floaters.shown.minOf { it.center.x } < -space.width * 0.15f)
        assertTrue(floaters.shown.all { it.center.length < space.height })
    }

    @Test
    fun `they float for more than five seconds and then leave`() {
        val floaters = floaters()
        floaters.run(2f, fist)
        floaters.release(fist, space)
        floaters.run(5.4f, hand = null)
        assertEquals(COUNT, floaters.shown.size)
        floaters.run(3f, hand = null)
        assertEquals(0, floaters.shown.size)
    }

    @Test
    fun `a new fist calls them back`() {
        val floaters = floaters()
        floaters.run(2f, fist)
        floaters.release(fist, space)
        floaters.run(3f, hand = null)
        val spread = floaters.reach()
        floaters.run(1.5f, fist)
        assertEquals(COUNT, floaters.shown.size)
        assertTrue("$spread ${floaters.reach()}", floaters.reach() < 2f && spread > 3f)
    }

    @Test
    fun `they go at once when the fist is lost or another effect is chosen`() {
        val lost = floaters()
        lost.run(2f, fist)
        lost.run(0.5f, hand = null)
        assertEquals(0, lost.shown.size)
        val left = floaters()
        left.run(2f, fist)
        left.release(fist, space)
        left.run(2f, hand = null)
        left.run(0.5f, hand = null, isChosen = false)
        assertEquals(0, left.shown.size)
    }

    @Test
    fun `long frames do not throw them off the screen`() {
        val floaters = floaters(Drift(size = 0.4f, sway = 0.5f, bob = 0.3f, stride = 0.1f, isAimed = true, isUpsideDown = true))
        floaters.run(3f, fist, step = 0.5f)
        floaters.release(fist, space)
        floaters.run(4f, hand = null, step = 0.5f)
        assertEquals(COUNT, floaters.shown.size)
        assertTrue(floaters.shown.all { it.center.length < space.height })
    }

    @Test
    fun `every way to circle a fist gets closer as the charge fills`() {
        for (gather in listOf(Orbit.TILTED, Orbit.WHEEL, Orbit.ATOM, Orbit.COLUMN, Orbit.SPIRAL)) {
            fun reach(full: Float) = (0 until COUNT).map { gather(Seat(it, COUNT), full, 3f) }.maxOf { Vec3(it.x, it.y, 0f).length }
            assertTrue(reach(1f) < reach(0f))
            assertTrue(reach(1f) in 0.8f..2.6f)
        }
    }

    private companion object {
        const val COUNT = 8
    }
}
