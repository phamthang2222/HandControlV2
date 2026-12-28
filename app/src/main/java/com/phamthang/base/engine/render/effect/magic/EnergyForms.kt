package com.phamthang.base.engine.render.effect.magic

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
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.neighbours
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Energy: a crystal, a double helix, an atom and a shield, all from Blender. Their glow and the light
 * that flows around them are drawn here.
 *
 * @param newModel is called [ENERGY_MODELS] times
 */
fun energyForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FloatingShape(newModel(Part.ONE_FINGER), radius = 0.42f) {
        it.indexTip + it.up * (it.size * 0.5f)
    },
    HandGesture.TWO_FINGERS to EnergyHelix(newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to FloatingShape(newModel(Part.OPEN_PALM), radius = 1f) { it.center },
    HandGesture.FIST to EnergyShield(random, newModel(Part.FIST), List(CRYSTALS) { newModel(CRYSTAL) })
)

private const val CRYSTALS = 8
const val ENERGY_MODELS = 4 + CRYSTALS
private const val CRYSTAL = "loose_crystal"

private val CYAN = LightColor(0.1f, 0.75f, 1f)
private val PURPLE = LightColor(0.55f, 0.15f, 1f)

private fun LightBatch.orbGlow(center: Vec3, radius: Float, brightness: Float) {
    spot(center.x, center.y, radius * 1.5f, PURPLE, 0.35f * brightness)
    spot(center.x, center.y, radius * 0.85f, CYAN, 0.55f * brightness)
    spot(center.x, center.y, radius * 0.3f, CYAN, 1.1f * brightness, heat = 0.9f)
}

/** A glowing shape that hovers over a part of the hand. [radius] is in palm lengths. */
private class FloatingShape(
    private val model: EffectModel,
    private val radius: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return model.hide()
        val pulse = 1f + 0.05f * sin(frame.time * 5f)
        val size = hand.size * radius * ease(presence.glow) * pulse
        lights.orbGlow(place(hand), size, presence.glow)
        model.showOn(hand, place(hand), size, presence.glow, frame.time * 2.5f)
    }
}

/** A double helix that rises from two fingertips, which feed it with strands of energy. */
private class EnergyHelix(private val helix: EffectModel) : EffectForm {

    private val presence = Presence()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return helix.hide()
        val from = hand.indexTip
        val path = hand.middleTip - from
        val upwards = Vec3(hand.up.x, hand.up.y, 0f)
        for (strand in 0 until STRANDS) {
            val phase = strand * TWO_PI / STRANDS
            val color = CYAN.mix(PURPLE, strand / (STRANDS - 1f))
            fun points(width: Float, brightness: Float, heat: Float) = List(POINTS) { index ->
                val along = index / (POINTS - 1f)
                val arch = sin(along * PI.toFloat())
                val wave = sin(along * 8f - frame.time * 7f + phase)
                // Knots of light travel along the strand.
                val flow = 0.45f + 0.55f * sin(along * 12f - frame.time * 11f + phase * 2)
                val point = from + path * along + upwards * (hand.size * arch * (0.32f + 0.2f * wave))
                LinePoint(
                    point.x, point.y, hand.size * width, color, brightness * presence.glow * (0.4f + 0.6f * flow.coerceAtLeast(0f)), heat
                )
            }
            lights.line(points(width = 0.1f, brightness = 0.3f, heat = 0f))
            lights.line(points(width = 0.022f, brightness = 1.6f, heat = 0.5f))
        }
        lights.orbGlow(from, hand.size * 0.2f, presence.glow)
        lights.orbGlow(hand.middleTip, hand.size * 0.2f, presence.glow)
        val radius = hand.size * HELIX_RADIUS * ease(presence.glow)
        val center = from + path * 0.5f + hand.up * (radius + hand.size * 0.1f)
        lights.spot(center.x, center.y, radius, PURPLE, 0.35f * presence.glow)
        helix.showOn(hand, center, radius, presence.glow, frame.time * 1.5f)
    }

    private companion object {
        const val HELIX_RADIUS = 0.8f
        const val STRANDS = 3
        const val POINTS = 28
    }
}

/** Lights that run on three crossed orbits, like electrons that fall into an atom. */
private val ELECTRONS = FistStyle(
    colors = CYAN to PURPLE,
    stream = Stream(perSecond = 42f, seconds = 1.1f, tail = 0.2f, points = 9, halfWidth = 0.032f) { progress, mote ->
        val slant = mote.number % 3 * TWO_PI / 6 + 0.3f
        val angle = mote.a * TWO_PI + progress * 8f
        val reach = 2.9f * (1f - progress * progress)
        val x = cos(angle) * reach
        val y = sin(angle) * reach * 0.28f
        Vec3(x * cos(slant) - y * sin(slant), x * sin(slant) + y * cos(slant), 0f)
    },
    outline = Outline.polygon(3),
    spin = 1f
)

/**
 * A shield closes around a fist that draws in light. Opening the hand sets it off and leaves a net of
 * crystals in the air.
 */
private class EnergyShield(private val random: Random, private val shield: EffectModel, crystals: List<EffectModel>) :
    ChargedForm(
        random, ELECTRONS, Floaters(crystals, random, Drift(size = 0.36f, tumble = 1.1f, circling = 0.05f, gather = Orbit.ATOM))
    ) {

    private val blast = Particles(BLAST_PARTICLES)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val tremble = 1f + 0.06f * full * sin(frame.time * 31f)
        val radius = hand.size * (1.15f - 0.25f * full) * tremble * glow
        lights.orbGlow(hand.center, hand.size * (0.5f + 0.6f * full), glow * (0.4f + 0.7f * full))
        shield.showOn(hand, hand.center, radius, brightness = 0.5f + 0.7f * full, phase * 1.3f)
    }

    override fun hideCharge() = shield.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) {
        for (floater in floaters) lights.orbGlow(floater.center, floater.radius * 0.9f, 0.7f * floater.glow)
        // A net between those that float close to each other, with a light on every thread.
        val within = (floaters.maxOfOrNull { it.radius } ?: return) * 8f
        for ((one, other) in floaters.neighbours(within).filter { (one, _) -> one.age > 0f }) {
            val way = other.center - one.center
            val light = (1f - way.length / within) * minOf(one.glow, other.glow, one.age)
            lights.link(one.center, other.center, one.radius * 0.05f, CYAN.mix(PURPLE, way.length / within), 1.5f * light)
            val spark = one.center + way * (frame.time * 0.6f + one.share * 5f).mod(1f)
            lights.spot(spark.x, spark.y, one.radius * 0.16f, CYAN, 2f * light, heat = 1f)
        }
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        blast.burst(hand, BLAST_PARTICLES, speed = 7.5f, CYAN to PURPLE, random)

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
    }

    private companion object {
        const val BLAST_PARTICLES = 160
    }
}
