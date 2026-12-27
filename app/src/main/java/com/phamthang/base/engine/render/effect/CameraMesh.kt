package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.Vec3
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

    /** False while the camera image is shown as it is. */
    var isBent = false
        private set
    val isPlain: Boolean get() = !isBent && pieceFloats == 0 && still == null

    /** Starts a new frame with the camera image as it is. */
    fun clear(space: ViewSpace) {
        this.space = space
        if (isBent) offsets.fill(0f)
        isBent = false
        pieceFloats = 0
        still = null
    }

    /**
     * Draws the image within [radius] towards the middle, like a hole that sucks it in.
     *
     * @param amount how strongly, where 0 does nothing. Below 0 it magnifies the image instead, down to -1.
     * @param twist how far the middle turns, in radians
     */
    fun pull(center: Vec3, radius: Float, amount: Float, twist: Float = 0f) = bend(center, radius) { x, y, away ->
        val near = 1f - away * away
        val force = near * near
        val reach = 1f + amount * force
        val turn = twist * force
        val c = cos(turn) * reach
        val s = sin(turn) * reach
        move(x * c - y * s - x, x * s + y * c - y)
    }

    /** Lifts the image along a circle, like a wave on water. [height] is how far it shifts. */
    fun ripple(center: Vec3, radius: Float, halfWidth: Float, height: Float) =
        bend(center, radius + halfWidth) { x, y, away ->
            val distance = away * (radius + halfWidth)
            val place = (distance - radius) / halfWidth
            if (place > -1f && distance > 1e-4f) {
                val near = 1f - place * place
                val shift = 2.6f * height * place * near * near / distance
                move(-x * shift, -y * shift)
            }
        }

    /** Drags the image within [radius] along, as a finger drags wet paint. */
    fun push(center: Vec3, radius: Float, way: Vec3) = bend(center, radius) { _, _, away ->
        val near = 1f - away * away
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
        offsets[at] += x
        offsets[at + 1] += y
    }

    /** Visits the points of the grid within [radius], with their place seen from the middle and how far out they are. */
    private inline fun bend(center: Vec3, radius: Float, visit: (x: Float, y: Float, away: Float) -> Unit) {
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
        for (row in fromRow..toRow) {
            val y = row * cellY - bottom
            for (column in fromColumn..toColumn) {
                val x = column * cellX - left
                val square = x * x + y * y
                if (square >= radius * radius) continue
                at = (row * (columns + 1) + column) * 2
                visit(x, y, sqrt(square) / radius)
            }
        }
    }

    /** The place in the image that is shown at a place on the screen. */
    fun sourceAt(x: Float, y: Float): Vec3 {
        if (!isBent) return Vec3(x, y, 0f)
        val gridX = ((x / space.width + 0.5f) * columns).coerceIn(0f, columns - 0.001f)
        val gridY = ((y / space.height + 0.5f) * rows).coerceIn(0f, rows - 0.001f)
        val partX = gridX % 1f
        val partY = gridY % 1f
        val first = (gridY.toInt() * (columns + 1) + gridX.toInt()) * 2
        val above = first + (columns + 1) * 2
        fun mix(axis: Int): Float {
            val low = offsets[first + axis] * (1f - partX) + offsets[first + 2 + axis] * partX
            val high = offsets[above + axis] * (1f - partX) + offsets[above + 2 + axis] * partX
            return low * (1f - partY) + high * partY
        }
        return Vec3(x + mix(0), y + mix(1), 0f)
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
        fun point(index: Int, part: Float, light: Float): MeshPoint {
            val angle = index * 2 * PI.toFloat() / points
            val far = radius * reach.at(angle) * part
            val x = center.x + cos(angle) * far
            val y = center.y + sin(angle) * far
            return sourceAt(x, y).let { MeshPoint(x, y, it.x, it.y, light) }
        }
        val middle = sourceAt(center.x, center.y).let { MeshPoint(center.x, center.y, it.x, it.y, shade) }
        val inner = List(points) { point(it, 1f - soft, shade) }
        val outer = List(points) { point(it, 1f, 1f) }
        for (index in 0 until points) {
            val next = (index + 1) % points
            triangle(middle, inner[index], inner[next])
            triangle(inner[index], outer[index], outer[next])
            triangle(inner[index], outer[next], inner[next])
        }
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
    }
}
