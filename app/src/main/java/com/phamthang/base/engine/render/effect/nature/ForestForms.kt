package com.phamthang.base.engine.render.effect.nature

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
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Forest: a sprout that grows from a finger, a wreath of laurel, the tree of life and a seed in woven
 * vines that lets go of a storm of leaves. They come from Blender; the fireflies are drawn here.
 *
 * @param newModel is called [FOREST_MODELS] times
 */
fun forestForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to Sprout(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.32f, colors = FIREFLY to SPRING, turns = 0.4f)),
    HandGesture.TWO_FINGERS to Greenery(random, newModel(Part.TWO_FINGERS), radius = 0.95f, fireflies = 7) {
        it.overFingers(0.8f)
    }
        .withTwinSpin(newModel, Spin(radius = 0.28f, colors = FIREFLY to SPRING, lights = 2, climb = 0.9f)),
    HandGesture.OPEN_PALM to Greenery(random, newModel(Part.OPEN_PALM), radius = 1.45f, fireflies = 14) { it.center },
    HandGesture.FIST to SeedOfLeaves(random, listOf(SEED, VINES).map(newModel), List(LEAVES) { newModel(LEAF) })
)

private const val LEAVES = 12
const val FOREST_MODELS = 5 + LEAVES + SPIN_MODELS + TWIN_SPIN_MODELS
private const val SEED = "${Part.FIST}_seed"
private const val VINES = "${Part.FIST}_vines"
private const val LEAF = "${Part.FIST}_leaf"

private val MOSS = LightColor(0.05f, 0.5f, 0.12f)
private val SPRING = LightColor(0.35f, 1f, 0.25f)
private val FIREFLY = LightColor(0.95f, 1f, 0.35f)

/** Fireflies that wander around a shape and glow in turn. */
private class Fireflies(random: Random, count: Int) {

    private class Fly(val angle: Float, val reach: Float, val pace: Float, val turn: Float)

    private val flies = List(count) {
        Fly(random.angle(), 0.5f + 0.7f * random.nextFloat(), 0.25f + 0.4f * random.nextFloat(), random.angle())
    }

    fun draw(center: Vec3, radius: Float, glow: Float, time: Float, lights: LightBatch) = flies.forEach { fly ->
        val light = (0.55f + 0.45f * sin(time * 2.6f + fly.turn)) * glow
        lights.line(List(TAIL_POINTS) { index ->
            val then = time - index * 0.07f
            val angle = fly.angle + then * fly.pace
            val reach = radius * (fly.reach + 0.16f * sin(then * 1.7f + fly.turn))
            val fade = 1f - index / (TAIL_POINTS - 1f)
            LinePoint(
                center.x + cos(angle) * reach, center.y + sin(angle) * reach + radius * 0.09f * sin(then * 2.9f + fly.turn),
                radius * 0.022f * fade, SPRING, 1.1f * light * fade
            )
        })
        val reach = radius * (fly.reach + 0.16f * sin(time * 1.7f + fly.turn))
        val angle = fly.angle + time * fly.pace
        lights.spot(
            center.x + cos(angle) * reach, center.y + sin(angle) * reach + radius * 0.09f * sin(time * 2.9f + fly.turn),
            radius * 0.06f, FIREFLY, 1.8f * light, heat = 0.7f
        )
    }

    private companion object {
        const val TAIL_POINTS = 6
    }
}

/** A sprout that grows out of the fingertip. */
private class Sprout(random: Random, private val sprout: EffectModel) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.9f, fadeOutSeconds = 0.35f)
    private val fireflies = Fireflies(random, count = 4)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return sprout.hide()
        val growth = ease(presence.glow)
        val radius = hand.size * RADIUS * growth
        // Its foot stays on the finger while it grows.
        val center = hand.indexTip + hand.up * (radius * 0.96f)
        val glow = minOf(1f, presence.glow * 2f)
        lights.halo(center, hand.size * RADIUS * 0.8f, MOSS, 0.26f * glow)
        lights.ring(
            hand.indexTip, hand.size * (0.12f + 0.1f * growth), hand.size * 0.025f, SPRING, glow, heat = 0.3f, flatness = 0.35f
        )
        fireflies.draw(center, hand.size * RADIUS, glow, frame.time, lights)
        sprout.showOn(hand, center, radius, glow, frame.time * 2f)
    }

    private companion object {
        /** In palm lengths. */
        const val RADIUS = 0.62f
    }
}

private class Greenery(
    random: Random,
    model: EffectModel,
    radius: Float,
    fireflies: Int,
    private val place: (HandInSpace) -> Vec3
) : HeldForm(model, radius) {

    private val fireflies = Fireflies(random, fireflies)

    override fun place(hand: HandInSpace, time: Float) = place(hand)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size, MOSS, 0.2f * glow)
        lights.spot(center.x, center.y, size * 1.3f, MOSS, 0.2f * glow)
        fireflies.draw(center, size, glow, frame.time, lights)
    }
}

/** Pollen that wanders towards the seed on gentle bends. */
private val POLLEN_DRIFT = FistStyle(
    colors = SPRING to FIREFLY,
    stream = Stream(perSecond = 40f, seconds = 1.9f, tail = 0.09f, points = 5, halfWidth = 0.04f) { progress, mote ->
        val left = 1f - progress
        val way = direction(mote.a * TWO_PI + 0.7f * sin(progress * 5f + mote.b * TWO_PI), 1f)
        way * ((2.2f + 1.2f * mote.b) * left)
    },
    outline = Outline.spikes(count = 9, depth = 0.6f),
    spin = 0.8f
)

/**
 * A seed that lights up inside its vines, while more of them reach for it. Opening the hand scatters leaves
 * in a whirl. They sail through the air before they come down.
 */
private class SeedOfLeaves(private val random: Random, private val parts: List<EffectModel>, leaves: List<EffectModel>) :
    ChargedForm(
        random, POLLEN_DRIFT,
        Floaters(
            leaves, random,
            Drift(
                size = 0.36f, climb = -0.14f, sway = 0.55f, bob = 0.18f, pace = 1.4f, rock = 0.8f, tumble = 1.4f, exit = -0.9f,
                gather = Orbit.COLUMN
            )
        )
    ) {

    private val pollen = Particles(POLLEN)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.15f + 0.15f * full) * glow
        val (seed, vines) = parts
        lights.halo(hand.center, radius, MOSS, (0.25f + 0.25f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * (0.45f + 0.3f * full), SPRING, 0.7f * full * glow, heat = 0.3f)
        vines.showOn(hand, hand.center, radius, brightness = 0.8f + 0.4f * full, phase)
        seed.showOn(hand, hand.center, radius * (0.75f + 0.35f * full), brightness = 0.6f + 0.8f * full, phase)
        for (vine in 0 until REACHING_VINES) drawVine(hand, vine, full, glow, lights)
    }

    /** A vine that grows towards the fist from outside. It has a leaf on every bend. */
    private fun drawVine(hand: HandInSpace, vine: Int, full: Float, glow: Float, lights: LightBatch) {
        val points = List(VINE_POINTS) { index ->
            val along = index / (VINE_POINTS - 1f) * full
            val angle = (vine + 0.5f) * TWO_PI / REACHING_VINES + 1.6f * along + 0.16f * sin(along * 15f + vine)
            hand.center + direction(angle, hand.size * (3.6f - 2.5f * along))
        }
        lights.line(points.mapIndexed { index, at ->
            LinePoint(at.x, at.y, hand.size * 0.03f, MOSS.mix(SPRING, 0.5f), 1.7f * glow * minOf(1f, index * 0.3f), heat = 0.15f)
        })
        for (index in 3 until VINE_POINTS step 3) {
            val way = points[index] - points[index - 1]
            val side = if (index % 2 == 0) 0.9f else -0.9f
            val angle = atan2(way.y, way.x) + side
            val tip = points[index] + direction(angle, hand.size * 0.15f)
            lights.streak(tip.x, tip.y, hand.size * 0.17f * full, hand.size * 0.075f * full, angle, SPRING, 1.4f * glow, heat = 0.2f)
        }
    }

    override fun hideCharge() = parts.forEach(EffectModel::hide)

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.3f, MOSS, 0.45f * it.glow)
        // A firefly that goes along with every other leaf.
        if (it.seat.number % 2 == 1) return@forEach
        val way = direction(frame.time * 1.9f + it.share * 20f, it.radius * 1.5f)
        val light = 0.6f + 0.4f * sin(frame.time * 5f + it.share * 33f)
        lights.spot(it.center.x + way.x, it.center.y + way.y * 0.6f, it.radius * 0.2f, FIREFLY, 1.8f * light * it.glow, heat = 0.7f)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        pollen.burst(hand, POLLEN, speed = 6f, FIREFLY to SPRING, random)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        // Gusts that curl away from the hand.
        val left = 1f - age / GUST_SECONDS
        if (left > 0f) {
            for (gust in 0 until GUSTS) {
                lights.line(List(GUST_POINTS) { index ->
                    val along = index / (GUST_POINTS - 1f)
                    val reach = hand.size * (0.4f + 3f * (1f - left * left)) * (0.55f + 0.45f * along)
                    val at = direction(gust * TWO_PI / GUSTS + age * 2.4f - along * 1.5f, reach)
                    LinePoint(
                        hand.center.x + at.x, hand.center.y + at.y, hand.size * 0.07f * along,
                        SPRING, 1.1f * left * along * (1f - along) * 4f
                    )
                })
            }
        }
        return left > 0f
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        pollen.update(frame.step, drag = 2f, fall = -0.2f)
        pollen.draw(lights, brightness = 1.8f)
    }

    private companion object {
        const val POLLEN = 100
        const val GUST_SECONDS = 1.3f
        const val GUSTS = 5
        const val GUST_POINTS = 18
        const val REACHING_VINES = 6
        const val VINE_POINTS = 22
    }
}
