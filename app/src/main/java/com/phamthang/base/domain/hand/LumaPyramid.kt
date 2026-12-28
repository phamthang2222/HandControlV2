package com.phamthang.base.domain.hand

/**
 * The brightness of a camera frame in three sizes, each half as large as the one before. It is as the
 * sensor sees it: neither turned upright nor mirrored, which makes it quick to read.
 */
class LumaPyramid(private val frameWidth: Int, private val frameHeight: Int) {

    class Level(val width: Int, val height: Int) {
        val pixels = ByteArray(width * height)
    }

    /** One pixel of the largest level stands for this many pixels of the frame, in both directions. */
    private val step = (maxOf(frameWidth, frameHeight) / MAX_SIDE).coerceAtLeast(1)

    /** From large to small. */
    val levels: List<Level> = List(LEVELS) { level ->
        Level(
            width = (frameWidth / step shr level).coerceAtLeast(1),
            height = (frameHeight / step shr level).coerceAtLeast(1)
        )
    }

    val width: Int get() = levels[0].width
    val height: Int get() = levels[0].height

    fun longSide(): Int = maxOf(width, height)

    fun fits(frame: CameraFrame): Boolean = frame.width == frameWidth && frame.height == frameHeight

    fun read(frame: CameraFrame) {
        shrink(frame.data, frameWidth, step, levels[0])
        for (level in 1 until LEVELS) shrink(levels[level - 1].pixels, levels[level - 1].width, 2, levels[level])
    }

    /** Averages four pixels of each square of [step] pixels, which is enough against noise. */
    private fun shrink(source: ByteArray, sourceWidth: Int, step: Int, target: Level) {
        val near = step / 4
        val far = step - 1 - near
        val pixels = target.pixels
        var index = 0
        for (y in 0 until target.height) {
            var upper = (y * step + near) * sourceWidth + near
            var lower = (y * step + far) * sourceWidth + near
            val across = far - near
            for (x in 0 until target.width) {
                val sum = (source[upper].toInt() and 0xFF) + (source[upper + across].toInt() and 0xFF) +
                    (source[lower].toInt() and 0xFF) + (source[lower + across].toInt() and 0xFF)
                pixels[index++] = (sum + 2 shr 2).toByte()
                upper += step
                lower += step
            }
        }
    }

    companion object {
        const val LEVELS = 3
        private const val MAX_SIDE = 320
    }
}
