package com.phamthang.base.engine.render.effect.cosmos

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.HeldForm
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

/**
 * Space: a rocket that circles a finger, a planet with its moon, a sun with six planets and a black
 * hole that ends in a big bang. They come from Blender; exhaust and stars are drawn here.
 *
 * @param newModel is called [SPACE_MODELS] times
 */
fun spaceForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CirclingRocket(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.36f, colors = STARLIGHT to OCEAN, lights = 1, turns = 0.35f)),
    HandGesture.TWO_FINGERS to StarryBody(random, newModel(Part.TWO_FINGERS), radius = 0.95f, speed = 1.6f, OCEAN) {
        it.overFingers(0.8f)
    }
        .withTwinSpin(newModel, Spin(radius = 0.3f, colors = STARLIGHT to NEBULA, lights = 3, turns = 0.6f)),
    HandGesture.OPEN_PALM to StarryBody(random, newModel(Part.OPEN_PALM), radius = 1.6f, speed = 1.3f, NEBULA) {
        it.center
    },
    HandGesture.FIST to BlackHole(random, newModel(HOLE_PARTS), List(THROWN_PLANETS) {
        newModel(PLANETS[it % PLANETS.size])
    })
)

private const val THROWN_PLANETS = 8
const val SPACE_MODELS = 4 + THROWN_PLANETS + SPIN_MODELS + TWIN_SPIN_MODELS
private const val HOLE_PARTS = "${Part.FIST}_hole"
private val PLANETS = listOf("sand", "sea", "rose").map { "${Part.FIST}_planet_$it" }

private val OCEAN = LightColor(0.06f, 0.3f, 1f)
private val SUNLIGHT = LightColor(1f, 0.45f, 0.1f)
private val NEBULA = LightColor(0.42f, 0.1f, 0.95f)
private val STARLIGHT = LightColor(0.6f, 0.8f, 1f)

/** Stars that stand around a shape and twinkle. */
private class Backdrop(random: Random, count: Int) {

    private class Star(val x: Float, val y: Float, val size: Float, val turn: Float)

    private val stars = List(count) {
        val way = direction(random.angle(), 0.75f + 0.75f * random.nextFloat())
        Star(way.x, way.y, 0.012f + 0.022f * random.nextFloat(), random.angle())
    }

    fun draw(center: Vec3, radius: Float, glow: Float, time: Float, lights: LightBatch) = stars.forEach { star ->
        val light = 0.5f + 0.5f * sin(time * 3f + star.turn)
        lights.spot(
            center.x + star.x * radius, center.y + star.y * radius, radius * star.size, STARLIGHT, 1.8f * light * glow, heat = 1f
        )
    }
}

/** A rocket on a round trip around the fingertip. */
private class CirclingRocket(private val random: Random, private val rocket: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val exhaust = Particles(MAX_PUFFS)
    private val emitter = Emitter(PUFFS_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        exhaust.update(frame.step, drag = 2.5f)
        exhaust.draw(lights, brightness = 1.7f, heat = 0.6f)
        val hand = presence.update(frame) ?: return rocket.hide()
        val glow = presence.glow
        val angle = frame.time * TURN_SPEED
        val center = orbit(hand, angle)
        val ahead = (orbit(hand, angle + 0.05f) - center).normalizedOrNull() ?: hand.up
        val outwards = center - hand.indexTip
        val side = (outwards - ahead * (outwards dot ahead)).normalizedOrNull() ?: hand.right
        val radius = hand.size * RADIUS * ease(glow)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.8f, NEBULA, 0.45f * glow)
        lights.ring(
            hand.indexTip, hand.size * ORBIT, hand.size * 0.012f, OCEAN, 0.7f * glow, flatness = FLATNESS, slant = SLANT
        )
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.12f, STARLIGHT, glow, heat = 0.7f)
        val nozzle = center - ahead * (radius * 0.75f)
        val flame = nozzle - ahead * (radius * 0.45f)
        val flicker = 1f + 0.25f * sin(frame.time * 43f)
        rocket.show(center, side, ahead, side cross ahead, radius, glow, frame.time)
        lights.line(
            listOf(
                LinePoint(nozzle.x, nozzle.y, radius * 0.2f, SUNLIGHT, 1.8f * glow, heat = 1.2f),
                LinePoint(flame.x, flame.y, radius * 0.16f, SUNLIGHT, 1.4f * glow, heat = 0.5f),
                LinePoint(
                    flame.x - ahead.x * radius * 0.7f * flicker, flame.y - ahead.y * radius * 0.7f * flicker,
                    radius * 0.02f, NEBULA, 0f
                )
            )
        )
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val push = ahead * (-hand.size * (0.4f + 0.6f * random.nextFloat()))
            exhaust.add(
                nozzle.x, nozzle.y,
                push.x + (random.nextFloat() - 0.5f) * hand.size * 0.35f,
                push.y + (random.nextFloat() - 0.5f) * hand.size * 0.35f,
                radius = hand.size * (0.03f + 0.04f * random.nextFloat()),
                color = SUNLIGHT, lifetime = 0.4f + 0.5f * random.nextFloat(), endColor = NEBULA
            )
        }
    }

    private fun orbit(hand: HandInSpace, angle: Float): Vec3 {
        val long = cos(angle) * ORBIT * hand.size
        val short = sin(angle) * ORBIT * hand.size
        return hand.indexTip + Vec3(
            long * cos(SLANT) - short * FLATNESS * sin(SLANT), long * sin(SLANT) + short * FLATNESS * cos(SLANT), -short * 0.5f
        )
    }

    private companion object {
        /** In palm lengths, as is [ORBIT]. */
        const val RADIUS = 0.42f
        const val ORBIT = 0.72f
        const val TURN_SPEED = 2.7f
        const val FLATNESS = 0.55f
        const val SLANT = 0.35f
        const val MAX_PUFFS = 70
        const val PUFFS_PER_SECOND = 60f
    }
}

/** Something from the sky with stars around it. */
private class StarryBody(
    random: Random,
    model: EffectModel,
    radius: Float,
    speed: Float,
    private val color: LightColor,
    private val place: (HandInSpace) -> Vec3
) : HeldForm(model, radius, speed) {

    private val backdrop = Backdrop(random, count = 22)

    override fun place(hand: HandInSpace, time: Float) = place(hand)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size * 0.8f, color, 0.25f * glow)
        lights.spot(center.x, center.y, size * 1.35f, NEBULA, 0.25f * glow)
        backdrop.draw(center, size, glow, frame.time, lights)
    }
}

/** Light on a disc that is seen from the side. It gets faster as it falls into the black hole. */
private val ACCRETION = FistStyle(
    colors = SUNLIGHT to NEBULA,
    stream = Stream(perSecond = 66f, seconds = 1.5f, tail = 0.13f, points = 8, halfWidth = 0.035f) { progress, mote ->
        val angle = mote.a * TWO_PI - 6f * progress * progress - progress
        val reach = (2.4f + 1.1f * mote.b) * (1f - progress)
        val x = cos(angle) * reach
        val y = sin(angle) * reach * 0.36f
        Vec3(x * cos(TILT) - y * sin(TILT), x * sin(TILT) + y * cos(TILT), 0f)
    }
)

private const val TILT = 0.35f

/** A black hole that pulls in light. Opening the hand throws out new planets, which circle over the screen. */
private class BlackHole(private val random: Random, private val hole: EffectModel, planets: List<EffectModel>) :
    ChargedForm(
        random, ACCRETION,
        Floaters(
            planets, random,
            Drift(
                size = 0.42f, sway = 0.04f, bob = 0.04f, rock = 0.2f, circling = 0.22f,
                gather = Orbit.tilted(height = 0.36f, slant = TILT)
            )
        )
    ) {

    private val stars = Particles(NEW_STARS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.35f - 0.15f * full) * glow
        lights.ring(
            hand.center, radius * 0.85f, radius * 0.5f, NEBULA, (0.24f + 0.2f * full) * glow, flatness = 0.75f, slant = 0.2f
        )
        lights.ring(hand.center, radius * 0.45f, radius * 0.12f, SUNLIGHT, (0.4f + 0.7f * full) * glow, heat = 0.3f)
        hole.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
    }

    override fun hideCharge() = hole.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.5f, OCEAN, 0.4f * it.glow)
        if (it.age == 0f) return@forEach
        // The part of its orbit that it has just flown.
        val distance = hypot(it.center.x, it.center.y)
        val angle = atan2(it.center.y, it.center.x)
        lights.line(List(ORBIT_POINTS) { index ->
            val behind = index / (ORBIT_POINTS - 1f)
            val at = direction(angle - behind * 0.9f, distance)
            LinePoint(at.x, at.y, it.radius * 0.045f, STARLIGHT, 1.1f * (1f - behind) * minOf(it.glow, it.age * 0.5f), heat = 0.3f)
        })
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        stars.burst(hand, NEW_STARS, speed = 8f, STARLIGHT to NEBULA, random)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        // A cloud that grows and thins out.
        val left = 1f - age / CLOUD_SECONDS
        if (left > 0f) {
            for (puff in 0 until PUFFS) {
                val way = direction(puff * TWO_PI / PUFFS + age * 0.4f, hand.size * 2.1f * (1f - left * left))
                val color = if (puff % 2 == 0) NEBULA else OCEAN
                lights.spot(
                    hand.center.x + way.x, hand.center.y + way.y, hand.size * (0.7f + 0.8f * (1f - left)), color, 0.55f * left
                )
            }
        }
        return left > 0f
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        stars.update(frame.step, drag = 1.8f)
        stars.draw(lights, brightness = 2f)
    }

    private companion object {
        const val NEW_STARS = 150
        const val CLOUD_SECONDS = 1.5f
        const val PUFFS = 7
        const val ORBIT_POINTS = 14
    }
}
