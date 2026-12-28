package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.onScreen
import kotlin.random.Random

/**
 * What sets one light of a [Stream] apart from the others.
 *
 * @param number counts the lights
 * @param a a random number from 0 to 1, as [b] is
 */
class Mote(val number: Int, val a: Float, val b: Float)

/**
 * How lights find their way into a fist. Lengths are in palm lengths.
 *
 * @param perSecond how many lights set out
 * @param seconds how long each is on its way
 * @param tail the part of the way that its tail covers
 * @param points how finely the tail is drawn. A way with more bends needs more.
 * @param halfWidth how thick a light is
 * @param head size of the star at the front, or 0 for none
 * @param color gives a light a color of its own, or null for one between the two of the fist
 * @param route where a light is, seen from the fist, after a part of its way from 0 to 1
 */
class Stream(
    val perSecond: Float,
    val seconds: Float,
    val tail: Float,
    val points: Int = 5,
    val halfWidth: Float = 0.035f,
    val head: Float = 0f,
    val color: ((Mote) -> LightColor)? = null,
    val route: (progress: Float, mote: Mote) -> Vec3
)

/** Lights that are drawn into a fist, each with a tail. */
internal class Inflow(
    private val random: Random,
    private val colors: Pair<LightColor, LightColor>,
    private val stream: Stream
) {
    private class Traveller(val mote: Mote, val color: LightColor) {
        var progress = 0f
    }

    private val travellers = ArrayDeque<Traveller>()
    private val emitter = Emitter(stream.perSecond)
    private var count = 0

    fun update(step: Float, isFlowing: Boolean) {
        travellers.forEach { it.progress += step / stream.seconds }
        travellers.removeAll { it.progress >= 1f }
        if (!isFlowing) return
        repeat(emitter.count(step)) {
            val mote = Mote(count++, random.nextFloat(), random.nextFloat())
            val mixed = colors.first.mix(colors.second, random.nextFloat())
            travellers.addLast(Traveller(mote, stream.color?.invoke(mote) ?: mixed))
        }
    }

    fun clear() = travellers.clear()

    fun draw(center: Vec3, size: Float, brightness: Float, lights: LightBatch) = travellers.forEach { traveller ->
        val shown = brightness * minOf(1f, traveller.progress * 5f)
        val points = List(stream.points) { index ->
            val behind = index / (stream.points - 1f)
            val progress = (traveller.progress - behind * stream.tail).coerceAtLeast(0f)
            val at = (center + stream.route(progress, traveller.mote) * size).onScreen()
            val fade = 1f - behind
            LinePoint(
                at.x, at.y, size * stream.halfWidth * (0.4f + 0.6f * fade), traveller.color,
                2f * fade * shown, heat = 0.8f * fade
            )
        }
        lights.line(points)
        if (stream.head > 0f) {
            val front = Vec3(points[0].x, points[0].y, 0f)
            lights.star(front, size * stream.head, traveller.color, shown, turn = traveller.mote.a * TWO_PI)
        }
    }
}
