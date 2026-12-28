package com.phamthang.base.engine.render.effect.magic

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.approach
import com.phamthang.base.engine.render.effect.camera.CameraLook
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.ORIGIN
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.turned
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.burst
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A red orb and a blue orb, which bend the camera image around them.
 *
 * One finger carries the red one, and a second finger adds the blue one. When the fingers touch, the orbs
 * wind into each other and become a violet one within a ring of light. Opening the hand then throws it: it
 * turns the image into an ink drawing on its way, and bursts.
 */
fun twinOrbForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SingleOrb(random),
    HandGesture.TWO_FINGERS to JoiningOrbs(random),
    HandGesture.OPEN_PALM to DancingOrbs(),
    HandGesture.FIST to PressedOrb(random)
)

private val RED = LightColor(1f, 0.02f, 0.015f)
private val BLUE = LightColor(0.015f, 0.05f, 1f)
private val VIOLET = LightColor(0.5f, 0.1f, 1f)
private val ROSE = LightColor(1f, 0.16f, 0.9f)

private fun deep(isRed: Boolean) = if (isRed) RED else BLUE
private fun light(isRed: Boolean) = if (isRed) RED.mix(WHITE, 0.25f) else BLUE.mix(WHITE, 0.25f)
private val WHITE = LightColor(1f, 1f, 1f)

/** A ball of one deep color, with a slanted gleam and thin wisps that trail around it. */
private fun drawOrb(frame: EffectFrame, center: Vec3, radius: Float, isRed: Boolean, glow: Float, lights: LightBatch) {
    if (glow <= 0f || radius <= 0f) return
    val time = frame.time
    val color = deep(isRed)
    // Without light behind it, the ball keeps its color in front of a white wall.
    frame.camera.shadow(center, radius * 1.1f, 0.95f * glow, soft = 0.25f)
    lights.spot(center.x, center.y, radius * 4f, color, 0.42f * glow)
    lights.streak(center.x, center.y, radius * 1.9f, radius * 1.9f, 0f, color, 0.4f * glow)
    lights.streak(center.x, center.y, radius * 1.4f, radius * 1.4f, 0f, color, 5f * glow)
    val way = if (isRed) 1f else -1f
    repeat(WISPS) { wisp ->
        val start = wisp * TWO_PI / WISPS + way * time * (1.1f + 0.3f * wisp)
        val far = radius * (1.9f + 0.8f * sin(time * 1.7f + wisp * 2.4f))
        lights.curve(9) { out ->
            val at = center + direction(start - way * out * 1.5f, radius * 0.8f + far * out)
            LinePoint(at.x, at.y, radius * 0.3f * (1f - 0.7f * out), color, 0.5f * glow * (1f - out))
        }
    }
    val gleam = center + Vec3(-radius * 0.05f, radius * 0.1f, 0f)
    lights.streak(gleam.x, gleam.y, radius * 0.55f, radius * 0.2f, GLEAM_ANGLE, light(isRed), 1.1f * glow, heat = 1.2f)
}

private const val WISPS = 4
private const val GLEAM_ANGLE = 0.55f

/**
 * A small white heart in a violet haze, with uneven rays and a thin ring that sprays light outwards.
 *
 * @param reach radius of the ring
 */
private fun drawJoined(frame: EffectFrame, center: Vec3, reach: Float, glow: Float, lights: LightBatch) {
    if (glow <= 0f || reach <= 0f) return
    val time = frame.time
    val beat = 1f + 0.03f * sin(time * 9f)
    val ring = reach * beat
    frame.camera.shadow(center, ring * 0.95f, 0.35f * glow, soft = 0.9f)
    lights.spot(center.x, center.y, ring * 1.6f, ROSE.mix(VIOLET, 0.5f), 0.5f * glow)
    lights.streak(center.x, center.y, ring * 0.8f, ring * 0.8f, 0f, ROSE.mix(VIOLET, 0.3f), 0.3f * glow)
    repeat(RAYS) { ray ->
        val uneven = 0.5f + 0.5f * sin(ray * 12.9f + time * (1.2f + ray % 4 * 0.5f))
        val length = ring * (0.4f + 0.95f * uneven * uneven)
        val angle = ray * GOLDEN_ANGLE + time * 0.12f
        val at = center + direction(angle, length * 0.5f)
        lights.streak(at.x, at.y, length * 0.62f, ring * (0.012f + 0.03f * uneven), angle, ROSE.mix(VIOLET, 0.4f), (0.2f + 0.4f * uneven) * glow)
    }
    lights.curve(RING_POINTS, isClosed = true) { part ->
        val at = center + direction(part * TWO_PI, ring)
        LinePoint(at.x, at.y, ring * 0.024f, VIOLET.mix(WHITE, 0.35f), 1.5f * glow, heat = 0.5f)
    }
    lights.curve(RING_POINTS, isClosed = true) { part ->
        val at = center + direction(part * TWO_PI, ring)
        LinePoint(at.x, at.y, ring * 0.12f, VIOLET, 0.28f * glow)
    }
    repeat(SPRAY) { hair ->
        val uneven = (hair * 0.618f + time * (0.5f + hair % 3 * 0.2f)).mod(1f)
        val angle = hair * GOLDEN_ANGLE
        val at = center + direction(angle, ring * (1.03f + 0.16f * uneven))
        lights.streak(at.x, at.y, ring * (0.03f + 0.03f * (hair % 3)), ring * 0.008f, angle, VIOLET.mix(WHITE, 0.4f), 1.3f * glow * (1f - uneven))
    }
    lights.streak(center.x, center.y, ring * 0.24f, ring * 0.24f, 0f, ROSE, 0.9f * glow, heat = 0.4f)
    lights.streak(center.x, center.y, ring * 0.2f, ring * 0.085f, GLEAM_ANGLE + 0.3f, ROSE.mix(WHITE, 0.6f), 2f * glow, heat = 1.5f)
}

private const val RAYS = 44
/** Turning by this angle again and again spreads rays without any order that the eye could see. */
private const val GOLDEN_ANGLE = 2.3999631f
private const val RING_POINTS = 56
private const val SPRAY = 110

private const val ORB_RADIUS = 0.24f

/** The ring around the joined orb, in palm lengths. */
private const val RING_RADIUS = 1.15f

private fun HandInSpace.orbOver(tip: Vec3) = tip + pointing * (size * 0.42f)

private class SingleOrb(private val random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val sparks = Particles(capacity = 50)
    private val emitter = Emitter(perSecond = 26f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.4f, fall = -0.6f)
        sparks.draw(lights, brightness = 1.6f)
        val hand = presence.update(frame) ?: return
        val center = hand.orbOver(hand.indexTip)
        val radius = hand.size * ORB_RADIUS * ease(presence.glow) * (1f + 0.05f * sin(frame.time * 6f))
        frame.camera.pull(center, hand.size * 1.8f, 0.38f * presence.glow, twist = 0.45f * presence.glow)
        drawOrb(frame, center, radius, isRed = true, presence.glow, lights)
        if (frame.hand != null) repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), hand.size * (0.4f + random.nextFloat()))
            sparks.add(center.x, center.y, way.x, way.y + hand.size, hand.size * 0.045f, light(isRed = true), lifetime = 0.9f, endColor = RED)
        }
    }
}

/** Both orbs, and what becomes of them when the fingers touch. */
private class JoiningOrbs(private val random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)
    private val sparks = Particles(capacity = 220)
    private var isTouching = false

    /** How far the two have wound into each other, from 0 to 1. */
    private var join = 0f
    private var secondsJoined = 0f
    private var secondsAway = 0f
    private var center = ORIGIN
    private var size = 0f

    private var flight: Flight? = null

    /** The joined orb after it was thrown. */
    private class Flight(val from: Vec3, val to: Vec3, val shards: List<Shard>) {
        var age = 0f
    }

    /** A black splinter that the burst throws out. Lengths are in palm lengths, and angles in radians. */
    private class Shard(random: Random) {
        val angle = random.angle()
        val start = 0.15f + 0.9f * random.nextFloat()
        val speed = 1.2f + 6.5f * random.nextFloat()
        val radius = 0.05f + 0.09f * random.nextFloat()
        val slim = 0.45f + 0.4f * random.nextFloat()
        val turn = random.angle()
        val spin = (random.nextFloat() - 0.5f) * 9f
    }

    override val isFinishing: Boolean get() = flight != null

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.8f)
        sparks.draw(lights, brightness = 2f)
        // Also during a flight, so that the orbs on the fingers do not come back after it.
        val hand = presence.update(frame)
        secondsAway = if (frame.hand != null) 0f else secondsAway + frame.step
        if (join == 1f && frame.gesture == HandGesture.OPEN_PALM && secondsAway < SECONDS_TO_THROW && frame.isChosen) throwOrb(frame)
        flight?.let { return fly(it, frame, lights) }
        if (hand == null) {
            join = 0f
            isTouching = false
            return
        }
        if (frame.hand != null) follow(hand, frame.step)
        secondsJoined = if (join == 1f) secondsJoined + frame.step else 0f
        val style = if (join < 0.5f) CameraLook.Style.INK else CameraLook.Style.BLAST
        // The other hand may be in need of a style already.
        if (frame.camera.look == null) frame.camera.look = CameraLook(style, center, amount = 0f)
        draw(hand, frame, lights)
    }

    private fun follow(hand: HandInSpace, step: Float) {
        val apart = (hand.indexTip - hand.middleTip).length / hand.size
        isTouching = apart < if (isTouching) APART else TOUCHING
        join = approach(join, if (isTouching) 1f else 0f, step / if (isTouching) JOIN_SECONDS else PART_SECONDS)
    }

    private fun draw(hand: HandInSpace, frame: EffectFrame, lights: LightBatch) {
        val glow = presence.glow
        val red = hand.orbOver(hand.indexTip)
        val blue = hand.orbOver(hand.middleTip)
        center = (red + blue) * 0.5f + hand.pointing * (hand.size * 0.3f * ease(join))
        size = hand.size
        if (join == 1f) {
            val open = ease(minOf(1f, secondsJoined / OPEN_SECONDS))
            val reach = size * RING_RADIUS * open
            frame.camera.pull(center, size * 2.6f, 0.42f * glow, twist = 0.45f * glow)
            frame.camera.ripple(center, reach, size * 0.45f, size * 0.12f * glow)
            drawJoined(frame, center, reach, glow, lights)
            val flash = 1f - open
            lights.spot(center.x, center.y, size * (0.5f + 0.9f * open), ROSE, 2.5f * flash * glow, heat = 1f)
            return
        }
        // They keep some distance at first, so that there is something to wind up.
        val apart = (red - blue) * 0.5f
        val least = size * 0.36f * ease(minOf(1f, join * 4f))
        val arm = apart.normalizedOrNull()?.times(maxOf(apart.length, least)) ?: ORIGIN
        val way = arm.turned(join * join * TWO_PI * 2.2f) * (1f - ease((join * 1.6f - 0.6f).coerceIn(0f, 1f)))
        val radius = size * ORB_RADIUS * ease(glow)
        val strength = glow * (1f - 0.3f * join)
        for ((isRed, at) in listOf(true to center + way, false to center - way)) {
            frame.camera.pull(at, size * 1.6f, 0.32f * strength, twist = (if (isRed) 0.4f else -0.4f) * strength)
        }
        if (join > 0f) for ((isRed, side) in listOf(true to 1f, false to -1f)) {
            lights.curve(16) { behind ->
                val at = center + way.turned(-behind * 2f * join) * side
                LinePoint(at.x, at.y, radius * 0.55f * (1f - behind), deep(isRed), 1.3f * join * glow * (1f - behind))
            }
        }
        drawOrb(frame, center + way, radius, isRed = true, glow, lights)
        drawOrb(frame, center - way, radius, isRed = false, glow, lights)
    }

    private fun throwOrb(frame: EffectFrame) {
        val top = frame.space.height / 2 - size * 1.2f
        val far = center + Vec3(0f, size * 2.4f, 0f)
        flight = Flight(center, Vec3(far.x * 0.6f, minOf(far.y, top), 0f), List(SHARDS) { Shard(random) })
        join = 0f
        isTouching = false
    }

    /** It rises as a black hole through an ink drawing, sucks the image in, and bursts into violet light. */
    private fun fly(flight: Flight, frame: EffectFrame, lights: LightBatch) {
        val before = flight.age
        flight.age += frame.step
        val age = flight.age
        if (age >= BURST_AT + BURST_SECONDS || !frame.isChosen) {
            this.flight = null
            return
        }
        val at = flight.from + (flight.to - flight.from) * ease(minOf(1f, age / RISE_SECONDS))
        if (age < BURST_AT) return drawFlight(at, age, frame, lights)
        if (before < BURST_AT) repeat(130) {
            val way = direction(random.angle(), size * (1.5f + 9f * random.nextFloat()))
            sparks.add(at.x, at.y, way.x, way.y, size * (0.02f + 0.04f * random.nextFloat()), WHITE, 0.6f + random.nextFloat(), ROSE)
        }
        drawBurst(at, age - BURST_AT, flight.shards, frame)
    }

    private fun drawFlight(at: Vec3, age: Float, frame: EffectFrame, lights: LightBatch) {
        val suck = ease(((age - RISE_SECONDS) / (BURST_AT - RISE_SECONDS)).coerceIn(0f, 1f))
        frame.camera.pull(at, size * (2.6f + 4f * suck), 0.42f + 1.1f * suck, twist = 0.45f + 1.1f * suck)
        if (age < INK_AT) {
            val left = 1f - age / INK_AT
            return drawJoined(frame, at, size * RING_RADIUS * ease(left), 1f, lights)
        }
        // The ball shrinks to a point just before it goes off.
        val hole = size * (0.2f + 0.16f * suck) * ease(minOf(1f, (BURST_AT - age) / 0.12f))
        frame.camera.look = CameraLook(CameraLook.Style.INK, at, amount = 1f, hole = hole, seconds = frame.time)
    }

    private fun drawBurst(at: Vec3, age: Float, shards: List<Shard>, frame: EffectFrame) {
        val part = age / BURST_SECONDS
        val left = 1f - part
        val reach = size * 8f * (1f - left * left)
        frame.camera.ripple(at, reach, size * 1.1f, size * 0.4f * left)
        frame.camera.pull(at, size * 5f, -0.4f * left * left)
        val amount = ease(minOf(1f, left / 0.55f))
        frame.camera.look = CameraLook(CameraLook.Style.BLAST, at, amount, progress = part, seconds = frame.time)
        val slowed = (1f - exp(-2.2f * age)) / 2.2f
        for (shard in shards) {
            val middle = at + direction(shard.angle, size * (shard.start + shard.speed * slowed * 1.6f))
            val radius = size * shard.radius * minOf(1f, left * 2.5f)
            val turn = shard.turn + shard.spin * slowed
            frame.camera.piece(List(SHARD_CORNERS) { corner ->
                val round = corner * TWO_PI / SHARD_CORNERS
                val point = middle + Vec3(cos(round) * radius, sin(round) * radius * shard.slim, 0f).turned(turn)
                MeshPoint(point.x, point.y, point.x, point.y, shade = 0f)
            })
        }
    }

    private companion object {
        /** How far apart the fingertips are, in palm lengths. Closed fingers measure up to 0.25, a V starts at 0.4. */
        const val TOUCHING = 0.28f
        const val APART = 0.38f
        const val JOIN_SECONDS = 1.1f
        const val PART_SECONDS = 0.4f
        const val SECONDS_TO_THROW = 0.7f
        /** How long the ring takes to open. */
        const val OPEN_SECONDS = 0.4f
        const val INK_AT = 0.16f
        const val RISE_SECONDS = 0.6f
        const val BURST_AT = 1.15f
        const val BURST_SECONDS = 1.7f
        const val SHARDS = 46
        const val SHARD_CORNERS = 5
    }
}

/** The orbs chase each other around the palm and leave trails like two brush strokes. */
private class DancingOrbs : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = presence.glow
        val center = hand.center
        fun place(angle: Float) = center + Vec3(cos(angle), sin(angle) * 0.82f, 0f).turned(0.35f) * (hand.size * 1.25f * ease(glow))
        frame.camera.pull(center, hand.size * 2.8f, 0.12f * glow, twist = 0.45f * glow)
        for ((isRed, start) in listOf(true to 0f, false to PI.toFloat())) {
            val angle = start + frame.time * 2.3f
            val at = place(angle)
            frame.camera.pull(at, hand.size * 1.2f, 0.7f * glow)
            lights.curve(34) { behind ->
                val spot = place(angle - behind * 2.7f)
                LinePoint(spot.x, spot.y, hand.size * 0.26f * sin((1f - behind) * PI.toFloat() * 0.55f) * (1f - behind * 0.6f), deep(isRed).mix(light(isRed), 0.3f * behind), 0.95f * glow * (1f - behind))
            }
            drawOrb(frame, at, hand.size * 0.22f * ease(glow), isRed, glow, lights)
        }
    }
}

/** Red and blue threads that curl in from opposite sides. */
private val THREADS = FistStyle(
    colors = RED to BLUE,
    stream = Stream(perSecond = 34f, seconds = 1.2f, tail = 0.24f, points = 9, halfWidth = 0.05f) { progress, mote ->
        val angle = (if (mote.number % 2 == 0) 0f else PI.toFloat()) + (mote.a - 0.5f) * 1.6f + progress * progress * 4f
        direction(angle, 3.4f * (1f - progress))
    },
    outline = Outline.petals(count = 4, depth = 0.25f),
    spin = 1.6f
)

/** Both orbs are pressed into one that struggles in the fist. It leaves small orbs floating on the screen. */
private class PressedOrb(private val random: Random) : ChargedForm(
    random, THREADS, drawnFloaters(10, random, Drift(size = 0.24f, sway = 0.3f, bob = 0.25f, circling = 0.07f, gather = Orbit.ATOM))
) {
    private val sparks = Particles(capacity = 120)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val tremble = direction(phase * 23f, hand.size * 0.03f * full)
        frame.camera.pull(hand.center, hand.size * (2f + 2.2f * full), (0.4f + 1.1f * full) * glow, twist = (0.6f + 2f * full) * glow)
        drawJoined(frame, hand.center + tremble, hand.size * (0.6f + 0.6f * full) * glow, glow, lights)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        frame.camera.pull(it.center, it.radius * 3.6f, 0.7f * it.glow, twist = 0.6f)
        drawOrb(frame, it.center, it.radius * 0.75f, isRed = it.share * 10f % 2f < 0.5f, it.glow, lights)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = sparks.burst(hand, 120, speed = 7f, ROSE to VIOLET, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / 1.1f
        if (left <= 0f) return false
        frame.camera.ripple(hand.center, hand.size * 7f * (1f - left * left), hand.size, hand.size * 0.42f * left)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 2.2f)
        sparks.draw(lights, brightness = 2f)
    }
}
