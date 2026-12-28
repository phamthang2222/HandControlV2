package com.phamthang.base.engine.render.effect.cosmos

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.ORIGIN
import com.phamthang.base.engine.render.effect.camera.corners
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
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
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Holes in the camera image that lead to a night sky full of northern lights. */
fun starGateForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to KeyHole(random),
    HandGesture.TWO_FINGERS to WormHole(),
    HandGesture.OPEN_PALM to Gate(random),
    HandGesture.FIST to FallingNight(random)
)

private val AURORA = LightColor(0.06f, 1f, 0.6f)
private val DUSK = LightColor(1f, 0.25f, 0.5f)
private val NIGHT = LightColor(0.12f, 0.2f, 0.95f)
private val STARLIGHT = LightColor(0.75f, 0.88f, 1f)

/** Stars that keep their places, seen through an opening. */
private class Sky(random: Random, count: Int) {

    private class Star(val x: Float, val y: Float, val size: Float, val phase: Float, val color: LightColor)

    private val stars = List(count) {
        Star(random.nextFloat() * 2f - 1f, random.nextFloat() * 2f - 1f, 0.35f + random.nextFloat() * random.nextFloat(), random.angle(), STARLIGHT.mix(if (it % 3 == 0) DUSK else AURORA, 0.4f * random.nextFloat()))
    }

    /** Shows the stars that are within [radius]. They drift past, so that the sky seems far behind the hole. */
    fun draw(center: Vec3, radius: Float, starSize: Float, time: Float, brightness: Float, lights: LightBatch) = stars.forEach { star ->
        val x = (star.x + 1f + time * 0.03f).mod(2f) - 1f
        val away = x * x + star.y * star.y
        if (away < 0.92f) {
            val light = (0.55f + 0.45f * sin(time * 2.5f + star.phase)) * (1f - away * away)
            lights.spot(center.x + x * radius, center.y + star.y * radius, starSize * star.size, star.color, 2f * light * brightness, heat = 1f)
        }
    }
}

/** Curtains of light that wave through an opening. */
private fun LightBatch.aurora(center: Vec3, radius: Float, time: Float, brightness: Float) = repeat(3) { curtain ->
    val high = (curtain - 1) * 0.42f
    val rays = 18
    repeat(rays) { ray ->
        val x = (ray + 0.5f) / rays * 2f - 1f
        val y = high + 0.2f * sin(x * 3.2f + time * 0.9f + curtain * 2f) + 0.08f * sin(x * 7f - time * 1.4f)
        val room = 1f - (x * x + y * y)
        if (room > 0.08f) {
            val tall = minOf(0.34f, room * 0.55f)
            streak(
                center.x + x * radius, center.y + (y + tall * 0.55f) * radius, radius * tall, radius * 0.085f, TWO_PI / 4 + x * 0.25f,
                AURORA.mix(if (curtain == 1) DUSK else NIGHT, 0.5f + 0.5f * sin(x * 2f + time * 0.5f + curtain)), 0.55f * brightness * (0.65f + 0.35f * sin(x * 13f + time * 2.2f))
            )
        }
    }
}

/** The bright edge of a hole, with licks of light that run around it. */
private fun LightBatch.rim(center: Vec3, radius: Float, size: Float, time: Float, brightness: Float, color: LightColor = AURORA, other: LightColor = DUSK) {
    for (band in 0 until 3) curve(56, isClosed = true) { part ->
        val angle = part * TWO_PI
        val wave = 1f + 0.035f * sin(angle * (5 + band) + time * (3f + band)) + 0.02f * sin(angle * 11f - time * 4f)
        val at = center + direction(angle, radius * wave * (1f + 0.03f * band))
        val run = 0.55f + 0.45f * sin(angle * 2f - time * 3f + band * 2f)
        LinePoint(at.x, at.y, size * (if (band == 0) 0.03f else 0.055f), color.mix(other, 0.5f + 0.5f * sin(angle + time + band)), brightness * (0.4f + 1.4f * run), heat = if (band == 0) 0.6f * run else 0f)
    }
    ring(center, radius * 1.1f, size * 0.26f, color, 0.4f * brightness)
}

/** Cuts a hole into the image. The image around it is drawn in a little. */
private fun EffectFrame.hole(center: Vec3, radius: Float, glow: Float, draw: Float = 0.5f) {
    camera.pull(center, radius * 2.4f, draw * glow, twist = 0.5f * glow)
    camera.shadow(center, radius * 1.04f, 0.94f * glow, soft = 0.06f, points = 40)
}

private class KeyHole(random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)
    private val sky = Sky(random, count = 26)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val center = hand.overIndex(0.72f)
        val radius = hand.size * 0.48f * glow
        frame.hole(center, radius, glow)
        lights.aurora(center, radius, frame.time, 0.9f * glow)
        sky.draw(center, radius, hand.size * 0.05f, frame.time, glow, lights)
        lights.rim(center, radius, hand.size, frame.time, glow)
        // A comet circles it.
        lights.curve(18) { behind ->
            val angle = frame.time * 2.6f - behind * 1.7f
            val at = center + Vec3(cos(angle), sin(angle) * 0.4f, 0f).turned(0.5f) * (radius * 1.75f)
            LinePoint(at.x, at.y, hand.size * 0.05f * (1f - behind), STARLIGHT.mix(AURORA, behind), 2f * glow * (1f - behind) * (0.65f - 0.35f * sin(angle)), heat = 0.8f * (1f - behind))
        }
    }
}

/** Two holes that are one: each shows what is around the other, and light travels through. */
private class WormHole : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val apart = hand.indexTip - hand.middleTip
        val side = (Vec3(apart.x, apart.y, 0f).normalizedOrNull() ?: Vec3(1f, 0f, 0f)) * (hand.size * 0.95f)
        val middle = hand.overFingers(0.8f)
        val radius = hand.size * 0.52f * glow
        val mouths = listOf(middle + side, middle - side)
        for ((index, at) in mouths.withIndex()) {
            val other = mouths[1 - index]
            frame.camera.pull(at, radius * 2f, 0.45f * glow, twist = if (index == 0) 0.5f else -0.5f)
            // Seen through a round lens: small at the edge and in the right size in the middle.
            val outer = corners(28, radius)
            val inner = corners(28, radius * 0.6f)
            for (step in 0 until 28) {
                val next = (step + 1) % 28
                fun point(corner: Vec3, zoom: Float, shade: Float) = MeshPoint(at.x + corner.x, at.y + corner.y, other.x + corner.x * zoom, other.y + hand.size * 0.9f + corner.y * zoom, shade)
                frame.camera.piece(listOf(point(inner[step], 1.7f, 1.05f), point(outer[step], 3.4f, 0.45f), point(outer[next], 3.4f, 0.45f), point(inner[next], 1.7f, 1.05f)))
                frame.camera.piece(listOf(point(ORIGIN, 1.7f, 1.12f), point(inner[step], 1.7f, 1.05f), point(inner[next], 1.7f, 1.05f)))
            }
            lights.rim(at, radius, hand.size * 0.9f, frame.time + index, glow, if (index == 0) AURORA else DUSK, NIGHT)
        }
        repeat(5) { strand ->
            val lift = (strand - 2) * 0.28f
            lights.curve(24) { part ->
                val across = mouths[0] + (mouths[1] - mouths[0]) * part
                val arch = sin(part * PI.toFloat())
                val high = hand.size * (0.35f * lift + 0.55f + 0.08f * sin(part * 9f - frame.time * 5f + strand)) * arch
                val run = maxOf(0f, sin(part * 7f - frame.time * 6f + strand * 1.3f))
                LinePoint(across.x, across.y + radius * (1f - arch) * 0.6f + high, hand.size * 0.022f, AURORA.mix(DUSK, part), glow * (0.35f + 1.8f * run), heat = 0.5f * run)
            }
        }
    }
}

private class Gate(random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.7f, fadeOutSeconds = 0.35f)
    private val sky = Sky(random, count = 80)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val radius = hand.size * 1.45f * glow
        frame.camera.pull(hand.center, radius * 2f, 0.4f * glow, twist = -0.6f * glow)
        // The hand stays visible as a dark shape in front of the sky.
        frame.camera.shadow(hand.center, radius * 1.03f, 0.72f * glow, soft = 0.05f, points = 48)
        lights.aurora(hand.center, radius, frame.time, 0.95f * glow)
        sky.draw(hand.center, radius, hand.size * 0.055f, frame.time, glow, lights)
        lights.rim(hand.center, radius, hand.size * 1.3f, frame.time, glow)
        repeat(12) { sign ->
            val angle = sign * TWO_PI / 12 - frame.time * 0.25f
            val at = hand.center + direction(angle, radius * 1.24f)
            val lit = 0.5f + 0.5f * sin(frame.time * 2f - sign * TWO_PI / 12 * 3f)
            lights.star(at, hand.size * (0.22f + 0.22f * lit), if (sign % 2 == 0) AURORA else DUSK, (0.5f + 0.8f * lit) * glow, turn = angle)
        }
    }
}

/** Star dust that sinks into the fist in a flat spiral. */
private val STAR_DUST = FistStyle(
    colors = STARLIGHT to AURORA,
    stream = Stream(perSecond = 54f, seconds = 1.5f, tail = 0.14f, points = 6, halfWidth = 0.026f) { progress, mote ->
        val out = 3.8f * (1f - progress) * (0.5f + 0.5f * mote.b)
        val angle = mote.a * TWO_PI + 5.5f * progress
        Vec3(cos(angle) * out, sin(angle) * out * 0.38f, 0f).turned(0.45f)
    },
    outline = Outline { angle -> 1f + 0.06f * sin(angle * 9f) }
)

/** Night falls while the fist is held. When it opens, the stars rush past, and small gates stay open for a while. */
private class FallingNight(private val random: Random) : ChargedForm(
    random, STAR_DUST, drawnFloaters(8, random, Drift(size = 0.36f, sway = 0.2f, bob = 0.2f, pace = 0.9f, circling = 0.05f, gather = Orbit.tilted(0.38f, slant = 0.45f))),
    keepsStage = true
) {
    private class Streak(val angle: Float, val start: Float, val pace: Float, val color: LightColor)

    private val night = Sky(random, count = 120)
    private val small = Sky(random, count = 12)
    private val streaks = List(150) { Streak(random.angle(), random.nextFloat(), 0.7f + 0.8f * random.nextFloat(), STARLIGHT.mix(if (it % 2 == 0) AURORA else DUSK, random.nextFloat())) }

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val far = frame.space.height
        frame.camera.pull(hand.center, hand.size * (2.5f + 2f * full), (0.4f + 1.2f * full) * glow, twist = (0.5f + 1.6f * full) * glow)
        frame.camera.shadow(hand.center, far * 1.2f, 0.65f * full * glow, soft = 0.4f)
        val radius = hand.size * (0.4f + 0.45f * full) * glow
        frame.camera.shadow(hand.center, radius * 1.04f, 0.94f * glow, soft = 0.06f, points = 40)
        night.draw(hand.center, far * 0.8f, hand.size * 0.055f, frame.time, full * glow, lights)
        // A tilted disc of light around the dark heart.
        repeat(5) { band ->
            val wide = radius * (1.5f + 0.33f * band)
            lights.curve(44, isClosed = true) { part ->
                val angle = part * TWO_PI
                val at = Vec3(cos(angle) * wide, sin(angle) * wide * 0.3f, 0f).turned(0.45f)
                val isBehind = sin(angle) > 0f && at.length < radius
                LinePoint(hand.center.x + at.x, hand.center.y + at.y, hand.size * 0.05f, AURORA.mix(DUSK, band / 4f), if (isBehind) 0f else glow * (0.7f + 0.6f * sin(angle * 3f - phase * 7f + band)), heat = 0.12f)
            }
        }
        lights.rim(hand.center, radius, hand.size, phase, glow)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val radius = it.radius * 0.9f * ease(it.glow)
        frame.hole(it.center, radius, it.glow)
        small.draw(it.center, radius, it.radius * 0.16f, frame.time + index * 7f, it.glow, lights)
        lights.rim(it.center, radius, it.radius * 1.6f, frame.time + index, it.glow, if (index % 2 == 0) AURORA else DUSK, NIGHT)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / RUSH_SECONDS
        if (part >= 1f) return false
        val shown = minOf(1f, (1f - part) * 2.5f)
        val far = frame.space.height
        frame.camera.shadow(hand.center, far * 1.3f, 0.82f * shown, soft = 0.3f)
        frame.camera.pull(hand.center, far * 0.6f, -0.5f * shown * (1f - part), twist = 0.8f * (1f - part))
        for (streak in streaks) {
            val way = (streak.start + age * streak.pace * 0.55f).mod(1f)
            val out = way * way * far
            val at = hand.center + direction(streak.angle, hand.size * 0.5f + out)
            lights.streak(at.x, at.y, hand.size * (0.06f + 0.9f * way), hand.size * (0.012f + 0.03f * way), streak.angle, streak.color, 2.2f * shown * minOf(1f, way * 5f), heat = 0.7f)
        }
        lights.aurora(Vec3(0f, far * 0.16f, 0f), far * 0.62f, frame.time, 0.55f * shown)
        lights.spot(hand.center.x, hand.center.y, hand.size * 0.8f, STARLIGHT, 0.8f * shown, heat = 0.5f)
        return true
    }

    private companion object {
        const val RUSH_SECONDS = 3.4f
    }
}
