package com.phamthang.base.engine.render.effect.tech

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.ORIGIN
import com.phamthang.base.engine.render.effect.camera.corners
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.facet
import com.phamthang.base.engine.render.effect.camera.frame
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
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * White light that a prism splits into a rainbow. A fist gathers it, two hands gather it together, and an
 * open hand lets it shoot out.
 */
fun prismBeamForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to Pointer(),
    HandGesture.TWO_FINGERS to PrismOnFingers(),
    HandGesture.OPEN_PALM to RainbowFan(),
    HandGesture.FIST to GatheredLight(random)
)

private val WHITE = LightColor(1f, 0.95f, 0.85f)
private val RAINBOW = listOf(
    LightColor(1f, 0.08f, 0.1f), LightColor(1f, 0.42f, 0.04f), LightColor(1f, 0.88f, 0.08f),
    LightColor(0.12f, 1f, 0.25f), LightColor(0.05f, 0.65f, 1f), LightColor(0.45f, 0.15f, 1f)
)

/** The color at a place in the rainbow, from 0 to 1. Beyond that it starts again. */
private fun rainbow(part: Float): LightColor {
    val place = part.mod(1f) * RAINBOW.size
    return RAINBOW[place.toInt() % RAINBOW.size].mix(RAINBOW[(place.toInt() + 1) % RAINBOW.size], place % 1f)
}

/** A glass prism with light in its edges. It shows the image behind it small and turned around. */
private fun drawPrism(center: Vec3, radius: Float, turn: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
    val shape = corners(3, radius, turn)
    val inner = shape.map { it * 0.45f }
    for (side in 0 until 3) {
        val next = (side + 1) % 3
        val face = listOf(shape[side], shape[next], inner[next], inner[side])
        val out = (shape[side] + shape[next]) * 0.7f
        frame.camera.piece(face.map { MeshPoint(center.x + it.x, center.y + it.y, center.x + it.x * 1.6f + out.x, center.y + it.y * 1.6f + out.y, 0.85f + 0.2f * side) })
        lights.link(center + shape[side], center + inner[side], radius * 0.02f, rainbow(side / 3f + frame.time * 0.2f), glow)
    }
    frame.camera.facet(center, inner, zoom = -2f, shade = 1.2f)
    lights.frame(center, shape, radius * 0.045f, WHITE, 1.4f * glow)
    lights.frame(center, inner, radius * 0.022f, rainbow(frame.time * 0.2f), 1.2f * glow)
}

private class Pointer : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val from = hand.indexTip + hand.pointing * (hand.size * 0.15f)
        val along = hand.pointing
        val across = Vec3(-along.y, along.x, 0f)
        val far = frame.space.height * glow
        // The air shimmers next to the ray.
        repeat(5) { step ->
            val at = from + along * (hand.size * (0.6f + step * 0.9f))
            frame.camera.push(at, hand.size * 0.8f, across * (hand.size * 0.17f * sin(frame.time * 6f - step * 1.4f) * glow))
        }
        lights.line(listOf(0f, 0.5f, 1f).map { val at = from + along * (far * it); LinePoint(at.x, at.y, hand.size * 0.05f, WHITE, 1.9f * glow * (1f - 0.5f * it), heat = 0.9f) })
        for (color in RAINBOW.indices) lights.curve(40) { part ->
            val wave = sin(part * 26f - frame.time * 8f + color * TWO_PI / RAINBOW.size)
            val at = from + along * (far * part) + across * (hand.size * 0.17f * wave * minOf(1f, part * 6f))
            LinePoint(at.x, at.y, hand.size * 0.026f, RAINBOW[color], 1.25f * glow * (1f - 0.6f * part) * (0.6f + 0.4f * wave))
        }
        repeat(3) { bead ->
            val at = from + along * (far * (frame.time * 0.55f + bead / 3f).mod(1f))
            lights.star(at, hand.size * 0.55f, rainbow(bead / 3f + frame.time * 0.3f), glow, turn = frame.time * 2f)
        }
        lights.star(from, hand.size * (0.95f + 0.12f * sin(frame.time * 11f)), WHITE, glow, turn = 0.4f)
        lights.spot(from.x, from.y, hand.size * 0.22f, WHITE, 1.6f * glow, heat = 1f)
    }
}

/** A prism between two fingertips. White light comes in from below and leaves it as a rainbow. */
private class PrismOnFingers : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val center = hand.overFingers(0.7f)
        val along = kotlin.math.atan2(hand.pointing.y, hand.pointing.x)
        val sway = 0.16f * sin(frame.time * 1.1f)
        for (tip in listOf(hand.indexTip, hand.middleTip)) {
            lights.link(tip, center, hand.size * 0.04f, WHITE, 1.6f * glow)
            lights.spot(tip.x, tip.y, hand.size * 0.14f, WHITE, 1.4f * glow, heat = 0.9f)
        }
        RAINBOW.forEachIndexed { index, color ->
            val part = index / (RAINBOW.size - 1f) - 0.5f
            val angle = along + sway - part * 0.95f
            val far = frame.space.height * 0.9f * glow
            val flow = 0.75f + 0.25f * sin(frame.time * 5f - index)
            lights.curve(7) { out ->
                val at = center + direction(angle, hand.size * 0.3f + far * out)
                LinePoint(at.x, at.y, hand.size * 0.05f + far * 0.085f * out, color, 0.85f * flow * glow * (1f - 0.75f * out))
            }
            val glint = center + direction(angle, far * (frame.time * 0.5f + index * 0.17f).mod(1f))
            lights.star(glint, hand.size * 0.32f, color, glow, turn = angle)
        }
        drawPrism(center, hand.size * 0.62f * glow, sway, glow, frame, lights)
    }
}

/** A rainbow opens like a peacock's tail around the palm. */
private class RainbowFan : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val size = hand.size * glow
        frame.camera.ripple(hand.center, size * (1.75f + 0.12f * sin(frame.time * 2.4f)), hand.size * 0.6f, hand.size * 0.14f * glow)
        repeat(RAYS) { ray ->
            val part = ray / RAYS.toFloat()
            val angle = part * TWO_PI + frame.time * 0.22f
            val pulse = 0.55f + 0.45f * sin(frame.time * 3f - ray * TWO_PI * 5 / RAYS)
            val color = rainbow(part * 2f + frame.time * 0.08f)
            lights.curve(5) { out ->
                val at = hand.center + direction(angle, size * (1.12f + out * (0.75f + 0.4f * pulse)))
                LinePoint(at.x, at.y, hand.size * (0.075f - 0.045f * out), color, 1.4f * glow * (1f - 0.65f * out), heat = 0.18f * (1f - out))
            }
            val tip = hand.center + direction(angle, size * (1.98f + 0.4f * pulse))
            lights.spot(tip.x, tip.y, hand.size * (0.05f + 0.035f * pulse), color, 1.8f * glow, heat = 0.7f)
        }
        RAINBOW.forEachIndexed { index, color ->
            val shape = corners(3, size * (1.02f - 0.045f * index), frame.time * 0.35f + index * 0.07f)
            lights.frame(hand.center, shape, hand.size * 0.017f, color, 1.1f * glow)
        }
        repeat(3) { index ->
            val at = hand.center + direction(index * TWO_PI / 3 - frame.time * 0.5f, size * 1.46f)
            drawPrism(at, size * 0.27f, frame.time * 1.2f + index, glow, frame, lights)
        }
    }

    private companion object {
        const val RAYS = 42
    }
}

/** Every light has its own color of the rainbow and swings from side to side on its way in. */
private val COLORS_IN = FistStyle(
    colors = LightColor(0.05f, 0.65f, 1f) to LightColor(1f, 0.3f, 0.3f),
    stream = Stream(perSecond = 36f, seconds = 1f, tail = 0.26f, points = 10, halfWidth = 0.036f) { progress, mote ->
        val out = 3.7f * (1f - progress)
        val angle = mote.a * TWO_PI
        direction(angle, out) + direction(angle + TWO_PI / 4, 0.4f * sin(progress * 11f + mote.b * 6f) * (1f - progress))
    },
    outline = Outline.polygon(6),
    spin = 0.7f
)

/**
 * A ball of light in the fist, or between both hands when they are close to each other. Opening the hand
 * sends out a wide beam in the direction of the fingers.
 */
private class GatheredLight(random: Random) : ChargedForm(
    random, COLORS_IN, drawnFloaters(10, random, Drift(size = 0.27f, rock = 0.9f, sway = 0.22f, bob = 0.24f, circling = -0.06f, gather = Orbit.ATOM))
) {
    /** Where the ball is, seen from the hand, in palm lengths. */
    private var aside = ORIGIN

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val other = frame.other?.takeIf { (it.center - hand.center).length < hand.size * REACH_OF_TWO }
        val target = if (other == null) ORIGIN else (other.center - hand.center) * (0.5f / hand.size)
        aside += (target - aside) * minOf(1f, frame.step * 6f)
        val center = hand.center + aside * hand.size
        val radius = hand.size * (0.35f + 0.5f * full) * (1f + 0.05f * sin(phase * 15f)) * glow
        frame.camera.pull(center, hand.size * (2.2f + 1.6f * full), (0.3f + 0.8f * full) * glow)
        lights.spot(center.x, center.y, radius * 3.2f, rainbow(phase * 0.15f), 0.65f * glow)
        lights.spot(center.x, center.y, radius * 1.2f, WHITE, (0.9f + 0.9f * full) * glow, heat = 1f)
        RAINBOW.forEachIndexed { index, color ->
            lights.curve(30) { behind ->
                val angle = phase * 4f + index * 1.05f - behind * 4f
                val at = center + Vec3(cos(angle), sin(angle) * 0.34f, 0f).turned(index * PI.toFloat() / RAINBOW.size) * (radius * 1.75f)
                LinePoint(at.x, at.y, hand.size * 0.045f * (1f - behind), color, 1.7f * glow * (1f - behind), heat = 0.4f * (1f - behind))
            }
        }
        if (other != null) lights.link(hand.center, center, hand.size * 0.07f, WHITE, 0.9f * glow)
        if (full > 0.95f) lights.star(center, hand.size * 2.6f, WHITE, 0.8f * glow, turn = phase * 0.5f)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val radius = it.radius * ease(it.glow)
        drawPrism(it.center, radius, frame.time * (0.5f + 0.3f * it.share) + index, it.glow, frame, lights)
        repeat(3) { ray ->
            val angle = frame.time * 0.5f + index * 1.7f + ray * 0.2f
            val tip = it.center + direction(angle, radius * 2.6f)
            lights.line(listOf(
                LinePoint(it.center.x, it.center.y, radius * 0.06f, rainbow(ray / 3f), it.glow),
                LinePoint(tip.x, tip.y, radius * 0.24f, rainbow(ray / 3f), 0f)
            ))
        }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / BEAM_SECONDS
        if (part >= 1f) return false
        val left = 1f - part
        val strength = minOf(1f, age * 12f) * minOf(1f, left * 2.2f)
        val along = hand.pointing
        val across = Vec3(-along.y, along.x, 0f)
        val from = hand.center + aside * hand.size
        val far = frame.space.height * 1.3f * ease(minOf(1f, age * 5f))
        frame.camera.shake(direction(age * 67f, hand.size * 0.035f * strength))
        // The beam pushes the image to both sides.
        repeat(6) { step ->
            val at = from + along * (hand.size * (1f + step * 1.3f))
            for (side in listOf(-1f, 1f)) frame.camera.push(at + across * (side * hand.size * 0.9f), hand.size * 1.6f, across * (side * hand.size * 0.42f * strength))
        }
        val width = hand.size * 0.62f * strength
        lights.curve(10) { out ->
            val at = from + along * (far * out)
            LinePoint(at.x, at.y, width * (0.45f + 0.35f * out), WHITE, 1.15f * strength, heat = 0.75f)
        }
        RAINBOW.forEachIndexed { index, color ->
            val lane = (index / (RAINBOW.size - 1f) - 0.5f) * 2f
            for (strand in 0 until 2) lights.curve(36) { out ->
                val swing = lane * 0.75f + 0.3f * sin(out * 15f - age * 22f + index * 1.1f + strand * PI.toFloat())
                val at = from + along * (far * out) + across * (width * 1.35f * swing * (0.5f + 0.6f * out))
                LinePoint(at.x, at.y, hand.size * 0.085f * strength, color, 1.3f * strength, heat = 0.12f)
            }
        }
        repeat(5) { ring ->
            val out = (age * 1.5f + ring / 5f).mod(1f)
            lights.ring(from + along * (far * out), width * (1.6f + out), hand.size * 0.05f, rainbow(ring / 5f), 1.3f * strength * (1f - out), flatness = 0.28f, slant = kotlin.math.atan2(across.y, across.x))
        }
        lights.spot(from.x, from.y, hand.size * 1.05f, WHITE, 1.2f * strength, heat = 0.8f)
        return true
    }

    private companion object {
        /** How close both hands have to be, in palm lengths. */
        const val REACH_OF_TWO = 4.5f
        const val BEAM_SECONDS = 1.9f
    }
}
