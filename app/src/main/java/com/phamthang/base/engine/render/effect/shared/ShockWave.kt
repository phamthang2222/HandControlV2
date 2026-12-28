package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.direction
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.sqrt

/** The shape of a wave: how far it reaches in a direction. The angle is in radians, starting from the right. */
fun interface Outline {
    fun at(angle: Float): Float

    companion object {
        val CIRCLE = Outline { 1f }

        /** A heart that stands upright. */
        val HEART = Outline { angle ->
            val rise = sin(angle)
            (rise * sqrt(abs(cos(angle))) / (rise + 1.4f) - 2f * rise + 2f) * 0.42f
        }

        /** Straight sides between [corners], the first of which points up. */
        fun polygon(corners: Int) = Outline { angle ->
            val side = TWO_PI / corners
            val fromMiddle = (angle - PI.toFloat() / 2).mod(side) - side / 2
            cos(side / 2) / cos(fromMiddle)
        }

        /** Rounded bulges. */
        fun petals(count: Int, depth: Float) = Outline { angle -> 1f - depth + depth * abs(sin(angle * count / 2f)) }

        /** Long points with sides that bend inwards, like the tips of holly leaves or a throwing star. */
        fun spikes(count: Int, depth: Float) = Outline { angle -> 1f - depth * sqrt(abs(sin(angle * count / 2f))) }

        /** Sharp points with straight sides. The first one points up. */
        fun star(points: Int, depth: Float): Outline {
            val half = PI.toFloat() / points
            val notch = 1f - depth
            return Outline { angle ->
                val fromTip = abs((angle - PI.toFloat() / 2 + half).mod(2 * half) - half)
                notch * sin(half) / (sin(fromTip) + notch * sin(half - fromTip))
            }
        }

        /** Uneven teeth, as of something that was torn. */
        fun torn(teeth: Int, depth: Float) = Outline { angle ->
            val place = angle * teeth / TWO_PI
            val tooth = abs(2f * place.mod(1f) - 1f)
            val height = 0.55f + 0.45f * sin(place.toInt() * 12.9898f)
            1f - depth * height * tooth
        }
    }
}

/**
 * Outlines of light that spread from the hand when a charge goes off, with a short flash.
 *
 * @param spin how far they turn on the way, in radians
 */
internal class ShockWave(
    private val outline: Outline = Outline.CIRCLE,
    private val spin: Float = 0f
) {
    private var center = Vec3(0f, 0f, 0f)
    private var size = 0f
    private var age = Float.MAX_VALUE
    private var outer = LightColor(0f, 0f, 0f)
    private var inner = outer

    /** @param colors of the outer and the inner outline */
    fun start(hand: HandInSpace, colors: Pair<LightColor, LightColor>) {
        outer = colors.first
        inner = colors.second
        center = hand.center
        size = hand.size
        age = 0f
    }

    fun update(step: Float, lights: LightBatch) {
        if (age >= SECONDS) return
        val left = 1f - age / SECONDS
        val gone = 1f - left * left
        val flash = exp(-age * 14f)
        lights.spot(center.x, center.y, size * 2.6f, outer, 0.9f * flash, heat = 0.8f)
        for ((scale, color) in listOf(1f to outer, 0.78f to inner)) {
            val radius = size * REACH * gone * scale
            val turn = spin * gone * (if (color == outer) 1f else -1f)
            lights.line(List(POINTS) { index ->
                val angle = index * TWO_PI / POINTS
                val at = direction(angle + turn, radius * outline.at(angle))
                LinePoint(
                    center.x + at.x, center.y + at.y, size * (0.03f + 0.09f * left), color,
                    1.7f * left * left, heat = 0.5f * left
                )
            }, isClosed = true)
        }
        age += step
    }

    private companion object {
        const val SECONDS = 0.95f

        /** In palm lengths. */
        const val REACH = 4f
        const val POINTS = 120
    }
}
