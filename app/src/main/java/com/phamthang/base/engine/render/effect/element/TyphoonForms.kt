package com.phamthang.base.engine.render.effect.element

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.turned
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Jade-green wind with leaves in it: a small whirl, two that dance, a ball of wind, and a storm. */
fun typhoonForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SmallTwister(),
    HandGesture.TWO_FINGERS to TwinTwisters(),
    HandGesture.OPEN_PALM to WindBall(random),
    HandGesture.FIST to Storm(random)
)

private val WIND = LightColor(0.12f, 0.95f, 0.55f)
private val MIST = LightColor(0.7f, 1f, 0.86f)
private val LEAF = LightColor(0.72f, 0.95f, 0.1f)
private val AUTUMN = LightColor(1f, 0.5f, 0.08f)

/** A leaf with a bright rib. [flat] is how much of its width can be seen. */
private fun LightBatch.leaf(center: Vec3, size: Float, turn: Float, flat: Float, color: LightColor, brightness: Float) {
    for (side in listOf(-1f, 1f)) curve(9) { part ->
        val at = Vec3((part - 0.5f) * 2f, side * flat * 0.42f * sin(part * PI.toFloat()), 0f).turned(turn) * size
        LinePoint(center.x + at.x, center.y + at.y, size * 0.13f, color, 1.3f * brightness)
    }
    val tip = direction(turn, size)
    link(center - tip * 1.25f, center + tip, size * 0.045f, MIST, 1.3f * brightness)
    streak(center.x, center.y, size * 0.85f, size * 0.32f * flat + size * 0.02f, turn, color, 0.7f * brightness)
}

/** A funnel of wind: rings that get wider towards the top and sway. */
private fun drawTwister(foot: Vec3, up: Vec3, height: Float, width: Float, way: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
    val across = Vec3(up.y, -up.x, 0f)
    val time = frame.time
    fun middle(part: Float) = foot + up * (height * part) + across * (width * 0.35f * sin(part * 3.4f - time * 3.2f * way) * part)
    for (level in 1..3) {
        val at = middle(level / 3f)
        frame.camera.pull(at, width * (0.9f + 0.75f * level), 0.16f * glow, twist = way * 0.4f * glow)
    }
    repeat(WINDS) { wind ->
        val start = wind * 0.618f
        curve(lights, 26) { behind ->
            val part = ((start + time * 0.42f).mod(1f) - behind * 0.3f).coerceAtLeast(0f)
            val angle = way * (time * 7f + wind * 2.4f - behind * 4.6f)
            val reach = width * (0.12f + 0.88f * part * part)
            val at = middle(part) + across * (cos(angle) * reach) + up * (sin(angle) * reach * 0.28f)
            val near = 0.62f - 0.38f * sin(angle)
            LinePoint(at.x, at.y, width * 0.055f * (1f - 0.6f * behind), WIND.mix(MIST, near * 0.6f), 1.5f * glow * near * (1f - behind) * minOf(1f, (1f - part) * 5f), heat = 0.25f * near)
        }
    }
    repeat(4) { leaf ->
        val part = (leaf * 0.27f + time * 0.3f).mod(1f)
        val angle = way * (time * 5f + leaf * 1.9f)
        val reach = width * (0.3f + 0.9f * part)
        val at = middle(part) + across * (cos(angle) * reach) + up * (sin(angle) * reach * 0.3f)
        lights.leaf(at, width * 0.15f, angle, 0.4f + 0.6f * kotlin.math.abs(sin(time * 4f + leaf)), if (leaf % 2 == 0) LEAF else AUTUMN, glow * minOf(1f, (1f - part) * 5f))
    }
}

private inline fun curve(lights: LightBatch, points: Int, point: (Float) -> LinePoint) = lights.curve(points, point = point)

private const val WINDS = 13

private class SmallTwister : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.45f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        drawTwister(hand.indexTip + hand.pointing * (hand.size * 0.08f), hand.pointing, hand.size * 1.75f * glow, hand.size * 0.72f * glow, way = 1f, glow, frame, lights)
    }
}

/** A twister on each finger. They lean on each other, and wind blows from one to the other. */
private class TwinTwisters : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.45f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val apart = (hand.indexTip - hand.middleTip).let { Vec3(it.x, it.y, 0f) }.normalizedOrNull() ?: Vec3(1f, 0f, 0f)
        for ((tip, way) in listOf(hand.indexTip to 1f, hand.middleTip to -1f)) {
            val lean = (hand.pointing + apart * (0.36f * way + 0.12f * sin(frame.time * 1.7f))).normalizedOrNull() ?: hand.pointing
            drawTwister(tip, lean, hand.size * 1.5f * glow, hand.size * 0.5f * glow, way, glow, frame, lights)
        }
        val middle = hand.overFingers(1.15f)
        repeat(3) { gust ->
            lights.curve(30) { part ->
                val angle = part * TWO_PI * 0.8f + frame.time * 2.4f + gust * TWO_PI / 3
                val at = middle + apart * (hand.size * 1.25f * cos(angle)) + hand.pointing * (hand.size * 0.32f * sin(angle * 2f))
                LinePoint(at.x, at.y, hand.size * 0.03f * part, MIST, 1.3f * glow * part, heat = 0.4f * part)
            }
        }
    }
}

/** Threads of wind on a ball. Each has its own axis, so that the ball seems to boil. */
private fun LightBatch.windBall(center: Vec3, radius: Float, threads: Int, time: Float, brightness: Float, size: Float) = repeat(threads) { thread ->
    val slant = thread * 2.399f
    val lean = sin(thread * 1.7f + time * 0.4f)
    val offset = 0.55f * sin(thread * 4.1f)
    curve(22) { behind ->
        val angle = time * (4.6f + thread % 4) + thread * 1.3f - behind * 2.6f
        val ring = kotlin.math.sqrt(1f - offset * offset)
        val at = Vec3(cos(angle) * ring, sin(angle) * ring * lean + offset * (1f - lean * lean), 0f).turned(slant)
        val near = 0.6f + 0.4f * cos(angle + 0.8f)
        LinePoint(center.x + at.x * radius, center.y + at.y * radius, size * 0.045f * (1f - 0.7f * behind), WIND.mix(MIST, near), 1.4f * brightness * near * (1f - behind), heat = 0.35f * near * (1f - behind))
    }
}

private class WindBall(random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.5f)
    private val seeds = List(9) { random.nextFloat() }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val radius = hand.size * 1.12f * glow
        val center = hand.center + hand.pointing * (hand.size * 0.35f)
        // Like a glass ball: it magnifies what is in it, and its edge turns with the wind.
        frame.camera.pull(center, radius * 1.15f, -0.3f * glow, twist = 0.55f * glow)
        frame.camera.ripple(center, radius * 1.35f, hand.size * 0.4f, hand.size * 0.12f * glow)
        lights.halo(center, radius, WIND, 0.7f * glow)
        lights.windBall(center, radius, threads = 22, frame.time, glow, hand.size)
        lights.spot(center.x, center.y, radius * 0.45f, MIST, 0.6f * glow, heat = 0.3f)
        seeds.forEachIndexed { index, seed ->
            val angle = frame.time * (1.5f + seed) + index * TWO_PI / seeds.size
            val slant = if (index % 2 == 0) 0.4f else -0.45f
            val at = center + Vec3(cos(angle), sin(angle) * 0.35f, 0f).turned(slant) * (radius * (1.45f + 0.25f * seed))
            lights.leaf(at, hand.size * (0.12f + 0.05f * seed), angle * 1.5f, 0.35f + 0.65f * kotlin.math.abs(sin(frame.time * 3f + seed * 9f)), if (index % 3 == 0) AUTUMN else LEAF, glow * (0.75f - 0.35f * sin(angle)))
        }
    }
}

/** Gusts that sweep in with a loop on the way. */
private val GUSTS = FistStyle(
    colors = WIND to MIST,
    stream = Stream(perSecond = 26f, seconds = 1.3f, tail = 0.3f, points = 16, halfWidth = 0.035f) { progress, mote ->
        val angle = mote.a * TWO_PI + progress * 2.2f
        val loop = sin(progress * PI.toFloat()) * 0.55f
        direction(angle, 3.8f * (1f - progress)) + direction(progress * 13f + mote.b * 6f, loop)
    },
    outline = Outline.petals(count = 7, depth = 0.16f),
    spin = 2.4f
)

/** The wind is pressed together in the fist, and then a storm turns the whole image. Leaves sail on for a while. */
private class Storm(random: Random) : ChargedForm(
    random, GUSTS, drawnFloaters(14, random, Drift(size = 0.24f, climb = -0.06f, sway = 0.5f, bob = 0.16f, pace = 1.2f, rock = 1.4f, exit = -0.9f, gather = Orbit.COLUMN))
) {
    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.25f - 0.45f * full) * glow
        frame.camera.pull(hand.center, hand.size * (2.4f + 1.6f * full), (0.2f + 0.6f * full) * glow, twist = (0.8f + 2.4f * full) * glow)
        lights.halo(hand.center, radius, WIND, (0.6f + 0.5f * full) * glow)
        lights.windBall(hand.center, radius, threads = 20 + (18 * full).toInt(), phase * 1.6f, (0.8f + 0.5f * full) * glow, hand.size)
        lights.spot(hand.center.x, hand.center.y, radius * (0.4f + 0.4f * full), MIST, (0.5f + full) * glow, heat = 0.8f * full)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val turn = 0.9f * sin(frame.time * 1.4f + index * 1.9f) + index
        lights.leaf(it.center, it.radius, turn, 0.25f + 0.75f * kotlin.math.abs(cos(frame.time * 1.9f + index)), if (index % 3 == 0) AUTUMN else LEAF, it.glow)
        lights.spot(it.center.x, it.center.y, it.radius * 1.7f, WIND, 0.35f * it.glow)
        frame.camera.push(it.center, it.radius * 2.6f, direction(turn, it.radius * 0.5f * it.glow))
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / STORM_SECONDS
        if (part >= 1f) return false
        val left = 1f - part
        val reach = hand.size * (1.2f + 6.5f * (1f - left * left))
        frame.camera.pull(hand.center, reach * 1.15f, 0f, twist = 3.4f * left * left)
        frame.camera.ripple(hand.center, reach, hand.size * 1.2f, hand.size * 0.35f * left)
        repeat(ARMS) { arm ->
            lights.curve(34) { out ->
                val angle = arm * TWO_PI / ARMS + age * 5f - out * 3.6f
                val at = hand.center + direction(angle, reach * (0.12f + 0.88f * out))
                LinePoint(at.x, at.y, hand.size * (0.04f + 0.16f * out * left), WIND.mix(MIST, 0.7f * (1f - out)), 1.35f * left * sin(out * PI.toFloat()).coerceAtLeast(0f) + 0.1f * left, heat = 0.2f * left)
            }
        }
        return true
    }

    private companion object {
        const val STORM_SECONDS = 1.9f
        const val ARMS = 11
    }
}
