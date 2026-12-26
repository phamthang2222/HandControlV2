package com.phamthang.base.engine.render.scene

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolutionGovernorTest {

    private val governor = ResolutionGovernor()

    /** @return how many of the frames were measured */
    private fun run(frames: Int, millis: (Int) -> Float): Int {
        var measured = 0
        repeat(frames) { if (governor.nextFrame()) governor.onMeasured(millis(measured++)) }
        return measured
    }

    @Test
    fun `a fast phone keeps full resolution and is rarely measured`() {
        assertEquals(6, run(300) { 5f })
        assertEquals(1f, governor.scale, 0f)
    }

    @Test
    fun `a slow phone goes down step by step, but not without end`() {
        run(12) { 40f }
        assertEquals(0.8f, governor.scale, 1e-4f)
        run(300) { 40f }
        assertEquals(0.5f, governor.scale, 0f)
    }

    @Test
    fun `a single slow frame does not matter`() {
        run(300) { if (it % 3 == 0) 60f else 5f }
        assertEquals(1f, governor.scale, 0f)
    }

    @Test
    fun `another scene starts at full resolution`() {
        run(300) { 40f }
        governor.reset()
        assertTrue(governor.scale == 1f)
    }
}
