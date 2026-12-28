package com.phamthang.base.engine.render.effect.cosmos

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.Trail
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
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Silver moonlight. Crescents fly off when the hand is swung, and the image moves behind them like the tide. */
fun moonWaveForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to NewMoon(),
    HandGesture.TWO_FINGERS to TwinCrescents(),
    HandGesture.OPEN_PALM to FullMoon(),
    HandGesture.FIST to LunarEclipse(random)
)

private val SILVER = LightColor(0.78f, 0.93f, 1f)
private val TIDE = LightColor(0.06f, 0.62f, 0.85f)
private val LAGOON = LightColor(0.05f, 0.95f, 0.75f)

/**
 * A crescent whose belly points to [angle]. Lines of light follow its curve and meet at both tips.
 *
 * @param bend how far the image is moved under it, in its radii
 */
private fun drawCrescent(center: Vec3, radius: Float, angle: Float, glow: Float, frame: EffectFrame, lights: LightBatch, bend: Float = 0.2f, layers: Int = 4) {
    if (glow <= 0f || radius <= 0f) return
    val along = direction(angle, 1f)
    frame.camera.push(center + along * (radius * 0.75f), radius * 1.25f, along * (-radius * bend * glow))
    lights.halo(center + along * (radius * 0.1f), radius, TIDE, 0.16f * glow)
    fun edge(part: Float, depth: Float): Vec3 {
        val swing = (part - 0.5f) * PI.toFloat() * 1.25f
        // The outer edge is a circle. The inner one is flatter, and both end in the same tips.
        val out = cos(swing / 1.25f)
        return center + direction(angle + swing, radius) - along * (radius * depth * out)
    }
    repeat(layers) { layer ->
        val depth = layer / (layers - 1f)
        val color = SILVER.mix(if (layer % 2 == 0) TIDE else LAGOON, minOf(1f, depth * 1.3f))
        lights.curve(if (layers > 3) 20 else 14) { part ->
            val at = edge(part, depth * 0.62f)
            val full = sin(part * PI.toFloat()).coerceAtLeast(0f)
            LinePoint(at.x, at.y, radius * (0.012f + (0.1f - 0.035f * depth) * full), color, (1.55f - 0.75f * depth) * glow * (0.25f + 0.75f * full), heat = 0.55f * (1f - depth) * full)
        }
    }
    // Light runs along the edge.
    val run = (frame.time * 0.7f).mod(1f)
    val glint = edge(run, 0f)
    lights.star(glint, radius * 0.42f * sin(run * PI.toFloat()), SILVER, 1.2f * glow, turn = angle)
}

/** A thin circle of few points, for small things. */
private fun LightBatch.circle(center: Vec3, radius: Float, halfWidth: Float, color: LightColor, brightness: Float, flatness: Float = 1f, slant: Float = 0f) =
    curve(SMALL_CIRCLE, isClosed = true) { part ->
        val angle = part * TWO_PI * (SMALL_CIRCLE - 1f) / SMALL_CIRCLE
        val at = center + Vec3(cos(angle), sin(angle) * flatness, 0f).turned(slant) * radius
        LinePoint(at.x, at.y, halfWidth, color, brightness)
    }

private const val SMALL_CIRCLE = 16

/** Crescents on their way over the screen. */
private class FlyingCrescents(private val most: Int = 6) {

    private class Flight(val from: Vec3, val way: Vec3, val radius: Float, val seconds: Float, val spin: Float) {
        var age = 0f
    }

    private val flights = ArrayDeque<Flight>()

    fun throwOne(from: Vec3, way: Vec3, radius: Float, seconds: Float = 1.3f, spin: Float = 0f) {
        if (flights.size == most) flights.removeFirst()
        flights.addLast(Flight(from, way, radius, seconds, spin))
    }

    fun update(frame: EffectFrame, lights: LightBatch) {
        for (flight in flights) {
            flight.age += frame.step
            val part = flight.age / flight.seconds
            val left = (1f - part).coerceAtLeast(0f)
            val place = flight.from + flight.way * (flight.age * (1f + flight.age))
            val angle = atan2(flight.way.y, flight.way.x) + flight.spin * flight.age
            val radius = flight.radius * (0.7f + 1.1f * part)
            val glow = minOf(1f, flight.age * 10f) * minOf(1f, left * 2.5f)
            drawCrescent(place, radius, angle, glow, frame, lights, bend = 0.55f)
            // A wake of thinner crescents.
            for (behind in 1..3) {
                val back = place - (flight.way.normalizedOrNull() ?: Vec3(0f, 1f, 0f)) * (radius * 0.34f * behind)
                lights.curve(14) { step ->
                    val swing = (step - 0.5f) * (3.4f - 0.5f * behind)
                    val at = back + direction(angle + swing, radius * (1f - 0.12f * behind))
                    LinePoint(at.x, at.y, radius * 0.03f * sin(step * PI.toFloat()), TIDE.mix(LAGOON, behind / 3f), glow * (0.9f - 0.22f * behind))
                }
            }
        }
        flights.removeAll { it.age >= it.seconds || !frame.isChosen }
    }
}

/** Notices when the hand is swung, and waits a moment before it does so again. */
private class Swing(private val pause: Float) {

    private val trail = Trail(seconds = 0.3f)
    private var rest = 0f
    val way: Vec3 get() = trail.way

    /** 0 right after a throw, and 1 when the next one is ready. */
    val ready: Float get() = 1f - (rest / pause).coerceIn(0f, 1f)

    fun isThrown(place: Vec3?, size: Float, step: Float): Boolean {
        trail.update(place, size, step)
        rest -= step
        if (place == null || rest > 0f || trail.speed < FAST) return false
        rest = pause
        return true
    }

    private companion object {
        /** In palm lengths per second. */
        const val FAST = 5f
    }
}

private class NewMoon : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val swing = Swing(pause = 0.55f)
    private val flying = FlyingCrescents()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        flying.update(frame, lights)
        val isThrown = swing.isThrown(frame.hand?.indexTip, frame.hand?.size ?: 1f, frame.step)
        val hand = presence.update(frame) ?: return
        if (isThrown) flying.throwOne(hand.indexTip, swing.way * (hand.size * 4.5f), hand.size * 0.75f)
        val glow = ease(presence.glow) * (0.25f + 0.75f * ease(swing.ready))
        val center = hand.overIndex(0.75f)
        val angle = frame.time * 0.9f
        drawCrescent(center, hand.size * 0.52f * glow, angle, glow, frame, lights, bend = 0.3f)
        // Stars in the arms of the moon, and drops of light that circle it.
        lights.star(center - direction(angle, hand.size * 0.16f), hand.size * 0.42f, SILVER, glow, turn = -frame.time)
        repeat(5) { drop ->
            val turn = -frame.time * 1.8f + drop * TWO_PI / 5
            lights.curve(8) { behind ->
                val at = center + direction(turn + behind * 0.7f, hand.size * (0.76f + 0.05f * sin(frame.time * 3f + drop)))
                LinePoint(at.x, at.y, hand.size * 0.03f * (1f - behind), LAGOON.mix(SILVER, 1f - behind), 1.3f * glow * (1f - behind))
            }
        }
    }
}

/** Two crescents face each other over the fingers and turn as one. A swing throws both. */
private class TwinCrescents : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val swing = Swing(pause = 0.7f)
    private val flying = FlyingCrescents()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        flying.update(frame, lights)
        val isThrown = swing.isThrown(frame.hand?.middleTip, frame.hand?.size ?: 1f, frame.step)
        val hand = presence.update(frame) ?: return
        if (isThrown) for (side in listOf(-1f, 1f)) {
            flying.throwOne(hand.overFingers(0.2f), swing.way.turned(side * 0.35f) * (hand.size * 4.5f), hand.size * 0.8f)
        }
        val glow = ease(presence.glow) * (0.25f + 0.75f * ease(swing.ready))
        val center = hand.overFingers(1f)
        val turn = frame.time * 1.3f
        val gap = hand.size * (0.2f + 0.07f * sin(frame.time * 2f))
        frame.camera.pull(center, hand.size * 1.1f, 0.2f * glow, twist = 0.5f * glow)
        for (side in 0..1) {
            val angle = turn + side * PI.toFloat()
            drawCrescent(center + direction(angle, gap), hand.size * 0.62f * glow, angle, glow, frame, lights, bend = 0.12f)
        }
        lights.spot(center.x, center.y, hand.size * 0.15f, SILVER, 1.5f * glow, heat = 0.9f)
        for (tip in listOf(hand.indexTip, hand.middleTip)) {
            lights.link(tip, center, hand.size * 0.022f, LAGOON, 0.9f * glow)
            lights.spot(tip.x, tip.y, hand.size * 0.1f, SILVER, 1.2f * glow, heat = 0.6f)
        }
    }
}

/** A round moon behind the hand. The image under it lies still like water, with rings that run outwards. */
private class FullMoon : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)
    private val swing = Swing(pause = 0.9f)
    private val flying = FlyingCrescents()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        flying.update(frame, lights)
        val isThrown = swing.isThrown(frame.hand?.center, frame.hand?.size ?: 1f, frame.step)
        val hand = presence.update(frame) ?: return
        if (isThrown) flying.throwOne(hand.center, swing.way * (hand.size * 4f), hand.size * 1.7f)
        val glow = ease(presence.glow)
        val radius = hand.size * 1.32f * glow
        val center = hand.center + hand.pointing * (hand.size * 0.3f)
        repeat(2) { wave ->
            val part = (frame.time * 0.35f + wave / 2f).mod(1f)
            frame.camera.ripple(center, radius * (0.9f + 1.3f * part), hand.size * 0.5f, hand.size * 0.2f * glow * (1f - part) * minOf(1f, part * 6f))
        }
        // A bright rim, and seas on the face of the moon.
        lights.ring(center, radius, hand.size * 0.05f, SILVER, 1.5f * glow)
        lights.halo(center, radius, TIDE, 0.36f * glow)
        SEAS.forEachIndexed { index, sea ->
            val at = center + Vec3(sea.x, sea.y, 0f).turned(frame.time * 0.12f) * radius
            lights.circle(at, radius * sea.z, hand.size * 0.016f, LAGOON.mix(SILVER, index / 6f), 0.75f * glow)
        }
        // The phases of the moon walk around it.
        repeat(PHASES) { index ->
            val angle = index * TWO_PI / PHASES - frame.time * 0.3f
            val at = center + direction(angle, radius * 1.38f)
            val size = hand.size * 0.17f
            val phase = cos(index * TWO_PI / PHASES)
            lights.circle(at, size, hand.size * 0.014f, TIDE, glow)
            repeat(5) { line ->
                val across = (line - 2) / 2.6f
                val half = sqrt(1f - across * across) * size
                val from = at + Vec3(-half * phase, across * size, 0f).turned(angle)
                val to = at + Vec3(half, across * size, 0f).turned(angle)
                lights.link(from, to, size * 0.12f, SILVER, 0.95f * glow)
            }
        }
        // Water at its foot, in broken lines.
        repeat(7) { line ->
            val low = center + Vec3(0f, -radius * (1.55f + line * 0.13f), 0f)
            val half = radius * (0.95f - line * 0.1f) * (0.8f + 0.2f * sin(frame.time * 2f + line * 1.8f))
            lights.curve(16) { part ->
                val x = (part - 0.5f) * 2f
                val y = hand.size * 0.035f * sin(x * 9f + frame.time * 3f + line)
                LinePoint(low.x + x * half, low.y + y, hand.size * 0.028f, SILVER.mix(TIDE, line / 7f), 1.1f * glow * (1f - x * x))
            }
        }
    }

    private companion object {
        const val PHASES = 8

        /** Where the seas are, in moon radii, and how big. */
        val SEAS = listOf(
            Vec3(-0.45f, 0.4f, 0.26f), Vec3(0.35f, 0.5f, 0.17f), Vec3(0.6f, -0.1f, 0.2f),
            Vec3(-0.6f, -0.25f, 0.15f), Vec3(-0.1f, -0.62f, 0.22f), Vec3(0.4f, -0.6f, 0.1f)
        )
    }
}

/** Light flows in on long arcs, like waves that run up a beach. */
private val EBB = FistStyle(
    colors = TIDE to SILVER,
    stream = Stream(perSecond = 24f, seconds = 1.2f, tail = 0.34f, points = 14, halfWidth = 0.042f) { progress, mote ->
        direction(mote.a * TWO_PI + 1.7f * sin(progress * PI.toFloat() / 2), 3.8f * (1f - progress) * (1f - 0.12f * sin(progress * 18f)))
    },
    outline = Outline.petals(count = 5, depth = 0.1f),
    spin = -0.5f
)

/** The moon is covered in the fist while crescents close around it. Opened, they fly off in all directions. */
private class LunarEclipse(random: Random) : ChargedForm(
    random, EBB, drawnFloaters(9, random, Drift(size = 0.32f, circling = 0.12f, bob = 0.2f, sway = 0.18f, pace = 0.8f, rock = 0.4f, gather = Orbit.tilted(0.4f)))
) {
    private val flying = FlyingCrescents(most = 7)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.85f + 0.2f * full) * glow
        frame.camera.pull(hand.center, hand.size * (2.6f + full), (0.2f + 0.5f * full) * glow, twist = 0.7f * full * glow)
        frame.camera.shadow(hand.center, radius, 0.8f * full * glow, soft = 0.12f, points = 40)
        // The bright rim moves around as the moon is covered.
        lights.curve(56, isClosed = true) { part ->
            val angle = part * TWO_PI
            val at = hand.center + direction(angle, radius)
            val lit = 0.5f + 0.5f * cos(angle - phase * 0.8f)
            LinePoint(at.x, at.y, hand.size * (0.02f + 0.07f * lit * lit), SILVER, (0.6f + 1.2f * lit) * glow, heat = 0.7f * lit)
        }
        val diamond = hand.center + direction(phase * 0.8f, radius)
        lights.star(diamond, hand.size * (0.8f + 1.6f * full), SILVER, (0.6f + 0.8f * full) * glow, turn = phase * 0.3f)
        repeat(BLADES) { index ->
            val angle = index * TWO_PI / BLADES + phase * 1.2f
            val near = hand.size * (2f - 0.75f * full)
            drawCrescent(hand.center + direction(angle, near), hand.size * (0.4f + 0.2f * full) * glow, angle, glow * minOf(1f, full * 2.5f), frame, lights, bend = 0.15f, layers = 3)
        }
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val radius = it.radius * ease(it.glow)
        frame.camera.pull(it.center, radius * 1.7f, -0.35f * it.glow)
        drawCrescent(it.center, radius, index * 1.3f + frame.time * 0.5f, it.glow, frame, lights, bend = 0f, layers = 3)
        lights.circle(it.center, radius * 1.25f, radius * 0.035f, LAGOON, 0.7f * it.glow, flatness = 0.3f, slant = 0.5f + index)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = repeat(BLADES) { index ->
        flying.throwOne(hand.center, direction(index * TWO_PI / BLADES + phase * 1.2f, hand.size * 3f), hand.size * 0.95f, seconds = 1.7f)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / 1.5f
        if (left <= 0f) return false
        frame.camera.ripple(hand.center, hand.size * 6f * (1f - left * left), hand.size * 1.1f, hand.size * 0.45f * left)
        lights.spot(hand.center.x, hand.center.y, hand.size * 1.8f * left, SILVER, 0.8f * left, heat = 0.4f * left)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = flying.update(frame, lights)

    private companion object {
        const val BLADES = 6
    }
}
