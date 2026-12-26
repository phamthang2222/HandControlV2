package com.phamthang.base.engine.camera

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReopenPolicyTest {

    private val policy = ReopenPolicy()

    @Test
    fun `waits longer each time and then gives up`() {
        assertEquals(listOf(500L, 1_000L, 2_000L, null), (1..4).map { policy.onFailure(it * 5_000L) })
    }

    @Test
    fun `starts over after the camera has worked for a while`() {
        repeat(4) { policy.onFailure(it * 5_000L) }
        assertNull(policy.onFailure(20_000L))
        assertEquals(500L, policy.onFailure(60_000L))
    }
}
