package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.domain.template.TemplateKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneGeometryTest {

    private val corners = listOf(
        ViewPoint(0.1f, 0.7f), ViewPoint(0.9f, 0.65f), ViewPoint(0.8f, 0.4f), ViewPoint(0.2f, 0.45f)
    )

    private fun PlaneMap.map(point: ViewPoint) =
        ViewPoint(point.x * scaleX + offsetX, point.y * scaleY + offsetY)

    @Test
    fun `the frame always lies within the texture of a window`() {
        val shapes = listOf(corners, corners.map { ViewPoint(0.4f + it.x * 0.1f, it.y) }, corners.map { ViewPoint(it.x, it.x) })
        for (shape in shapes) {
            val map = SceneGeometry.of(TemplateKind.HAND_TRACKING, shape, ASPECT).viewToTexture
            assertTrue(shape.map { map.map(it) }.all { it.x in 0f..1f && it.y in 0f..1f })
        }
    }

    @Test
    fun `a window is not stretched`() {
        val toView = SceneGeometry.of(TemplateKind.HAND_TRACKING, corners, ASPECT).toView
        assertEquals(toView.scaleX * ASPECT, toView.scaleY, 1e-5f)
    }

    @Test
    fun `a reversed scene covers the whole view`() {
        val map = SceneGeometry.of(TemplateKind.REVERSE_EFFECTS, corners, ASPECT).viewToTexture
        for (corner in listOf(ViewPoint(0f, 0f), ViewPoint(1f, 1f))) {
            assertEquals(corner.x, map.map(corner).x, 1e-5f)
            assertEquals(corner.y, map.map(corner).y, 1e-5f)
        }
    }

    private companion object {
        const val ASPECT = 0.46f
    }
}
