package com.phamthang.base.engine.render

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PictureTurnTest {

    private val turn = PictureTurn()

    @Test
    fun `a photo is upside down and a video is not, with both lenses`() {
        for (preview in listOf(BACK_LENS, FRONT_LENS)) {
            turn.onPreview(preview)

            assertTrue(turn.isUpsideDown(photoOf(preview)))
            assertFalse(turn.isUpsideDown(preview))
        }
    }

    @Test
    fun `turning the matrix of a photo over gives the one of the preview`() {
        for (preview in listOf(BACK_LENS, FRONT_LENS)) {
            assertArrayEquals(preview, photoOf(preview).turnedOver(), 1e-6f)
        }
    }

    /** What CameraView does for a photo: v becomes 1 - v before the matrix of the preview. */
    private fun photoOf(preview: FloatArray): FloatArray {
        val flip = matrix(1f, 0f, 0f, -1f, 0f, 1f)
        return FloatArray(16) { index ->
            (0 until 4).sumOf { (preview[it * 4 + index % 4] * flip[index / 4 * 4 + it]).toDouble() }.toFloat()
        }
    }

    private companion object {
        /** Camera images lie on their side, and 80% of the width fits in the view. */
        val BACK_LENS = matrix(0f, -0.8f, -1f, 0f, 1f, 0.9f)
        val FRONT_LENS = matrix(0f, -0.8f, 1f, 0f, 0f, 0.9f)

        /** Column by column: where x goes, where y goes, and the offset. */
        fun matrix(xx: Float, xy: Float, yx: Float, yy: Float, dx: Float, dy: Float) = floatArrayOf(
            xx, xy, 0f, 0f,
            yx, yy, 0f, 0f,
            0f, 0f, 1f, 0f,
            dx, dy, 0f, 1f
        )
    }
}
