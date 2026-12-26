package com.phamthang.base.domain.hand

import kotlin.math.abs
import kotlin.math.sqrt

/**
 * Finds where points of one camera frame are in the next, by comparing the small patches around them.
 * That is a hundred times quicker than looking for hands again. It is the method of Lucas and Kanade,
 * from the smallest picture to the largest.
 *
 * Not thread-safe: it reuses its buffers.
 */
class PointFlow {

    private val patch = FloatArray(SIDE * SIDE)
    private val slopeX = FloatArray(SIDE * SIDE)
    private val slopeY = FloatArray(SIDE * SIDE)
    private val seen = FloatArray(SIDE * SIDE)
    private val bordered = FloatArray((SIDE + 2) * (SIDE + 2))

    /** How far the last point moved, in pixels of the largest level. */
    var moveX = 0f
        private set
    var moveY = 0f
        private set

    /**
     * Follows one point, given in pixels of the largest level, and leaves the result in [moveX] and
     * [moveY].
     *
     * @param guessX how far it has probably moved
     * @return false if the point was lost, because there is too little to see or it changed too much
     */
    fun follow(from: LumaPyramid, to: LumaPyramid, x: Float, y: Float, guessX: Float, guessY: Float): Boolean {
        val smallest = LumaPyramid.LEVELS - 1
        var dx = guessX / (1 shl smallest)
        var dy = guessY / (1 shl smallest)
        var isFound = false
        for (level in smallest downTo 0) {
            val scale = 1f / (1 shl level)
            val px = (x + 0.5f) * scale - 0.5f
            val py = (y + 0.5f) * scale - 0.5f
            val target = to.levels[level]
            readPatch(from.levels[level], px, py)
            var xx = 0f
            var xy = 0f
            var yy = 0f
            for (i in patch.indices) {
                xx += slopeX[i] * slopeX[i]
                xy += slopeX[i] * slopeY[i]
                yy += slopeY[i] * slopeY[i]
            }
            val determinant = xx * yy - xy * xy
            val weakest = (xx + yy - sqrt((xx - yy) * (xx - yy) + 4 * xy * xy)) / 2 / patch.size
            isFound = weakest > MIN_TEXTURE
            if (isFound) {
                for (round in 0 until MAX_ROUNDS) {
                    val brighter = readSeen(target, px + dx, py + dy)
                    var ex = 0f
                    var ey = 0f
                    for (i in patch.indices) {
                        val error = seen[i] - brighter - patch[i]
                        ex += error * slopeX[i]
                        ey += error * slopeY[i]
                    }
                    val stepX = (xy * ey - yy * ex) / determinant
                    val stepY = (xy * ex - xx * ey) / determinant
                    dx += stepX
                    dy += stepY
                    if (abs(stepX) + abs(stepY) < CLOSE_ENOUGH) break
                }
            }
            if (level > 0) {
                dx *= 2
                dy *= 2
            }
        }
        moveX = dx
        moveY = dy
        if (!isFound || abs(dx - guessX) > MAX_SURPRISE || abs(dy - guessY) > MAX_SURPRISE) return false
        if (x + dx < 0 || y + dy < 0 || x + dx > to.width - 1 || y + dy > to.height - 1) return false
        val brighter = readSeen(to.levels[0], x + dx, y + dy)
        var difference = 0f
        for (i in patch.indices) difference += abs(seen[i] - brighter - patch[i])
        return difference / patch.size < MAX_DIFFERENCE
    }

    /** Reads the patch around a point, and how the brightness rises across it. */
    private fun readPatch(level: LumaPyramid.Level, x: Float, y: Float) {
        val side = SIDE + 2
        read(level, x, y, side, bordered)
        for (row in 0 until SIDE) {
            for (column in 0 until SIDE) {
                val center = (row + 1) * side + column + 1
                val i = row * SIDE + column
                patch[i] = bordered[center]
                slopeX[i] = (bordered[center + 1] - bordered[center - 1]) / 2
                slopeY[i] = (bordered[center + side] - bordered[center - side]) / 2
            }
        }
    }

    /** Returns how much brighter it is on average than [patch]: the exposure changes all the time. */
    private fun readSeen(level: LumaPyramid.Level, x: Float, y: Float): Float {
        read(level, x, y, SIDE, seen)
        var sum = 0f
        for (i in seen.indices) sum += seen[i] - patch[i]
        return sum / seen.size
    }

    /** Reads a square of [side] by [side] pixels around a point that may lie between pixels. */
    private fun read(level: LumaPyramid.Level, x: Float, y: Float, side: Int, into: FloatArray) {
        val pixels = level.pixels
        val left = x - side / 2
        val top = y - side / 2
        val firstColumn = floor(left)
        val firstRow = floor(top)
        val partX = left - firstColumn
        val partY = top - firstRow
        val lastColumn = level.width - 1
        val lastRow = level.height - 1
        var index = 0
        for (row in firstRow until firstRow + side) {
            val upper = row.coerceIn(0, lastRow) * level.width
            val lower = (row + 1).coerceIn(0, lastRow) * level.width
            var column = firstColumn.coerceIn(0, lastColumn)
            var a = pixels[upper + column].toInt() and 0xFF
            var c = pixels[lower + column].toInt() and 0xFF
            for (next in firstColumn + 1..firstColumn + side) {
                column = next.coerceIn(0, lastColumn)
                val b = pixels[upper + column].toInt() and 0xFF
                val d = pixels[lower + column].toInt() and 0xFF
                val above = a + (b - a) * partX
                val below = c + (d - c) * partX
                into[index++] = above + (below - above) * partY
                a = b
                c = d
            }
        }
    }

    private fun floor(value: Float): Int = kotlin.math.floor(value).toInt()

    private companion object {
        /** Width of a patch: about that of a finger in the largest level. */
        const val SIDE = 13
        const val MAX_ROUNDS = 6
        const val CLOSE_ENOUGH = 0.03f

        /** Below this, a patch is too even to tell where it went. */
        const val MIN_TEXTURE = 1f

        /** On a scale of 256. */
        const val MAX_DIFFERENCE = 18f

        /** In pixels of the largest level. */
        const val MAX_SURPRISE = 40f
    }
}
