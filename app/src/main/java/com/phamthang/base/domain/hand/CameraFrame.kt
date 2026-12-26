package com.phamthang.base.domain.hand

/** A raw camera frame. [data] is reused by the camera and is only valid during the callback. */
class CameraFrame(
    /** NV21: a full-size plane of brightness, then a half-size plane of V and U pairs. */
    val data: ByteArray,
    val width: Int,
    val height: Int,
    /** Clockwise turn that makes the image upright: 0, 90, 180 or 270. */
    val rotation: Int,
    /** True if the preview shows this camera like a mirror. */
    val isMirrored: Boolean
)

/** How the image of the sensor is turned, and then mirrored, to look like the preview. */
data class ImageTurn(val rotation: Int, val isMirrored: Boolean) {

    /** True if the width of the sensor image is the height of the preview. */
    val isSideways: Boolean get() = rotation % 180 != 0

    /** All coordinates go from 0 to 1, to the right and down. */
    fun toUpright(x: Float, y: Float): ViewPoint {
        val upright = when (rotation) {
            90 -> ViewPoint(1 - y, x)
            180 -> ViewPoint(1 - x, 1 - y)
            270 -> ViewPoint(y, 1 - x)
            else -> ViewPoint(x, y)
        }
        return if (isMirrored) ViewPoint(1 - upright.x, upright.y) else upright
    }

    fun toSensor(x: Float, y: Float): ViewPoint {
        val seenX = if (isMirrored) 1 - x else x
        return when (rotation) {
            90 -> ViewPoint(y, 1 - seenX)
            180 -> ViewPoint(1 - seenX, 1 - y)
            270 -> ViewPoint(1 - y, seenX)
            else -> ViewPoint(seenX, y)
        }
    }
}

/** An upright ARGB image that looks like the preview. */
class UprightImage(val pixels: IntArray, val width: Int, val height: Int)

/**
 * Turns camera frames upright, mirrors them if needed and scales them down, all in one pass.
 * The returned image is reused by the next call.
 */
class FrameConverter(private val maxSide: Int) {

    private var image = UprightImage(IntArray(0), 0, 0)

    // Where the pixels of a column are in the frame. Their row adds the same to all of them.
    private var lumaColumns = IntArray(0)
    private var chromaColumns = IntArray(0)

    fun convert(frame: CameraFrame): UprightImage {
        val turn = ImageTurn(frame.rotation, frame.isMirrored)
        val fullWidth = if (turn.isSideways) frame.height else frame.width
        val fullHeight = if (turn.isSideways) frame.width else frame.height
        val scale = minOf(1f, maxSide / maxOf(fullWidth, fullHeight).toFloat())
        val width = (fullWidth * scale).toInt()
        val height = (fullHeight * scale).toInt()
        if (image.width != width || image.height != height) {
            image = UprightImage(IntArray(width * height), width, height)
            lumaColumns = IntArray(width)
            chromaColumns = IntArray(width)
        }
        for (x in 0 until width) {
            val seenX = x * fullWidth / width
            val fullX = if (frame.isMirrored) fullWidth - 1 - seenX else seenX
            val isBackwards = frame.rotation == 90 || frame.rotation == 180
            val position = if (isBackwards) fullWidth - 1 - fullX else fullX
            lumaColumns[x] = if (turn.isSideways) position * frame.width else position
            chromaColumns[x] = if (turn.isSideways) (position shr 1) * frame.width else position and 1.inv()
        }
        for (y in 0 until height) {
            val fullY = y * fullHeight / height
            val isBackwards = frame.rotation == 180 || frame.rotation == 270
            val position = if (isBackwards) fullHeight - 1 - fullY else fullY
            val luma = if (turn.isSideways) position else position * frame.width
            val chroma = frame.width * frame.height +
                if (turn.isSideways) position and 1.inv() else (position shr 1) * frame.width
            convertRow(frame.data, luma, chroma, y * width)
        }
        return image
    }

    private fun convertRow(data: ByteArray, lumaRow: Int, chromaRow: Int, start: Int) {
        val pixels = image.pixels
        for (x in lumaColumns.indices) {
            val luma = data[lumaRow + lumaColumns[x]].toInt() and 0xFF
            val chroma = chromaRow + chromaColumns[x]
            val v = (data[chroma].toInt() and 0xFF) - 128
            val u = (data[chroma + 1].toInt() and 0xFF) - 128
            // Full-range BT.601 in 10-bit fixed point.
            val red = (luma + (1436 * v shr 10)).coerceIn(0, 255)
            val green = (luma - (352 * u + 731 * v shr 10)).coerceIn(0, 255)
            val blue = (luma + (1815 * u shr 10)).coerceIn(0, 255)
            pixels[start + x] = (0xFF shl 24) or (red shl 16) or (green shl 8) or blue
        }
    }
}
