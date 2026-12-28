package com.phamthang.base.engine.render.effect.creature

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
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.onScreen
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Dust
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.Gathering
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
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random

/**
 * Butterflies: one that sits on a finger, two that dance, a great one with wings of lace and a cocoon
 * that sets a swarm free. They come from Blender; their glitter and trails are drawn here.
 *
 * @param newModel is called [BUTTERFLY_MODELS] times
 */
fun butterflyForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to PerchedButterfly(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.36f, colors = SKY to PINK, lights = 3, turns = 0.4f)),
    HandGesture.TWO_FINGERS to DancingButterflies(random, newModel(SKY_BUTTERFLY), newModel(ROSE_BUTTERFLY))
        .withTwinSpin(newModel, Spin(radius = 0.3f, colors = PINK to SKY, lights = 2, climb = 0.8f)),
    HandGesture.OPEN_PALM to LaceButterfly(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Cocoon(random, newModel(Part.FIST), List(SWARM) { newModel(Part.ONE_FINGER) })
)

private const val SWARM = 10
const val BUTTERFLY_MODELS = 5 + SWARM + SPIN_MODELS + TWIN_SPIN_MODELS
private const val SKY_BUTTERFLY = "${Part.TWO_FINGERS}_sky"
private const val ROSE_BUTTERFLY = "${Part.TWO_FINGERS}_rose"

private val SKY = LightColor(0.12f, 0.45f, 1f)
private val DUSK = LightColor(0.12f, 0.1f, 0.85f)
private val PINK = LightColor(1f, 0.25f, 0.75f)

/** Glitter that drifts down from the wings. */
private fun wingDust(random: Random, perSecond: Float) = Dust(random, perSecond, SKY to PINK, fall = 0.3f)

private class PerchedButterfly(random: Random, model: EffectModel) : HeldForm(model, radius = 0.55f, speed = 1.6f) {

    private val dust = wingDust(random, perSecond = 22f)

    override fun place(hand: HandInSpace, time: Float) = hand.overIndex(0.3f + 0.03f * sin(time * 2f))

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.5f, DUSK, 0.5f * glow)
        if (frame.hand != null) dust.feed(center, size * 0.7f, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = dust.update(frame.step, lights)
}

/** Two butterflies that circle each other above two fingers. Each draws a ribbon behind it. */
private class DancingButterflies(random: Random, sky: EffectModel, rose: EffectModel) : EffectForm {

    private class Dancer(val model: EffectModel, val color: LightColor, val start: Float) {
        val trail = ArrayDeque<Vec3>()
    }

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val dancers = listOf(Dancer(sky, SKY, start = 0f), Dancer(rose, PINK, start = PI.toFloat()))
    private val dust = wingDust(random, perSecond = 26f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        dust.update(frame.step, lights)
        val hand = presence.update(frame)
        if (hand == null) {
            dancers.forEach {
                it.trail.clear()
                it.model.hide()
            }
            return
        }
        val middle = hand.overFingers(0.75f)
        lights.spot(middle.x, middle.y, hand.size * 1.1f, DUSK, 0.4f * presence.glow)
        dancers.forEach { dance(it, hand, middle, frame, lights) }
        if (frame.hand != null) dust.feed(middle, hand.size * 0.6f, hand.size, frame.step)
    }

    private fun dance(dancer: Dancer, hand: HandInSpace, middle: Vec3, frame: EffectFrame, lights: LightBatch) {
        val angle = frame.time * TURN_SPEED + dancer.start
        val center = middle +
            hand.right * (hand.size * 0.58f * cos(angle)) +
            hand.up * (hand.size * (0.2f * sin(angle) + 0.16f * sin(frame.time * 1.3f + dancer.start))) +
            Vec3(0f, 0f, hand.size * 0.4f * sin(angle))
        dancer.trail.addFirst(center.onScreen())
        while (dancer.trail.size > TRAIL_POINTS) dancer.trail.removeLast()
        lights.line(dancer.trail.mapIndexed { index, point ->
            val left = 1f - index / TRAIL_POINTS.toFloat()
            LinePoint(
                point.x, point.y, hand.size * 0.075f * left, dancer.color, 1.5f * left * left * presence.glow, heat = 0.4f * left
            )
        })
        lights.spot(center.x, center.y, hand.size * 0.5f, dancer.color, 0.35f * presence.glow)
        // Banks into the turn.
        val lean = 0.45f * sin(angle)
        val up = (hand.up * cos(lean) + hand.right * sin(lean)).normalizedOrNull() ?: hand.up
        dancer.model.show(
            center, up cross hand.normal, up, hand.normal,
            hand.size * 0.46f * ease(presence.glow), presence.glow, frame.time * 2.6f
        )
    }

    private companion object {
        const val TURN_SPEED = 2.4f
        const val TRAIL_POINTS = 34
    }
}

private class LaceButterfly(random: Random, model: EffectModel) : HeldForm(model, radius = 1.45f) {

    private val dust = wingDust(random, perSecond = 40f)

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.2f, DUSK, 0.5f * glow)
        lights.spot(center.x, center.y, size * 0.5f, PINK, 0.2f * glow)
        if (frame.hand != null) dust.feed(center, size * 0.85f, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = dust.update(frame.step, lights)
}

/** Long threads of silk that are spun into the cocoon. */
private val SILK = FistStyle(
    colors = SKY to PINK,
    stream = Stream(perSecond = 15f, seconds = 1.7f, tail = 0.55f, points = 16, halfWidth = 0.02f) { progress, mote ->
        val left = 1f - progress
        val way = direction(mote.a * TWO_PI + 1.1f * progress, 1f)
        val wave = 0.42f * sin(progress * 11f + mote.b * TWO_PI) * left
        way * (3.3f * left) + Vec3(-way.y, way.x, 0f) * wave
    },
    // The butterfly curve of T. Fay, without its fine lines.
    outline = Outline { angle -> (exp(sin(angle)) - 2f * cos(4f * angle)) * 0.26f }
)

/** The butterflies flutter up and down on their way around the cocoon. */
private val FLUTTERING: Gathering = { seat, full, phase ->
    Orbit.TILTED(seat, full, phase) + Vec3(0f, 0.3f * sin(phase * 3.1f + seat.number * 1.7f), 0f)
}

/**
 * A cocoon that glows from within. Opening the hand sends out the butterflies inside it, which flutter
 * over the whole screen.
 */
private class Cocoon(private val random: Random, private val cocoon: EffectModel, swarm: List<EffectModel>) :
    ChargedForm(
        random, SILK,
        Floaters(
            swarm, random,
            Drift(
                size = 0.5f, climb = 0.05f, sway = 0.5f, bob = 0.34f, pace = 1.5f, rock = 0.5f, tumble = 0.7f, exit = 1f,
                speed = 3.5f, gather = FLUTTERING
            )
        )
    ) {

    private val glitter = Particles(GLITTER)
    private val dust = wingDust(random, perSecond = 70f)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.05f + 0.15f * full) * glow
        val throb = 0.8f + 0.2f * sin(phase * 5f)
        lights.spot(hand.center.x, hand.center.y, radius * 1.3f, DUSK, (0.4f + 0.3f * full) * glow)
        cocoon.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
        lights.streak(
            hand.center.x, hand.center.y, radius * 0.75f, radius * 0.4f, PI.toFloat() / 2,
            PINK, 0.9f * full * throb * glow, heat = 0.3f
        )
    }

    override fun hideCharge() = cocoon.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        glitter.burst(hand, GLITTER, speed = 6f, SKY to PINK, random)
    }

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.4f, DUSK, 0.55f * it.glow)
        dust.feed(it.center, it.radius * 0.8f, it.radius * 1.8f, frame.step / floaters.size)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        dust.update(frame.step, lights)
        glitter.update(frame.step, drag = 2f, fall = 0.5f)
        glitter.draw(lights, brightness = 2f)
    }

    private companion object {
        const val GLITTER = 90
    }
}
