package com.phamthang.base.domain.hand

import org.junit.Assert.assertEquals
import org.junit.Test

class ImageTurnTest {

    @Test
    fun `turns points back to where they were`() {
        for (rotation in listOf(0, 90, 180, 270)) {
            for (isMirrored in listOf(false, true)) {
                val turn = ImageTurn(rotation, isMirrored)
                val sensor = turn.toSensor(0.2f, 0.7f)
                val upright = turn.toUpright(sensor.x, sensor.y)
                assertEquals("$turn", 0.2f, upright.x, 1e-6f)
                assertEquals("$turn", 0.7f, upright.y, 1e-6f)
            }
        }
    }

    /** Both have to agree on where a pixel goes. */
    @Test
    fun `turns points like the converter turns pictures`() {
        for (rotation in listOf(0, 90, 180, 270)) {
            for (isMirrored in listOf(false, true)) {
                val data = ByteArray(8 * 6 * 3 / 2) { 128.toByte() }
                data[1 * 8 + 5] = 0
                val image = FrameConverter(maxSide = 8).convert(CameraFrame(data, 8, 6, rotation, isMirrored))
                val dark = image.pixels.indices.minBy { image.pixels[it] and 0xFF }
                val upright = ImageTurn(rotation, isMirrored).toUpright(5.5f / 8, 1.5f / 6)
                assertEquals("$rotation $isMirrored", dark % image.width, (upright.x * image.width).toInt())
                assertEquals("$rotation $isMirrored", dark / image.width, (upright.y * image.height).toInt())
            }
        }
    }
}
