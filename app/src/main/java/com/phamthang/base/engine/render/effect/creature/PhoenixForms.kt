package com.phamthang.base.engine.render.effect.creature

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Dust
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.HeldForm
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * A phoenix: a tail feather, a pair of burning wings, the whole bird and a bud of feathers that it
 * flies out of. They come from Blender; the embers and the fire behind the bird are drawn here.
 *
 * @param newModel is called [PHOENIX_MODELS] times
 */
fun phoenixForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to BurningPlumage(random, newModel(Part.ONE_FINGER), radius = 0.62f, embers = 26f) {
        it.overIndex(0.68f)
    }
        .withSpin(newModel, Spin(radius = 0.34f, colors = GOLD to CRIMSON, lights = 3, turns = 0.8f)),
    HandGesture.TWO_FINGERS to BurningPlumage(random, newModel(Part.TWO_FINGERS), radius = 1.15f, embers = 45f) {
        it.overFingers(0.45f)
    }
        .withTwinSpin(newModel, Spin(radius = 0.3f, colors = GOLD to CRIMSON, lights = 2, climb = 0.8f)),
    HandGesture.OPEN_PALM to BurningPlumage(random, newModel(Part.OPEN_PALM), radius = 1.6f, embers = 60f) {
        it.onPalm(0f, 0.15f)
    },
    HandGesture.FIST to FeatherBud(random, newModel(Part.FIST), newModel(Part.OPEN_PALM), List(FEATHERS) { newModel(Part.ONE_FINGER) })
)

private const val FEATHERS = 8
const val PHOENIX_MODELS = 5 + FEATHERS + SPIN_MODELS + TWIN_SPIN_MODELS

private val FLAME = LightColor(1f, 0.32f, 0.05f)
private val CRIMSON = LightColor(0.85f, 0.03f, 0.08f)
private val GOLD = LightColor(1f, 0.65f, 0.2f)

/** Embers that rise and turn red. */
private fun embers(random: Random, perSecond: Float) =
    Dust(random, perSecond, GOLD to FLAME, fall = -0.9f, endColor = CRIMSON)

/** Feathers or the bird itself in a cloud of embers. */
private class BurningPlumage(
    random: Random,
    model: EffectModel,
    radius: Float,
    embers: Float,
    private val place: (HandInSpace) -> Vec3
) : HeldForm(model, radius, speed = 2.2f) {

    private val embers = embers(random, embers)

    override fun place(hand: HandInSpace, time: Float) = place(hand)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        val flicker = 0.9f + 0.1f * sin(frame.time * 17f) * sin(frame.time * 7f)
        lights.spot(center.x, center.y, size * 1.25f, CRIMSON, 0.5f * glow * flicker)
        lights.spot(center.x, center.y, size * 0.55f, FLAME, 0.3f * glow * flicker)
        if (frame.hand != null) embers.feed(center, size * 0.75f, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = embers.update(frame.step, lights)
}

/** Two flames that climb around the fist from below, like a twisted torch. */
private val TWISTED_TORCH = FistStyle(
    colors = FLAME to CRIMSON,
    stream = Stream(perSecond = 26f, seconds = 1.3f, tail = 0.28f, points = 12, halfWidth = 0.08f) { progress, mote ->
        val left = 1f - progress
        val angle = mote.number % 2 * PI.toFloat() + progress * 9f + (mote.a - 0.5f) * 0.5f
        Vec3(cos(angle) * (0.5f + 1.1f * left), 0.6f - 3.6f * left + 0.2f * mote.b, sin(angle) * 0.5f)
    },
    // Two spread wings with the tips of their feathers.
    outline = Outline { angle ->
        (0.45f + 0.65f * abs(cos(angle))) * (1f - 0.3f * abs(2f * (angle * 14f / TWO_PI).mod(1f) - 1f))
    }
)

/**
 * A bud of feathers around the fist. Opening the hand lets the phoenix rise from it. It circles over the
 * hand before it leaves, and its feathers come down slowly.
 */
private class FeatherBud(
    private val random: Random,
    private val bud: EffectModel,
    private val bird: EffectModel,
    feathers: List<EffectModel>
) : ChargedForm(
    random, TWISTED_TORCH,
    Floaters(
        feathers, random,
        Drift(size = 0.5f, climb = -0.22f, sway = 0.5f, bob = 0.14f, pace = 1.2f, rock = 0.95f, exit = -0.8f, gather = Orbit.COLUMN)
    ),
    keepsStage = true
) {

    private val embers = embers(random, perSecond = 110f)
    private val glimmer = embers(random, perSecond = 45f)
    private val blast = Particles(BLAST_PARTICLES)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.15f + 0.2f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.4f, CRIMSON, (0.4f + 0.3f * full) * glow)
        bud.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
        lights.spot(hand.center.x, hand.center.y, radius * 0.6f, FLAME, 0.9f * full * glow, heat = 0.5f)
        if (frame.hand != null) embers.feed(hand.center, radius * 0.7f, hand.size, frame.step * 0.4f)
    }

    override fun hideCharge() = bud.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.4f, CRIMSON, 0.6f * it.glow)
        glimmer.feed(it.center, it.radius * 0.6f, it.radius * 1.8f, frame.step / floaters.size)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        blast.burst(hand, BLAST_PARTICLES, speed = 7f, GOLD to CRIMSON, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val center = flightAt(hand, age)
        val radius = hand.size * (0.7f + 1.5f * minOf(1f, age * 1.6f))
        if (center.y - radius > frame.space.height / 2) {
            bird.hide()
            return false
        }
        // The fire that the bird leaves behind on its way up.
        lights.line(List(FIRE_POINTS) { index ->
            val behind = index / (FIRE_POINTS - 1f)
            val at = flightAt(hand, (age - behind * 0.55f).coerceAtLeast(0f))
            val waver = sin(age * 19f + index * 1.3f) * hand.size * 0.12f * behind
            LinePoint(
                at.x + waver, at.y - radius * 0.3f, hand.size * (0.75f - 0.5f * behind),
                FLAME.mix(CRIMSON, behind), 0.75f * (1f - behind) * minOf(1f, behind * 5f), heat = 0.5f * exp(-behind * 4f)
            )
        })
        lights.spot(center.x, center.y, radius * 1.3f, CRIMSON, 0.55f)
        embers.feed(center, radius * 0.6f, hand.size, frame.step)
        // Leans into the curve and beats its wings fast.
        val lean = -0.35f * cos(age * 2.1f)
        val up = Vec3(sin(-lean), cos(lean), 0f)
        bird.show(
            center, Vec3(up.y, -up.x, 0f), up, Vec3(0f, 0f, 1f), radius, brightness = minOf(1f, age * 6f), age * 6f
        )
        return true
    }

    /** Rises, swings over the hand in a figure of eight, and then picks up speed on the way up. */
    private fun flightAt(hand: HandInSpace, age: Float): Vec3 {
        val rise = 1.5f * ease(minOf(1f, age / 1.1f))
        val climb = (age - HOVER_SECONDS).coerceAtLeast(0f)
        return hand.center + Vec3(
            0.85f * sin(age * 2.1f) * minOf(1f, age), rise + 0.22f * sin(age * 4.2f) + 2.7f * climb * climb, 0f
        ) * hand.size
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        embers.update(frame.step, lights)
        glimmer.update(frame.step, lights)
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
    }

    private companion object {
        const val BLAST_PARTICLES = 110
        const val FIRE_POINTS = 16

        /** How long the bird stays over the hand. */
        const val HOVER_SECONDS = 3f
    }
}
