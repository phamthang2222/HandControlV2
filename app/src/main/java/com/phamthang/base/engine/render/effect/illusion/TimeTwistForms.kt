package com.phamthang.base.engine.render.effect.illusion

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.settling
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
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.ring
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Old clocks whose hands turn the camera image with them, until a fist winds all of it up. */
fun timeTwistForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FingerClock(),
    HandGesture.TWO_FINGERS to HourGlass(),
    HandGesture.OPEN_PALM to Clockwork(),
    HandGesture.FIST to WoundUpTime(random)
)

private val BRASS = LightColor(1f, 0.55f, 0.12f)
private val MINT = LightColor(0.1f, 0.95f, 0.62f)
private val SAND = LightColor(1f, 0.78f, 0.36f)

/** A ring with teeth. */
private fun LightBatch.gear(center: Vec3, radius: Float, teeth: Int, turn: Float, halfWidth: Float, color: LightColor, brightness: Float) {
    val points = teeth * 4
    curve(points, isClosed = true) { part ->
        val step = (part * points + 0.5f).toInt()
        val far = if (step % 4 < 2) radius else radius * 0.88f
        val at = center + direction(part * TWO_PI + turn, far)
        LinePoint(at.x, at.y, halfWidth, color, brightness, heat = 0.25f * brightness)
    }
}

/** A clock face with twelve marks. Its long hand goes around [turn], in radians, and drags a fan of light along. */
private fun LightBatch.clock(center: Vec3, radius: Float, turn: Float, brightness: Float) {
    if (radius <= 0f || brightness <= 0f) return
    ring(center, radius, radius * 0.05f, BRASS, 1.6f * brightness, heat = 0.4f)
    ring(center, radius * 0.62f, radius * 0.025f, MINT, 0.9f * brightness)
    for (mark in 0 until 12) {
        val angle = mark * TWO_PI / 12
        val at = center + direction(angle, radius * 0.83f)
        val isBig = mark % 3 == 0
        streak(at.x, at.y, radius * if (isBig) 0.15f else 0.09f, radius * if (isBig) 0.045f else 0.028f, angle, if (isBig) MINT else BRASS, 1.8f * brightness, heat = 0.5f)
    }
    repeat(7) { behind ->
        val at = direction(turn - behind * 0.09f, radius * 0.72f)
        line(listOf(
            LinePoint(center.x, center.y, radius * 0.03f, MINT, brightness * (1f - behind / 7f), heat = if (behind == 0) 0.8f else 0f),
            LinePoint(center.x + at.x, center.y + at.y, radius * 0.045f, MINT, 1.3f * brightness * (1f - behind / 7f), heat = if (behind == 0) 0.8f else 0f)
        ))
    }
    val short = direction(turn / 12f, radius * 0.45f)
    line(listOf(
        LinePoint(center.x, center.y, radius * 0.06f, SAND, 1.6f * brightness, heat = 0.6f),
        LinePoint(center.x + short.x, center.y + short.y, radius * 0.03f, SAND, 1.6f * brightness, heat = 0.6f)
    ))
    spot(center.x, center.y, radius * 0.13f, SAND, 1.6f * brightness, heat = 1f)
}

private class FingerClock : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val center = hand.overIndex(0.75f)
        val breath = sin(frame.time * 1.6f)
        frame.camera.pull(center, hand.size * 2f, 0.5f * glow, twist = -(2.4f + 1.1f * breath) * glow)
        frame.camera.shadow(center, hand.size * 0.66f, 0.45f * glow, soft = 0.35f)
        lights.halo(center, hand.size * 0.6f, BRASS, 0.8f * glow)
        lights.clock(center, hand.size * 0.52f * glow, turn = -frame.time * 4.2f, glow)
        lights.gear(center, hand.size * 0.72f * glow, teeth = 16, frame.time * 0.8f, hand.size * 0.016f, SAND, 0.9f * glow)
    }
}

/** A clock on each fingertip. Sand runs in a loop from one to the other, and the image turns against itself. */
private class HourGlass : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val middle = hand.overFingers(0.95f)
        val apart = hand.indexTip - hand.middleTip
        val side = (Vec3(apart.x, apart.y, 0f).normalizedOrNull() ?: Vec3(1f, 0f, 0f)) * (hand.size * 0.78f)
        for ((way, at) in listOf(1f to middle + side, -1f to middle - side)) {
            frame.camera.pull(at, hand.size * 1.35f, 0.35f * glow, twist = way * (2f + 0.7f * sin(frame.time * 2f)) * glow)
            frame.camera.shadow(at, hand.size * 0.5f, 0.4f * glow, soft = 0.4f)
            lights.halo(at, hand.size * 0.46f, BRASS, 0.7f * glow)
            lights.clock(at, hand.size * 0.4f * glow, turn = way * frame.time * 5f, glow)
        }
        val across = side.turned(TWO_PI / 4)
        repeat(GRAINS) { grain ->
            val angle = grain * TWO_PI / GRAINS + frame.time * 1.5f
            val at = middle + side * (1.75f * sin(angle)) + across * (1.05f * sin(angle * 2f) * 0.75f)
            val twinkle = 0.5f + 0.5f * sin(grain * 2.4f + frame.time * 6f)
            lights.spot(at.x, at.y, hand.size * (0.03f + 0.03f * twinkle), SAND, 1.6f * glow * (0.4f + 0.6f * twinkle), heat = 0.7f)
        }
    }

    private companion object {
        const val GRAINS = 64
    }
}

/** Wheels within wheels around the palm. The image between them turns one way and then the other. */
private class Clockwork : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val size = hand.size * glow
        // The wheels tick on, and the image follows with a jerk.
        val tick = frame.time * 1.5f
        val steps = tick.toInt() + ease((tick.mod(1f) * 3f).coerceAtMost(1f))
        val swing = sin(steps * PI.toFloat() / 4)
        frame.camera.pull(hand.center, hand.size * 3.6f, 0.2f * glow, twist = 1.1f * swing * glow)
        frame.camera.ripple(hand.center, size * 1.75f, hand.size * 0.45f, hand.size * 0.1f * glow)
        lights.gear(hand.center, size * 1.5f, teeth = 24, steps * TWO_PI / 24, hand.size * 0.032f, BRASS, 1.5f * glow)
        lights.ring(hand.center, size * 1.24f, hand.size * 0.02f, SAND, 1.1f * glow)
        lights.gear(hand.center, size * 1.08f, teeth = 18, -steps * TWO_PI / 18, hand.size * 0.024f, MINT, 1.3f * glow)
        repeat(6) { wheel ->
            val angle = wheel * TWO_PI / 6 + steps * TWO_PI / 48
            val at = hand.center + direction(angle, size * 1.84f)
            val way = if (wheel % 2 == 0) 1f else -1f
            lights.gear(at, size * 0.3f, teeth = 9, way * steps * 0.6f, hand.size * 0.02f, if (wheel % 2 == 0) MINT else BRASS, 1.3f * glow)
            lights.spot(at.x, at.y, size * 0.09f, SAND, 1.5f * glow, heat = 0.8f)
        }
        repeat(60) { mark ->
            val angle = mark * TWO_PI / 60
            val isLit = mark == (-steps * 5f).toInt().mod(60)
            val at = hand.center + direction(angle, size * 1.16f)
            lights.streak(at.x, at.y, hand.size * 0.05f, hand.size * 0.014f, angle, if (isLit) MINT else SAND, (if (isLit) 2.4f else 0.8f) * glow)
        }
    }
}

/** Grains of sand on spirals that all turn the same way. */
private val SANDSTORM = FistStyle(
    colors = SAND to MINT,
    stream = Stream(perSecond = 60f, seconds = 1.5f, tail = 0.12f, points = 6, halfWidth = 0.028f) { progress, mote ->
        val left = 1f - progress
        direction(mote.a * TWO_PI - 7f * progress * progress, 4.2f * left * (0.6f + 0.4f * mote.b))
    },
    outline = Outline.petals(count = 24, depth = 0.08f),
    spin = -2f
)

/** Winds the whole image into the fist. When the hand opens, it swings back like a spring. */
private class WoundUpTime(random: Random) : ChargedForm(
    random, SANDSTORM, drawnFloaters(9, random, Drift(size = 0.4f, rock = 0.2f, sway = 0.22f, pace = 0.9f, gather = Orbit.WHEEL))
) {
    private var wound = 0f

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        wound = full * glow
        frame.camera.pull(hand.center, reach(hand, frame), 0.3f + 2.1f * wound, twist = -(0.8f + 4.6f * wound + 0.25f * sin(frame.time * 3f)) * glow)
        frame.camera.shadow(hand.center, hand.size * (0.5f + 0.5f * full), 0.85f * glow, soft = 0.7f)
        lights.halo(hand.center, hand.size * 0.95f, BRASS, 0.7f * glow)
        lights.clock(hand.center, hand.size * (0.7f + 0.15f * full) * glow, turn = -phase * 6f, glow)
        lights.gear(hand.center, hand.size * (1.7f - 0.6f * full), teeth = 20, phase * 0.8f, hand.size * 0.03f, SAND, 1.2f * glow)
    }

    private fun reach(hand: HandInSpace, frame: EffectFrame) = maxOf(hand.size * 4f, frame.space.height * 0.5f)

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val way = if (it.share * 9f % 2f < 0.5f) 1f else -1f
        frame.camera.pull(it.center, it.radius * 2.4f, 0.3f * it.glow, twist = way * 2f * it.glow)
        frame.camera.shadow(it.center, it.radius * 1.2f, 0.4f * it.glow, soft = 0.4f)
        lights.clock(it.center, it.radius, turn = way * frame.time * 3f + it.share * 9f, it.glow)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        if (age > UNWIND_SECONDS) return false
        val swing = settling(age, pace = 5.5f, calm = 1.5f) * (1f - age / UNWIND_SECONDS)
        frame.camera.pull(hand.center, reach(hand, frame), 1.6f * maxOf(0f, swing), twist = -5f * wound.coerceAtLeast(0.4f) * swing)
        repeat(3) { ring ->
            val part = (age - ring * 0.22f) / 1.5f
            if (part in 0f..1f) lights.gear(
                hand.center, hand.size * 6f * part, teeth = 24 + ring * 6, age * (if (ring % 2 == 0) 1.4f else -1.4f),
                hand.size * 0.05f * (1f - part) + 0.004f, if (ring % 2 == 0) BRASS else MINT, 1.8f * (1f - part)
            )
        }
        return true
    }

    private companion object {
        const val UNWIND_SECONDS = 2.6f
    }
}

