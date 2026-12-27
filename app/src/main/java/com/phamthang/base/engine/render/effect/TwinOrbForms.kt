package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * A red orb of embers and a blue orb of water, which bend the camera image around them.
 *
 * One finger carries the red one, and a second finger adds the blue one. When the fingers touch, the orbs
 * wind into each other and become one. Opening the hand then throws it.
 */
fun twinOrbForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SingleOrb(random),
    HandGesture.TWO_FINGERS to JoiningOrbs(random),
    HandGesture.OPEN_PALM to DancingOrbs(),
    HandGesture.FIST to PressedOrb(random)
)

private val RED = LightColor(1f, 0.05f, 0.03f)
private val EMBER = LightColor(1f, 0.42f, 0.08f)
private val BLUE = LightColor(0.03f, 0.16f, 1f)
private val FOAM = LightColor(0.15f, 0.7f, 1f)
private val PEARL = LightColor(1f, 0.72f, 0.35f)

private fun deep(isRed: Boolean) = if (isRed) RED else BLUE
private fun light(isRed: Boolean) = if (isRed) EMBER else FOAM

/** Bands that wind around a ball, on the side that the viewer sees. */
private fun LightBatch.bands(center: Vec3, radius: Float, count: Int, turn: Float, slant: Float, brightness: Float, color: (Int) -> LightColor) =
    repeat(count) { band ->
        curve(BAND_POINTS) { part ->
            val around = (part - 0.5f) * PI.toFloat()
            val height = 0.75f * sin(around * 1.3f + turn + band * TWO_PI / count)
            val across = cos(height * PI.toFloat() / 2) * sin(around)
            val at = Vec3(across, sin(height * PI.toFloat() / 2), 0f).turned(slant) * radius
            val facing = cos(around)
            LinePoint(center.x + at.x, center.y + at.y, radius * (0.05f + 0.1f * facing), color(band), brightness * facing, heat = 0.25f * facing)
        }
    }

private const val BAND_POINTS = 14

/** Embers have flames that lick upwards, and water has drops that circle around it. */
private fun drawOrb(frame: EffectFrame, center: Vec3, radius: Float, isRed: Boolean, glow: Float, lights: LightBatch) {
    if (glow <= 0f || radius <= 0f) return
    val time = frame.time
    val color = deep(isRed)
    val bright = light(isRed)
    frame.camera.shadow(center, radius * 1.45f, 0.8f * glow, soft = 0.55f)
    lights.spot(center.x, center.y, radius * 3.4f, color, 0.75f * glow)
    lights.streak(center.x, center.y, radius * 1.5f, radius * 1.5f, 0f, color, 1.15f * glow)
    lights.bands(center, radius * 0.92f, count = 3, turn = time * if (isRed) 3.1f else -2.6f, slant = if (isRed) 0.5f else -0.5f, 0.95f * glow) { bright }
    if (isRed) {
        repeat(FLAMES) { flame ->
            val side = (flame + 0.5f) / FLAMES - 0.5f
            val flicker = 0.6f + 0.4f * sin(time * (9f + flame % 3 * 2.3f) + flame * 2.1f)
            val base = direction(TWO_PI / 4 - side * 3.6f, radius * 0.9f)
            val height = radius * (1.25f - 1.5f * side * side) * flicker
            lights.curve(6) { part ->
                val sway = sin(time * 7f + part * 4f + flame) * radius * 0.14f * part
                LinePoint(
                    center.x + base.x * (1f - 0.55f * part) + sway, center.y + base.y + height * part,
                    radius * 0.2f * (1f - part) + radius * 0.02f, color.mix(bright, part), 1.1f * glow * (1f - part * 0.8f)
                )
            }
        }
    } else {
        repeat(DROPS) { drop ->
            val slant = if (drop % 2 == 0) 0.5f else -0.6f
            lights.curve(12) { behind ->
                val angle = time * 4.4f + drop * TWO_PI / DROPS - behind * 1.5f
                val at = Vec3(cos(angle) * 1.55f, sin(angle) * 0.42f, 0f).turned(slant) * radius
                val near = 0.62f - 0.38f * sin(angle)
                LinePoint(center.x + at.x, center.y + at.y, radius * 0.11f * (1f - behind), bright, 1.5f * glow * near * (1f - behind), heat = 0.5f * (1f - behind))
            }
        }
    }
    lights.spot(center.x - radius * 0.28f, center.y + radius * 0.32f, radius * 0.4f, bright, 0.9f * glow, heat = 0.9f)
}

private const val FLAMES = 9
private const val DROPS = 4

/** Red and blue marbled around a golden heart. It draws the camera image in from far. */
private fun drawJoined(frame: EffectFrame, center: Vec3, radius: Float, glow: Float, lights: LightBatch) {
    val time = frame.time
    val beat = 1f + 0.06f * sin(time * 9f)
    val size = radius * beat
    frame.camera.shadow(center, size * 1.7f, 0.8f * glow, soft = 0.6f)
    lights.spot(center.x, center.y, size * 4.2f, PEARL.mix(RED, 0.35f), 0.5f * glow)
    lights.streak(center.x, center.y, size * 1.4f, size * 1.4f, 0f, PEARL.mix(RED, 0.5f), 0.75f * glow)
    lights.bands(center, size, count = 6, turn = time * 3.4f, slant = time * 0.7f, 1.35f * glow) { if (it % 2 == 0) RED else BLUE }
    lights.spot(center.x, center.y, size * 0.75f, PEARL, 1.2f * glow, heat = 1f)
    // Two arms of light that are wound up into the ball.
    for (isRed in listOf(true, false)) {
        lights.curve(30) { out ->
            val angle = time * 5f + (if (isRed) 0f else PI.toFloat()) - out * 4.4f
            val at = Vec3(cos(angle), sin(angle) * 0.72f, 0f).turned(0.4f) * (size * (1.1f + 1.9f * out))
            LinePoint(center.x + at.x, center.y + at.y, size * 0.13f * (1f - out) + size * 0.02f, light(isRed).mix(deep(isRed), out), 1.7f * glow * (1f - out), heat = 0.5f * (1f - out))
        }
    }
}

private const val ORB_RADIUS = 0.3f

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
        frame.camera.pull(center, hand.size * 1.8f, 0.55f * presence.glow, twist = 0.6f * presence.glow)
        drawOrb(frame, center, radius, isRed = true, presence.glow, lights)
        if (frame.hand != null) repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), hand.size * (0.4f + random.nextFloat()))
            sparks.add(center.x, center.y, way.x, way.y + hand.size, hand.size * 0.045f, EMBER, lifetime = 0.9f, endColor = RED)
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
    private var secondsAway = 0f
    private var center = ORIGIN
    private var size = 0f

    private var flight: Flight? = null

    /** The joined orb after it was thrown. */
    private class Flight(val from: Vec3, val to: Vec3) {
        var age = 0f
    }

    override val isFinishing: Boolean get() = flight != null

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.8f)
        sparks.draw(lights, brightness = 2f)
        flight?.let { return fly(it, frame, lights) }
        val hand = presence.update(frame)
        secondsAway = if (frame.hand != null) 0f else secondsAway + frame.step
        if (join == 1f && frame.gesture == HandGesture.OPEN_PALM && secondsAway < SECONDS_TO_THROW && frame.isChosen) return throwOrb(frame)
        if (hand == null) {
            join = 0f
            isTouching = false
            return
        }
        if (frame.hand != null) follow(hand, frame.step)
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
            frame.camera.pull(center, size * 3.1f, 1.1f * glow, twist = 1.5f * glow)
            val wave = (frame.time * 0.8f).mod(1f)
            frame.camera.ripple(center, size * 3.4f * wave, size * 0.5f, size * 0.09f * (1f - wave) * glow)
            drawJoined(frame, center, size * 0.46f * ease(glow), glow, lights)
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
            frame.camera.pull(at, size * 1.6f, 0.5f * strength, twist = (if (isRed) 0.5f else -0.5f) * strength)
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
        flight = Flight(center, Vec3(far.x * 0.6f, minOf(far.y, top), 0f))
        join = 0f
        isTouching = false
    }

    /** It rises, sucks the image in, and bursts into red and blue ribbons. */
    private fun fly(flight: Flight, frame: EffectFrame, lights: LightBatch) {
        val before = flight.age
        flight.age += frame.step
        val age = flight.age
        val rise = ease(minOf(1f, age / RISE_SECONDS))
        val at = flight.from + (flight.to - flight.from) * rise
        val suck = ease(((age - RISE_SECONDS * 0.7f) / SUCK_SECONDS).coerceIn(0f, 1f))
        val burst = age - BURST_AT
        if (burst < 0f) {
            frame.camera.pull(at, size * (3.1f + 5f * suck), 1.1f + 1.6f * suck, twist = 1.5f + 2.6f * suck)
            drawJoined(frame, at, size * (0.46f - 0.3f * suck), 1f, lights)
            repeat(14) { ray ->
                val angle = ray * TWO_PI / 14 + 0.3f * sin(ray * 5f)
                val way = (1.6f - (age * 1.7f + ray * 0.37f).mod(1f)) * 3f * size
                val spot = at + direction(angle, way)
                lights.streak(spot.x, spot.y, size * 0.5f * suck, size * 0.03f, angle, light(ray % 2 == 0), 1.4f * suck, heat = 0.5f)
            }
            return
        }
        if (before < BURST_AT) repeat(200) {
            val isRed = it % 2 == 0
            val way = direction(random.angle(), size * (1.5f + 9f * random.nextFloat()))
            sparks.add(at.x, at.y, way.x, way.y, size * (0.03f + 0.06f * random.nextFloat()), light(isRed), 0.7f + random.nextFloat(), deep(isRed))
        }
        val part = burst / BURST_SECONDS
        if (part >= 1f || !frame.isChosen) {
            this.flight = null
            return
        }
        drawBurst(at, part, frame, lights)
    }

    private fun drawBurst(at: Vec3, part: Float, frame: EffectFrame, lights: LightBatch) {
        val left = 1f - part
        val reach = size * 8f * (1f - left * left)
        repeat(3) { echo ->
            val wave = reach * (1f - 0.24f * echo)
            frame.camera.ripple(at, wave, size * 1.1f, size * 0.5f * left)
        }
        frame.camera.pull(at, size * 5f, -0.45f * left * left, twist = -2.2f * left * left)
        lights.spot(at.x, at.y, size * (1.5f + 3f * part), PEARL, 2.2f * left * left * left, heat = 1.2f)
        repeat(RIBBONS) { ribbon ->
            val isRed = ribbon % 2 == 0
            lights.curve(26) { out ->
                val angle = ribbon * TWO_PI / RIBBONS + out * 2.3f * (0.4f + part) + part * 0.8f
                val place = at + direction(angle, reach * out)
                val width = size * 0.42f * sin(out * PI.toFloat()) * left
                LinePoint(place.x, place.y, width + size * 0.015f, deep(isRed).mix(light(isRed), out), 1.5f * left * (1f - 0.5f * out), heat = 0.3f * left)
            }
        }
    }

    private companion object {
        /** How far apart the fingertips are, in palm lengths. Closed fingers measure up to 0.25, a V starts at 0.4. */
        const val TOUCHING = 0.28f
        const val APART = 0.38f
        const val JOIN_SECONDS = 1.1f
        const val PART_SECONDS = 0.4f
        const val SECONDS_TO_THROW = 0.7f
        const val RISE_SECONDS = 0.55f
        const val SUCK_SECONDS = 0.6f
        const val BURST_AT = 1.05f
        const val BURST_SECONDS = 1.5f
        const val RIBBONS = 10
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
            drawOrb(frame, at, hand.size * 0.27f * ease(glow), isRed, glow, lights)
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
        drawJoined(frame, hand.center + tremble, hand.size * (0.3f + 0.35f * full) * glow, glow, lights)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        frame.camera.pull(it.center, it.radius * 3.6f, 0.7f * it.glow, twist = 0.6f)
        drawOrb(frame, it.center, it.radius * 0.75f, isRed = it.share * 10f % 2f < 0.5f, it.glow, lights)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = sparks.burst(hand, 120, speed = 7f, EMBER to FOAM, random)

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
