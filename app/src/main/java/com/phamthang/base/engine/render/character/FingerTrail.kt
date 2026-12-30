package com.phamthang.base.engine.render.character

import kotlin.math.hypot

/**
 * The colored trail behind a finger. It shows where the finger moved fast, and fades from its end.
 *
 * All lengths are relative to the height of the view, and y points up.
 */
internal class FingerTrail {

    private class Point(val x: Float, val y: Float, val strength: Float) {
        var age = 0f
    }

    /** From the newest to the oldest. */
    private val points = ArrayDeque<Point>()
    private var speed = 0f

    val isEmpty: Boolean get() = points.none { it.strength > 0f }

    /**
     * @param isLeft false while there is nothing that leaves a trail. What is there already still fades.
     * @param size length of the palm. A small hand is far away, so it is faster than it seems.
     */
    fun update(x: Float, y: Float, size: Float, isLeft: Boolean, step: Float) {
        points.forEach { it.age += step / SECONDS }
        while (points.isNotEmpty() && points.last().age >= 1f) points.removeLast()
        val last = points.firstOrNull()
        val moved = if (last == null) 0f else hypot(x - last.x, y - last.y)
        val now = if (step > 0f && size > 0f) moved / step / size else 0f
        speed += (now - speed) * SPEED_PART
        // A finger that rests would pile up points in one place.
        if (last != null && moved < MIN_STEP * size) return
        // It has to fade out where the finger turns back, or the ribbon folds over itself there.
        val strength = if (isLeft) smoothstep(SLOW, FAST, minOf(speed, now)) else 0f
        points.addFirst(Point(x, y, strength))
        if (points.size > MAX_POINTS) points.removeLast()
    }

    fun clear() {
        points.clear()
        speed = 0f
    }

    /**
     * Gives the edges of the ribbon from its newest end to its oldest.
     *
     * @param width of the ribbon where it starts
     * @param add gets the middle, half the way across, and the opacity
     */
    fun ribbon(width: Float, add: (x: Float, y: Float, acrossX: Float, acrossY: Float, opacity: Float) -> Unit) {
        if (points.size < 2) return
        for (index in 0 until points.size - 1) {
            val before = points[maxOf(index - 1, 0)]
            val from = points[index]
            val to = points[index + 1]
            val after = points[minOf(index + 2, points.size - 1)]
            // The last bit also has to reach its end.
            val steps = if (index == points.size - 2) PARTS else PARTS - 1
            for (part in 0..steps) {
                val t = part / PARTS.toFloat()
                val alongX = curveSpeed(before.x, from.x, to.x, after.x, t)
                val alongY = curveSpeed(before.y, from.y, to.y, after.y, t)
                val length = hypot(alongX, alongY).coerceAtLeast(1e-6f)
                val left = 1 - (from.age + (to.age - from.age) * t).coerceIn(0f, 1f)
                val strength = from.strength + (to.strength - from.strength) * t
                val half = width / 2 * left * (0.4f + 0.6f * strength)
                add(
                    curve(before.x, from.x, to.x, after.x, t),
                    curve(before.y, from.y, to.y, after.y, t),
                    -alongY / length * half,
                    alongX / length * half,
                    strength * left
                )
            }
        }
    }

    /** A smooth line through all points, by Catmull and Rom. The camera sees only a few of them. */
    private fun curve(a: Float, b: Float, c: Float, d: Float, t: Float): Float =
        b + t / 2 * (c - a + t * (2 * a - 5 * b + 4 * c - d + t * (3 * (b - c) + d - a)))

    private fun curveSpeed(a: Float, b: Float, c: Float, d: Float, t: Float): Float =
        (c - a + t * (2 * (2 * a - 5 * b + 4 * c - d) + t * 3 * (3 * (b - c) + d - a))) / 2

    companion object {
        private const val SECONDS = 0.5f
        private const val MAX_POINTS = 32

        /** Into how many bits to cut the curve between two points. */
        private const val PARTS = 4

        /** The most points that [ribbon] can give. */
        const val MAX_EDGES = (MAX_POINTS - 1) * PARTS + 1

        private const val SPEED_PART = 0.5f

        /** In palm lengths. */
        private const val MIN_STEP = 0.02f

        /** In palm lengths per second. */
        private const val SLOW = 1.2f
        private const val FAST = 4.5f
    }
}

private fun smoothstep(from: Float, to: Float, value: Float): Float {
    val t = ((value - from) / (to - from)).coerceIn(0f, 1f)
    return t * t * (3 - 2 * t)
}
