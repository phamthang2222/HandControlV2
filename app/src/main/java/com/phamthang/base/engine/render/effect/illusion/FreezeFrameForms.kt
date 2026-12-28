package com.phamthang.base.engine.render.effect.illusion

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.ORIGIN
import com.phamthang.base.engine.render.effect.camera.Still
import com.phamthang.base.engine.render.effect.camera.corners
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.facet
import com.phamthang.base.engine.render.effect.camera.frame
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
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** An old photo camera. It keeps a moment as a blue print, while the world around it goes on. */
fun freezeFrameForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to ViewFinder(),
    HandGesture.TWO_FINGERS to FilmStrip(),
    HandGesture.OPEN_PALM to StoppedMoment(),
    HandGesture.FIST to ClosingShutter(random)
)

private val CREAM = LightColor(1f, 0.86f, 0.6f)
private val COBALT = LightColor(0.08f, 0.32f, 1f)
private val SIGNAL = LightColor(1f, 0.16f, 0.1f)

/** Numbers for pictures. No two may be the same, not even those of both hands. */
private object Shots {
    private var last = 0
    fun next() = ++last
}

/** The blades of a camera lens around an opening. [open] is from 0 to 1. */
private fun LightBatch.aperture(center: Vec3, radius: Float, open: Float, turn: Float, size: Float, brightness: Float) {
    repeat(BLADES) { blade ->
        val angle = blade * TWO_PI / BLADES + turn
        val inner = center + direction(angle, radius * open)
        val outer = center + direction(angle + 1.15f, radius)
        curve(8) { part ->
            val at = inner + (outer - inner) * part + direction(angle + 0.55f, radius * 0.14f * sin(part * PI.toFloat()))
            LinePoint(at.x, at.y, size * 0.022f, COBALT.mix(CREAM, 1f - part), brightness * (1.5f - 0.7f * part), heat = 0.4f * (1f - part))
        }
    }
    ring(center, radius, size * 0.04f, CREAM, 1.3f * brightness, heat = 0.3f)
}

private const val BLADES = 8

/** A round lens on the fingertip. Every two seconds it takes a picture and holds it for a while. */
private class ViewFinder : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)
    private var shot = 0
    private var since = Float.MAX_VALUE

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            since = Float.MAX_VALUE
            return
        }
        since += frame.step
        if (since > SECONDS_PER_SHOT) {
            since = 0f
            shot = Shots.next()
        }
        val glow = ease(presence.glow)
        val center = hand.overIndex(0.35f)
        val radius = hand.size * 0.95f * glow
        val fade = ((SECONDS_PER_SHOT - since) / 0.3f).coerceIn(0f, 1f)
        frame.camera.still = Still(shot, center, radius, glow * fade)
        val flash = maxOf(0f, 1f - since / 0.35f)
        lights.aperture(center, radius * 1.12f, open = 0.88f - 0.8f * flash, turn = frame.time * 0.3f, hand.size, glow)
        lights.spot(center.x, center.y, radius * 1.6f, CREAM, 1.8f * flash * flash * glow, heat = 0.9f)
        for (corner in 0 until 4) {
            val x = if (corner % 2 == 0) -1f else 1f
            val y = if (corner < 2) -1f else 1f
            val at = center + Vec3(x, y, 0f) * (radius * (1.28f + 0.1f * flash))
            val arm = radius * 0.32f
            lights.line(listOf(at - Vec3(x * arm, 0f, 0f), at, at - Vec3(0f, y * arm, 0f)).map { LinePoint(it.x, it.y, hand.size * 0.028f, CREAM, 1.8f * glow, heat = 0.6f) })
        }
        val lamp = center + Vec3(1.13f, 1.13f, 0f) * radius
        if (frame.time.mod(0.8f) < 0.45f) lights.spot(lamp.x, lamp.y, hand.size * 0.07f, SIGNAL, 2f * glow, heat = 0.7f)
    }

    private companion object {
        const val SECONDS_PER_SHOT = 2f
    }
}

/** A strip of film that runs through two fingers. Every picture on it shows a different part of the scene. */
private class FilmStrip : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val middle = hand.overFingers(0.62f)
        val run = frame.time * 0.5f
        val half = hand.size * 0.46f
        // The strip hangs in a wave.
        fun place(far: Float, high: Float) = middle + Vec3(far * half, high * half + hand.size * 0.3f * sin(far * 0.55f + frame.time * 1.4f) * minOf(1f, abs(far) * 0.5f), 0f)
        val reach = (frame.space.width / half + 2f) * glow
        fun edge(from: Float, to: Float, high: Float) = lights.curve(20) { part ->
            val at = place(from + (to - from) * part, high)
            LinePoint(at.x, at.y, hand.size * 0.02f, CREAM, 1.2f * glow, heat = 0.3f)
        }
        edge(-reach, reach, 1.28f)
        edge(-reach, reach, -1.28f)
        val first = kotlin.math.floor(-reach / PITCH - run).toInt()
        val last = (reach / PITCH - run).toInt() + 1
        for (index in first..last) {
            val far = (index + run) * PITCH
            if (abs(far) > reach) continue
            val shape = listOf(place(far - 1.2f, -1.28f), place(far + 1.2f, -1.28f), place(far + 1.2f, 1.28f), place(far - 1.2f, 1.28f))
            frame.camera.piece(shape.map { MeshPoint(it.x, it.y, it.x, it.y, 1f - 0.8f * glow) })
            val picture = listOf(place(far - 0.98f, -0.88f), place(far + 0.98f, -0.88f), place(far + 0.98f, 0.88f), place(far - 0.98f, 0.88f))
            val from = Vec3(((index * 37).mod(100) / 100f - 0.5f) * frame.space.width * 0.6f, ((index * 61).mod(100) / 100f - 0.5f) * frame.space.height * 0.7f, 0f)
            val around = listOf(Vec3(-1f, -0.9f, 0f), Vec3(1f, -0.9f, 0f), Vec3(1f, 0.9f, 0f), Vec3(-1f, 0.9f, 0f))
            frame.camera.piece(picture.mapIndexed { corner, it -> MeshPoint(it.x, it.y, from.x + around[corner].x * hand.size * 0.9f, from.y + around[corner].y * hand.size * 0.9f, 1.05f) })
            lights.frame(ORIGIN, picture, hand.size * 0.012f, COBALT, 1.2f * glow)
            repeat(3) { hole ->
                for (high in listOf(-1.08f, 1.08f)) {
                    val at = place(far - 0.8f + hole * 0.8f, high)
                    lights.streak(at.x, at.y, half * 0.16f, half * 0.1f, 0f, CREAM, 1.1f * glow)
                }
            }
        }
    }

    private companion object {
        const val PITCH = 2.4f
    }
}

/** The palm makes the whole image stand still for some seconds. */
private class StoppedMoment : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.25f, fadeOutSeconds = 0.4f)
    private var shot = 0
    private var held = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            held = 0f
            return
        }
        if (held == 0f) shot = Shots.next()
        held += frame.step
        val spread = ease((held / SPREAD_SECONDS).coerceIn(0f, 1f))
        val back = ease(((held - STILL_SECONDS) / SPREAD_SECONDS).coerceIn(0f, 1f))
        val radius = frame.space.height * 1.1f * spread * (1f - back)
        frame.camera.still = if (radius > 0f) Still(shot, hand.center, radius, ease(presence.glow)) else null
        val isMoving = spread < 1f || (back > 0f && back < 1f)
        if (isMoving) {
            frame.camera.ripple(hand.center, radius, hand.size * 0.8f, hand.size * 0.16f)
            for ((scale, color, width) in listOf(Triple(1f, CREAM, 0.05f), Triple(0.965f, COBALT, 0.12f))) {
                lights.ring(hand.center, radius * scale, hand.size * width, color, 1.5f * presence.glow, heat = if (scale == 1f) 0.6f else 0f)
            }
        }
        // While the moment is kept, a dial runs down around the palm.
        val left = 1f - (held / STILL_SECONDS).coerceIn(0f, 1f)
        val size = hand.size * 1.35f * ease(presence.glow)
        lights.aperture(hand.center, size, open = 0.8f + 0.1f * sin(frame.time * 2f), turn = held * 0.4f, hand.size, presence.glow)
        repeat(DIAL_MARKS) { mark ->
            val part = mark / DIAL_MARKS.toFloat()
            val angle = TWO_PI / 4 - part * TWO_PI
            val at = hand.center + direction(angle, size * 1.16f)
            val isOn = part < left
            lights.streak(at.x, at.y, hand.size * if (isOn) 0.09f else 0.05f, hand.size * 0.024f, angle, if (isOn) CREAM else COBALT, (if (isOn) 1.7f else 0.8f) * presence.glow, heat = if (isOn) 0.5f else 0f)
        }
    }

    private companion object {
        const val SPREAD_SECONDS = 0.7f
        const val STILL_SECONDS = 5f
        const val DIAL_MARKS = 48
    }
}

/** Rays of light that fall into a lens. */
private val RAYS = FistStyle(
    colors = CREAM to COBALT,
    stream = Stream(perSecond = 24f, seconds = 0.9f, tail = 0.4f, points = 4, halfWidth = 0.045f) { progress, mote ->
        direction(mote.number % 16 * TWO_PI / 16 + progress * 0.7f, 3.8f * (1f - progress))
    },
    outline = Outline.polygon(BLADES),
    spin = 0.8f
)

/** The blades of a shutter close around the fist. When it opens there is a flash, and prints flutter about. */
private class ClosingShutter(random: Random) : ChargedForm(
    random, RAYS, drawnFloaters(9, random, Drift(size = 0.42f, rock = 0.45f, sway = 0.3f, bob = 0.14f, climb = -0.05f, pace = 1f, exit = -0.8f, gather = Orbit.WHEEL))
) {
    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val far = frame.space.height * 1.1f
        val open = maxOf(hand.size * 0.95f, (hand.size * 5f) * (1f - full * glow))
        drawBlades(hand.center, open, far, turn = full * 1.2f, darkness = 0.75f * glow, hand.size, frame, lights, glow)
        lights.aperture(hand.center, hand.size * 1.05f * glow, open = 0.85f - 0.6f * full, turn = phase * 0.5f, hand.size, 1.2f * glow)
        lights.spot(hand.center.x, hand.center.y, hand.size * 0.5f * full, CREAM, 1.3f * full * glow, heat = 0.9f)
    }

    /** Dark blades that lie over the image and leave a hole in the middle. */
    private fun drawBlades(center: Vec3, open: Float, far: Float, turn: Float, darkness: Float, size: Float, frame: EffectFrame, lights: LightBatch, glow: Float) {
        val inner = corners(BLADES, open, turn)
        repeat(BLADES) { blade ->
            val a = inner[blade]
            val b = inner[(blade + 1) % BLADES]
            val out = direction(TWO_PI / 4 + turn + blade * TWO_PI / BLADES + 0.5f, far)
            val next = direction(TWO_PI / 4 + turn + (blade + 1) * TWO_PI / BLADES + 0.5f, far)
            val shade = 1f - darkness * (0.8f + 0.2f * (blade % 2))
            frame.camera.piece(listOf(a, out, next, b).map { MeshPoint(center.x + it.x, center.y + it.y, center.x + it.x, center.y + it.y, shade) })
            lights.line(listOf(a, a + (out - a) * 0.5f).mapIndexed { end, it -> LinePoint(center.x + it.x, center.y + it.y, size * 0.022f, COBALT.mix(CREAM, 1f - end * 0.8f), 1.3f * glow * (1f - end * 0.6f), heat = 0.3f) })
        }
        lights.frame(center, inner, size * 0.025f, CREAM, 1.3f * glow)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val turn = 0.35f * sin(frame.time * 1.1f + index * 1.7f) + (it.share - 0.5f) * 0.5f
        val flat = 0.55f + 0.45f * abs(cos(frame.time * 0.8f + index * 1.3f))
        val half = it.radius * ease(it.glow)
        fun card(x: Float, low: Float, high: Float) = listOf(Vec3(-x, low, 0f), Vec3(x, low, 0f), Vec3(x, high, 0f), Vec3(-x, high, 0f)).map { corner -> Vec3(corner.x * flat, corner.y, 0f).turned(turn) * half }
        frame.camera.shadow(it.center + Vec3(half * 0.12f, -half * 0.16f, 0f), half * 1.6f, 0.45f * it.glow, soft = 0.4f)
        // The paper of a print is the image itself, far too bright.
        frame.camera.facet(it.center, card(0.85f, -1f, 1f), from = it.center, zoom = 0.02f, shade = 0.3f)
        lights.frame(it.center, card(0.85f, -1f, 1f), it.radius * 0.07f, CREAM, 1.7f * it.glow)
        val from = Vec3((it.share - 0.5f) * frame.space.width * 0.8f, ((index * 41).mod(100) / 100f - 0.5f) * frame.space.height * 0.7f, 0f)
        frame.camera.facet(it.center, card(0.7f, -0.55f, 0.85f), from = from, zoom = 2f, turn = -turn, shade = 1.15f)
        lights.frame(it.center, card(0.7f, -0.55f, 0.85f), it.radius * 0.025f, COBALT, 1.1f * it.glow)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / FLASH_SECONDS
        if (part >= 1f) return false
        val left = 1f - part
        val open = hand.size * (0.95f + 9f * ease(part))
        drawBlades(hand.center, open, frame.space.height * 1.3f, turn = 1.2f - 1.4f * part, darkness = 0.75f * left, hand.size, frame, lights, left)
        lights.spot(hand.center.x, hand.center.y, hand.size * (3f + 5f * part), CREAM, 1.5f * left * left * left, heat = 1f)
        lights.star(hand.center, hand.size * 7f * left, CREAM, 1.4f * left, turn = 0.2f)
        return true
    }

    private companion object {
        const val FLASH_SECONDS = 0.9f
    }
}
