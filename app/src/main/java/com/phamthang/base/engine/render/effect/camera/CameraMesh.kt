package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.ViewSpace
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.Outline
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/** One corner of a piece of the camera image: where it goes, and the place in the image that it shows. */
class MeshPoint(val x: Float, val y: Float, val fromX: Float, val fromY: Float, val shade: Float = 1f)

/** A circle in which the camera image stands still. A new [shot] takes a new picture. */
data class Still(val shot: Int, val center: Vec3, val radius: Float, val amount: Float)

/**
 * Bends, cuts and darkens the camera image behind the effects of one frame.
 *
 * The image lies on a grid. Bending moves the places in the image that the points of the grid show, so
 * it costs the GPU next to nothing. On top of the grid lie loose pieces of the image.
 *
 * Coordinates are those of the scene, as in [LightBatch]. Bends of the same frame add up, and the shadows
 * that are drawn after them follow them.
 */
class CameraMesh(val columns: Int = 36, val rows: Int = 64, val pieceCapacity: Int = MAX_TRIANGLES) {

    /** Two values per point of the grid: how far from its own place the image is read. */
    private val offsets = FloatArray((columns + 1) * (rows + 1) * 2)

    /**
     * Five values per corner: x and y from -1 to 1, the place in the image, and the shade. The image reaches from
     * 0 to 1, and beyond its edges it goes on as in a mirror.
     */
    val pieces = FloatArray(pieceCapacity * 3 * FLOATS_PER_POINT)
    var pieceFloats = 0
        private set

    var space = ViewSpace(1f, 1f)
        private set

    var still: Still? = null

    /** The style that all of the image is drawn in, or null for the usual one. */
    var look: CameraLook? = null

    /** False while the camera image is shown as it is. */
    var isBent = false
        private set
    val isPlain: Boolean get() = !isBent && pieceFloats == 0 && still == null && look == null

    /** Starts a new frame with the camera image as it is. */
    fun clear(space: ViewSpace) {
        this.space = space
        if (isBent) offsets.fill(0f)
        isBent = false
        pieceFloats = 0
        still = null
        look = null
    }

    /**
     * Draws the image within [radius] towards the middle, like a hole that sucks it in.
     *
     * @param amount how strongly, where 0 does nothing. Below 0 it magnifies the image instead, down to -1.
     * @param twist how far the middle turns, in radians
     */
    fun pull(center: Vec3, radius: Float, amount: Float, twist: Float = 0f) {
        // Worked out for a few distances and mixed in between, as big pulls visit thousands of points.
        for (index in 0..TURNS) {
            val near = 1f - index / TURNS.toFloat()
            val force = near * near
            turns[2 * index] = cos(twist * force) * (1f + amount * force)
            turns[2 * index + 1] = sin(twist * force) * (1f + amount * force)
        }
        bend(center, radius) { x, y, square ->
            val place = square * TURNS
            val index = place.toInt().coerceAtMost(TURNS - 1)
            val part = place - index
            val c = turns[2 * index] + (turns[2 * index + 2] - turns[2 * index]) * part
            val s = turns[2 * index + 1] + (turns[2 * index + 3] - turns[2 * index + 1]) * part
            move(x * c - y * s - x, x * s + y * c - y)
        }
    }

    private val turns = FloatArray(2 * (TURNS + 1))

    /** Lifts the image along a circle, like a wave on water. [height] is how far it shifts. */
    fun ripple(center: Vec3, radius: Float, halfWidth: Float, height: Float) =
        bend(center, radius + halfWidth, within = radius - halfWidth) { x, y, square ->
            val distance = sqrt(square) * (radius + halfWidth)
            val place = (distance - radius) / halfWidth
            if (place > -1f && distance > 1e-4f) {
                val near = 1f - place * place
                val shift = 2.6f * height * place * near * near / distance
                move(-x * shift, -y * shift)
            }
        }

    /** Drags the image within [radius] along, as a finger drags wet paint. */
    fun push(center: Vec3, radius: Float, way: Vec3) = bend(center, radius) { _, _, square ->
        val near = 1f - square
        move(-way.x * near * near, -way.y * near * near)
    }

    /** Shifts the whole image. */
    fun shake(way: Vec3) {
        if (way.x == 0f && way.y == 0f) return
        isBent = true
        for (index in offsets.indices step 2) {
            offsets[index] -= way.x
            offsets[index + 1] -= way.y
        }
    }

    private var at = 0

    private fun move(x: Float, y: Float) {
        offsets[at] += x * 0.6f
        offsets[at + 1] += y * 0.6f
    }

    /**
     * Visits the points of the grid within [radius], except for those closer than [within].
     *
     * @param visit gets their place seen from the middle, and the square of how far out they are, from 0 to 1
     */
    private inline fun bend(center: Vec3, radius: Float, within: Float = 0f, visit: (x: Float, y: Float, square: Float) -> Unit) {
        if (radius <= 0f || !center.x.isFinite() || !center.y.isFinite()) return
        isBent = true
        val cellX = space.width / columns
        val cellY = space.height / rows
        val left = center.x + space.width / 2
        val bottom = center.y + space.height / 2
        val fromColumn = ((left - radius) / cellX).toInt().coerceIn(0, columns)
        val toColumn = ((left + radius) / cellX + 1f).toInt().coerceIn(0, columns)
        val fromRow = ((bottom - radius) / cellY).toInt().coerceIn(0, rows)
        val toRow = ((bottom + radius) / cellY + 1f).toInt().coerceIn(0, rows)
        val outer = radius * radius
        val inner = if (within > 0f) within * within else 0f
        for (row in fromRow..toRow) {
            val y = row * cellY - bottom
            if (y * y >= outer) continue
            for (column in fromColumn..toColumn) {
                val x = column * cellX - left
                val square = x * x + y * y
                if (square >= outer || square < inner) continue
                at = (row * (columns + 1) + column) * 2
                visit(x, y, square / outer)
            }
        }
    }

    /** The place in the image that is shown at a place on the screen. */
    fun sourceAt(x: Float, y: Float): Vec3 = Vec3(x + offsetAt(x, y, axis = 0), y + offsetAt(x, y, axis = 1), 0f)

    /** How far away the image is read at a place on the screen: across for [axis] 0, and up for 1. */
    private fun offsetAt(x: Float, y: Float, axis: Int): Float {
        if (!isBent) return 0f
        val gridX = ((x / space.width + 0.5f) * columns).coerceIn(0f, columns - 0.001f)
        val gridY = ((y / space.height + 0.5f) * rows).coerceIn(0f, rows - 0.001f)
        val column = gridX.toInt()
        val row = gridY.toInt()
        val partX = gridX - column
        val partY = gridY - row
        val first = (row * (columns + 1) + column) * 2 + axis
        val above = first + (columns + 1) * 2
        val low = offsets[first] * (1f - partX) + offsets[first + 2] * partX
        val high = offsets[above] * (1f - partX) + offsets[above + 2] * partX
        return low * (1f - partY) + high * partY
    }

    /** Lays a piece of the image on top. Its corners go around it, and it has no dents. */
    fun piece(corners: List<MeshPoint>) {
        for (index in 1 until corners.size - 1) triangle(corners[0], corners[index], corners[index + 1])
    }

    private fun triangle(a: MeshPoint, b: MeshPoint, c: MeshPoint) {
        if (pieceFloats + 3 * FLOATS_PER_POINT > pieces.size) return
        corner(a)
        corner(b)
        corner(c)
    }

    private fun corner(point: MeshPoint) {
        pieces[pieceFloats++] = point.x / space.width * 2f
        pieces[pieceFloats++] = point.y / space.height * 2f
        pieces[pieceFloats++] = point.fromX / space.width + 0.5f
        pieces[pieceFloats++] = point.fromY / space.height + 0.5f
        pieces[pieceFloats++] = point.shade
    }

    /**
     * Darkens a blot of the image. It is even inside and fades at its edge.
     *
     * @param soft the part of the radius that fades
     * @param reach how far the blot reaches in a direction. The angle is in radians, starting from the right.
     */
    fun shadow(center: Vec3, radius: Float, darkness: Float, soft: Float = 0.3f, points: Int = 28, reach: Outline = Outline.CIRCLE) {
        if (darkness <= 0f || radius <= 0f) return
        val shade = 1f - darkness
        val count = points.coerceAtMost(MOST_POINTS)
        // The middle, then an inner and an outer point for each direction.
        readBlot(0, center.x, center.y, shade)
        for (index in 0 until count) {
            val angle = index * 2 * PI.toFloat() / count
            val far = radius * reach.at(angle)
            val x = cos(angle) * far
            val y = sin(angle) * far
            readBlot(1 + 2 * index, center.x + x * (1f - soft), center.y + y * (1f - soft), shade)
            readBlot(2 + 2 * index, center.x + x, center.y + y, 1f)
        }
        for (index in 0 until count) {
            val inner = 1 + 2 * index
            val nextInner = 1 + 2 * ((index + 1) % count)
            blotTriangle(0, inner, nextInner)
            blotTriangle(inner, inner + 1, nextInner + 1)
            blotTriangle(inner, nextInner + 1, nextInner)
        }
    }

    /** The corners of a blot, as they go into [pieces]. */
    private val blot = FloatArray((1 + 2 * MOST_POINTS) * FLOATS_PER_POINT)

    private fun readBlot(point: Int, x: Float, y: Float, shade: Float) {
        val at = point * FLOATS_PER_POINT
        blot[at] = x / space.width * 2f
        blot[at + 1] = y / space.height * 2f
        blot[at + 2] = (x + offsetAt(x, y, axis = 0)) / space.width + 0.5f
        blot[at + 3] = (y + offsetAt(x, y, axis = 1)) / space.height + 0.5f
        blot[at + 4] = shade
    }

    private fun blotTriangle(a: Int, b: Int, c: Int) {
        if (pieceFloats + 3 * FLOATS_PER_POINT > pieces.size) return
        blotCorner(a)
        blotCorner(b)
        blotCorner(c)
    }

    private fun blotCorner(point: Int) {
        val from = point * FLOATS_PER_POINT
        blot.copyInto(pieces, pieceFloats, from, from + FLOATS_PER_POINT)
        pieceFloats += FLOATS_PER_POINT
    }

    /** Writes the grid as x, y, place in the image and shade of every point, row by row from the bottom left. */
    fun writeGrid(into: FloatArray) {
        var next = 0
        var offset = 0
        for (row in 0..rows) for (column in 0..columns) {
            val x = column / columns.toFloat()
            val y = row / rows.toFloat()
            into[next++] = x * 2f - 1f
            into[next++] = y * 2f - 1f
            into[next++] = x + offsets[offset++] / space.width
            into[next++] = y + offsets[offset++] / space.height
            into[next++] = 1f
        }
    }

    val gridFloats: Int get() = (columns + 1) * (rows + 1) * FLOATS_PER_POINT

    companion object {
        const val FLOATS_PER_POINT = 5
        const val MAX_TRIANGLES = 6_000
        private const val TURNS = 64
        private const val MOST_POINTS = 64
    }
}
