package com.phamthang.base.engine.render.character

import com.phamthang.base.engine.render.character.CharacterPicture.Kind
import kotlin.math.cos
import kotlin.math.sin

/**
 * Collects the shapes of a [CharacterPicture]. What is added later is in front.
 *
 * All lengths are relative to the height of the view, and y points up.
 */
internal class PictureBuilder {

    /** Reused, so that it only grows a few times. */
    private var vertices = FloatArray(INITIAL_FLOATS)
    private var used = 0
    private var aspect = 1f
    private val parts = mutableListOf<CharacterPicture.Part>()

    // The part that is open.
    private var kind = Kind.TRAIL
    private var texture = 0
    private var first = 0

    /** @param aspect width divided by height of the view */
    fun start(aspect: Float) {
        this.aspect = aspect
        used = 0
        first = 0
        parts.clear()
    }

    /** Null if nothing was added. */
    fun build(seconds: Float): CharacterPicture? {
        closePart()
        return if (parts.isEmpty()) null else CharacterPicture(vertices.copyOf(used), parts.toList(), seconds)
    }

    /** A shape that goes from -1 to 1 in both directions, turned around its middle by [turn] radians. */
    fun shape(
        kind: Kind,
        x: Float,
        y: Float,
        halfWidth: Float,
        halfHeight: Float,
        color: FloatArray,
        opacity: Float,
        turn: Float = 0f
    ) {
        if (opacity <= 0f || halfWidth <= 0f || halfHeight <= 0f) return
        val cos = cos(turn)
        val sin = sin(turn)
        beginStrip(kind, texture = 0)
        for (corner in 0 until 4) {
            val u = corner % 2 * 2f - 1
            val v = corner / 2 * 2f - 1
            val right = u * halfWidth
            val up = v * halfHeight
            stripPoint(x + right * cos - up * sin, y + right * sin + up * cos, u, v, color, opacity)
        }
        endStrip()
    }

    /** A thin circle. Only its line costs pixels, however large it is. */
    fun ring(x: Float, y: Float, radius: Float, color: FloatArray, opacity: Float) {
        if (opacity <= 0f || radius <= 0f) return
        beginStrip(Kind.RING, texture = 0)
        for (step in 0..RING_STEPS) {
            val u = cosTurn(step / RING_STEPS.toFloat())
            val v = sinTurn(step / RING_STEPS.toFloat())
            for (r in floatArrayOf(RING_INSIDE, 1f)) stripPoint(x + u * r * radius, y + v * r * radius, u * r, v * r, color, opacity)
        }
        endStrip()
    }

    /** Several strips of one kind are one part, because every part costs a call to the graphics chip. */
    fun beginStrip(kind: Kind, texture: Int) {
        if (kind != this.kind || texture != this.texture) closePart()
        this.kind = kind
        this.texture = texture
        isStripNew = true
    }

    private var isStripNew = false

    fun stripPoint(x: Float, y: Float, u: Float, v: Float, color: FloatArray, opacity: Float) {
        // Triangles without a surface lead from the last strip to this one.
        val copies = if (isStripNew && used > first * FLOATS) {
            repeatLast()
            2
        } else {
            1
        }
        isStripNew = false
        reserve(copies)
        repeat(copies) {
            vertices[used++] = x / aspect * 2 - 1
            vertices[used++] = y * 2 - 1
            vertices[used++] = u
            vertices[used++] = v
            vertices[used++] = color[0]
            vertices[used++] = color[1]
            vertices[used++] = color[2]
            vertices[used++] = opacity.coerceIn(0f, 1f)
        }
    }

    fun endStrip() {
        isStripNew = true
    }

    private fun repeatLast() {
        reserve(1)
        vertices.copyInto(vertices, used, used - FLOATS, used)
        used += FLOATS
    }

    private fun reserve(points: Int) {
        val needed = used + points * FLOATS
        if (needed > vertices.size) vertices = vertices.copyOf(maxOf(needed, vertices.size * 2))
    }

    private fun closePart() {
        val end = used / FLOATS
        if (end > first) parts += CharacterPicture.Part(kind, texture, first, end - first)
        first = end
    }

    private companion object {
        const val FLOATS = CharacterPicture.FLOATS_PER_VERTEX
        const val RING_STEPS = 48
        const val RING_INSIDE = 0.64f
        const val INITIAL_FLOATS = 512 * FLOATS
    }
}
