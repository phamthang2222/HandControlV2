package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.ViewSpace
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CameraMeshTest {

    private val center = Vec3(0f, 0f, 0f)
    private val mesh = CameraMesh(columns = 8, rows = 16).apply { clear(ViewSpace(2f, 4f)) }

    /** Where the image comes from at a place of the grid, and where that place is, both from 0 to 1. */
    private fun grid(): List<Pair<Pair<Float, Float>, Pair<Float, Float>>> {
        val floats = FloatArray(mesh.gridFloats).also(mesh::writeGrid)
        return floats.toList().chunked(CameraMesh.FLOATS_PER_POINT) { (x, y, u, v) ->
            ((x + 1) / 2 to (y + 1) / 2) to (u to v)
        }
    }

    @Test
    fun `shows the image as it is while nothing bends it`() {
        assertTrue(mesh.isPlain)
        for ((place, source) in grid()) {
            assertEquals(place.first, source.first, 0.0001f)
            assertEquals(place.second, source.second, 0.0001f)
        }
    }

    @Test
    fun `pulls the image towards a place and leaves the rest alone`() {
        mesh.pull(center, radius = 0.8f, amount = 0.6f)
        assertFalse(mesh.isPlain)
        val near = mesh.sourceAt(0.3f, 0f)
        assertTrue("${near.x}", near.x > 0.3f)
        val far = mesh.sourceAt(0.5f, 1.5f)
        assertEquals(0.5f, far.x, 0.0001f)
        assertEquals(1.5f, far.y, 0.0001f)
    }

    @Test
    fun `is plain again when it is cleared`() {
        mesh.push(center, 1f, Vec3(0.2f, 0f, 0f))
        mesh.shadow(center, 0.5f, darkness = 0.8f)
        assertFalse(mesh.isPlain)
        assertTrue(mesh.pieceFloats > 0)
        mesh.clear(ViewSpace(2f, 4f))
        assertTrue(mesh.isPlain)
        assertEquals(0, mesh.pieceFloats)
    }

    @Test
    fun `ignores pieces that do not fit`() {
        val small = CameraMesh(columns = 2, rows = 2, pieceCapacity = 10).apply { clear(ViewSpace(2f, 4f)) }
        repeat(5) { small.shadow(center, 0.5f, darkness = 0.5f) }
        assertEquals(10 * 3 * CameraMesh.FLOATS_PER_POINT, small.pieceFloats)
    }
}
