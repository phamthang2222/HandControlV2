package com.phamthang.base.engine.render

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.camera.CameraLook
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CameraMeshQueueTest {

    private val mesh = CameraMesh(columns = 2, rows = 2)
    private val queue = CameraMeshQueue(mesh.columns, mesh.rows, mesh.pieceCapacity)

    /** Adds a frame that can be told by its number of triangles. */
    private fun add(blots: Int) {
        mesh.clear(ViewSpace(2f, 4f))
        repeat(blots) { mesh.shadow(Vec3(0f, 0f, 0f), 1f, darkness = 0.5f, points = 4) }
        queue.add(mesh)
    }

    private fun blots() = queue.current?.let { it.pieceVertices / (4 * 3 * 3) }

    @Test
    fun `waits for the light of the same frame`() {
        add(1)
        assertNull(queue.current)
        queue.advance(1)
        assertEquals(1, blots())
        add(2)
        add(3)
        assertEquals(1, blots())
        queue.advance(1)
        assertEquals(2, blots())
    }

    @Test
    fun `catches up when frames of light got lost`() {
        repeat(5) { add(it + 1) }
        queue.advance(1)
        assertEquals(3, blots())
        queue.advance(9)
        assertEquals(5, blots())
    }

    @Test
    fun `places a style in the view`() {
        mesh.clear(ViewSpace(2f, 4f))
        mesh.look = CameraLook(CameraLook.Style.INK, Vec3(0.5f, -1f, 0f), amount = 1f, hole = 0.5f)
        queue.add(mesh)
        queue.advance(1)
        val look = requireNotNull(queue.current?.look)
        assertEquals(0.75f, look.center.x, 1e-4f)
        assertEquals(0.25f, look.center.y, 1e-4f)
        assertEquals(0.25f, look.hole, 1e-4f)
        add(1)
        queue.advance(1)
        assertNull(queue.current?.look)
    }

    @Test
    fun `has nothing to draw while the image is plain`() {
        add(1)
        queue.advance(1)
        assertNotNull(queue.current)
        add(0)
        queue.advance(1)
        assertNull(queue.current)
    }
}
