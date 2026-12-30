package com.phamthang.base.engine.render.character

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.graphics.createBitmap
import com.bumptech.glide.gifdecoder.GifDecoder
import com.bumptech.glide.gifdecoder.StandardGifDecoder
import com.bumptech.glide.load.engine.bitmap_recycle.BitmapPoolAdapter
import com.bumptech.glide.load.resource.gif.GifBitmapProvider
import java.io.File
import java.io.IOException
import kotlin.math.ceil
import kotlin.math.sqrt

/**
 * Where the pictures of an animation are in its sheet, and when to show them. The sheet goes from 0 to 1, to
 * the right and down.
 *
 * @property cell side of one picture in the sheet
 * @property feet how far down in a picture the character stands, from 0 to 1
 * @property middle how far to the right in a picture its middle is, from 0 to 1
 */
internal class SheetLayout(
    private val columns: Int,
    val cell: Float,
    private val frameMillis: List<Int>,
    val feet: Float,
    val middle: Float
) {
    private val totalMillis = frameMillis.sum().coerceAtLeast(1)

    fun frameAt(millis: Long): Int {
        var left = millis % totalMillis
        frameMillis.forEachIndexed { index, length ->
            left -= length
            if (left < 0) return index
        }
        return 0
    }

    fun left(frame: Int): Float = frame % columns / columns.toFloat()

    fun top(frame: Int): Float = frame / columns / columns.toFloat()
}

/** All pictures of an animated GIF side by side, so that they fit in one texture. */
internal class CharacterSheet(val bitmap: Bitmap, val layout: SheetLayout) {

    companion object {
        /** A power of two, which all phones can make smaller versions of. */
        private const val SIDE = 1024
        private const val MAX_FRAMES = 64

        /** Many GIFs say 0 for "as fast as usual". */
        private const val USUAL_MILLIS = 100

        /** Takes a while, so do not call it on the main thread or while drawing. */
        fun read(file: File): CharacterSheet {
            val decoder = StandardGifDecoder(GifBitmapProvider(BitmapPoolAdapter()))
            try {
                val status = decoder.read(file.readBytes())
                val frames = decoder.frameCount.coerceAtMost(MAX_FRAMES)
                if (status != GifDecoder.STATUS_OK || frames < 1) throw IOException("Cannot read $file as a GIF")
                return draw(decoder, frames, file)
            } finally {
                decoder.clear()
            }
        }

        private fun draw(decoder: GifDecoder, frames: Int, file: File): CharacterSheet {
            val columns = ceil(sqrt(frames.toFloat())).toInt()
            // Every picture has a place of the same size, and fills it only as far as it has pixels for.
            val place = SIDE / columns
            val side = minOf(place, maxOf(decoder.width, decoder.height))
            val sheet = createBitmap(SIDE, SIDE)
            val canvas = Canvas(sheet)
            val paint = Paint(Paint.FILTER_BITMAP_FLAG)
            val outline = Outline(side)
            for (frame in 0 until frames) {
                decoder.advance()
                val picture = decoder.nextFrame ?: throw IOException("Cannot read picture $frame of $file")
                val left = (frame % columns * place).toFloat()
                val top = (frame / columns * place).toFloat()
                val scale = side / maxOf(picture.width, picture.height).toFloat()
                val width = picture.width * scale
                val height = picture.height * scale
                val x = left + (side - width) / 2
                val y = top + side - height
                canvas.drawBitmap(picture, null, RectF(x, y, x + width, y + height), paint)
                outline.add(sheet, left.toInt(), top.toInt())
            }
            val millis = List(frames) { decoder.getDelay(it).takeIf { delay -> delay > 0 } ?: USUAL_MILLIS }
            val layout = SheetLayout(columns, side / SIDE.toFloat(), millis, outline.feet, outline.middle)
            return CharacterSheet(sheet, layout)
        }
    }

    /** Finds what all pictures cover together. The transparent edge is different for every character. */
    private class Outline(private val side: Int) {
        private val pixels = IntArray(side * side)
        private var left = side
        private var right = -1
        private var bottom = -1

        val feet: Float get() = if (bottom < 0) 1f else (bottom + 1) / side.toFloat()
        val middle: Float get() = if (right < 0) 0.5f else (left + right + 1) / 2f / side

        fun add(sheet: Bitmap, x: Int, y: Int) {
            sheet.getPixels(pixels, 0, side, x, y, side, side)
            for (index in pixels.indices) {
                if (pixels[index] ushr 24 < SOLID) continue
                val column = index % side
                if (column < left) left = column
                if (column > right) right = column
                bottom = maxOf(bottom, index / side)
            }
        }
    }
}

private const val SOLID = 128
