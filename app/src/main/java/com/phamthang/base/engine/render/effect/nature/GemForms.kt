package com.phamthang.base.engine.render.effect.nature

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.direction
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
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.star
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Gems: a diamond, two crystals that circle each other, a jewel of nine stones and a rock full of
 * crystals that bursts into gems. They come from Blender; what they sparkle with is drawn here.
 *
 * @param newModel is called [GEM_MODELS] times
 */
fun gemForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to Diamond(random, newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.34f, colors = ICE to NIGHT, turns = 0.45f)),
    HandGesture.TWO_FINGERS to TwinCrystals(random, newModel(Part.TWO_FINGERS))
        .withTwinSpin(
            newModel,
            index = Spin(radius = 0.3f, colors = RUBY to AMETHYST, lights = 1),
            middle = Spin(radius = 0.3f, colors = ICE to NIGHT, lights = 1)
        ),
    HandGesture.OPEN_PALM to Jewel(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Geode(random, listOf(ROCK_TOP, ROCK_BOTTOM, CORE).map(newModel), List(LOOSE_GEMS) {
        newModel(GEMS[it % GEMS.size])
    })
)

private const val LOOSE_GEMS = 9
const val GEM_MODELS = 6 + LOOSE_GEMS + SPIN_MODELS + TWIN_SPIN_MODELS
private const val ROCK_TOP = "${Part.FIST}_top"
private const val ROCK_BOTTOM = "${Part.FIST}_bottom"
private const val CORE = "${Part.FIST}_core"
private val GEMS = listOf("ruby", "emerald", "sapphire", "topaz").map { "${Part.FIST}_gem_$it" }

private val ICE = LightColor(0.35f, 0.7f, 1f)
private val NIGHT = LightColor(0.06f, 0.16f, 0.9f)
private val RUBY = LightColor(1f, 0.1f, 0.2f)
private val AMETHYST = LightColor(0.5f, 0.12f, 1f)
private val HONEY = LightColor(1f, 0.55f, 0.15f)

/** Stars that light up on the stones for a moment. */
private class Sparkle(private val random: Random, count: Int) {

    private class Glint(var x: Float, var y: Float, var size: Float, var age: Float, var pace: Float)

    private val glints = List(count) { Glint(0f, 0f, 0f, 1f + it / count.toFloat(), 1f) }

    fun draw(center: Vec3, radius: Float, glow: Float, step: Float, lights: LightBatch) {
        for (glint in glints) {
            glint.age += step * glint.pace
            if (glint.age >= 1f) {
                val way = direction(random.angle(), 0.95f * random.nextFloat())
                glint.x = way.x
                glint.y = way.y
                glint.size = 0.2f + 0.25f * random.nextFloat()
                glint.pace = 0.9f + 1.2f * random.nextFloat()
                glint.age = 0f
            }
            val light = sin(glint.age * PI.toFloat())
            val at = Vec3(center.x + glint.x * radius, center.y + glint.y * radius, 0f)
            lights.star(at, radius * glint.size * (0.5f + 0.5f * light), ICE, light * glow, turn = 0.3f)
        }
    }
}

private class Diamond(random: Random, model: EffectModel) : HeldForm(model, radius = 0.45f, speed = 1.5f) {

    private val sparkle = Sparkle(random, count = 3)

    override fun place(hand: HandInSpace, time: Float) = hand.overIndex(0.58f + 0.04f * sin(time * 2f))

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.9f, NIGHT, 0.5f * glow)
        // Rays that turn behind the stone.
        for (ray in 0 until RAYS) {
            val angle = frame.time * 0.5f + ray * PI.toFloat() / RAYS
            val length = size * (1.6f + 0.35f * sin(frame.time * 3f + ray * 2f))
            lights.streak(center.x, center.y, length, size * 0.05f, angle, ICE, 0.45f * glow)
        }
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.13f, ICE, 0.8f * glow, heat = 0.6f)
        sparkle.draw(center, size, glow, frame.step, lights)
    }

    private companion object {
        const val RAYS = 6
    }
}

private class TwinCrystals(random: Random, model: EffectModel) : HeldForm(model, radius = 0.95f, speed = 2f) {

    private val sparkle = Sparkle(random, count = 4)

    override fun place(hand: HandInSpace, time: Float) = hand.overFingers(0.98f)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.25f, AMETHYST, 0.3f * glow)
        // Light rises from both fingers and winds around the crystals.
        for ((tip, color, start) in listOf(Triple(hand.indexTip, NIGHT, 0f), Triple(hand.middleTip, RUBY, PI.toFloat()))) {
            lights.line(List(STREAM_POINTS) { index ->
                val along = index / (STREAM_POINTS - 1f)
                val angle = along * 7f - frame.time * 3f + start
                val around = center + hand.right * (cos(angle) * size * 0.62f) +
                    hand.up * (size * (along * 1.7f - 0.85f) + sin(angle) * size * 0.12f)
                val at = tip + (around - tip) * minOf(1f, along * 5f)
                LinePoint(
                    at.x, at.y, size * 0.022f, color, 1.5f * glow * sin(along * PI.toFloat()), heat = 0.4f
                )
            })
        }
        sparkle.draw(center, size * 0.8f, glow, frame.step, lights)
    }

    private companion object {
        const val STREAM_POINTS = 40
    }
}

private class Jewel(random: Random, model: EffectModel) : HeldForm(model, radius = 1.35f) {

    private val sparkle = Sparkle(random, count = 7)

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.25f, HONEY, 0.14f * glow)
        lights.spot(center.x, center.y, size * 0.8f, AMETHYST, 0.15f * glow)
        sparkle.draw(center, size * 0.9f, glow, frame.step, lights)
    }
}

/** Splinters that shoot into the rock on eight straight lines, and glint as they set out. */
private val SPLINTERS_OF_LIGHT = FistStyle(
    colors = AMETHYST to HONEY,
    stream = Stream(perSecond = 19f, seconds = 1f, tail = 0.16f, points = 3, halfWidth = 0.05f, head = 0.34f) { progress, mote ->
        direction((mote.number * 3 % 8 + 0.5f) * TWO_PI / 8 + (mote.a - 0.5f) * 0.16f, 3.3f * (1f - progress * progress * progress))
    },
    outline = Outline.polygon(8),
    spin = 0.7f
)

/**
 * A rock that opens a crack to show the crystals inside. Opening the hand blows it apart, and its gems
 * float about as if they weighed nothing.
 */
private class Geode(private val random: Random, private val rock: List<EffectModel>, gems: List<EffectModel>) :
    ChargedForm(
        random, SPLINTERS_OF_LIGHT,
        Floaters(
            gems, random,
            Drift(
                size = 0.36f, sway = 0.1f, bob = 0.08f, pace = 0.7f, rock = 0.9f, tumble = 1.7f,
                gather = Orbit.tilted(height = 0.36f, slant = -0.4f)
            )
        )
    ) {

    private val sparkle = Sparkle(random, count = 3)
    private val splinters = Particles(SPLINTERS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.15f * full) * glow
        lights.halo(hand.center, radius, AMETHYST, (0.26f + 0.24f * full) * glow)
        // The two halves drift apart as the light inside grows.
        val gap = hand.up * (radius * 0.2f * full)
        val (top, bottom, core) = rock
        top.showOn(hand, hand.center + gap, radius, brightness = 0.7f + 0.5f * full, phase)
        bottom.showOn(hand, hand.center - gap, radius, brightness = 0.7f + 0.5f * full, phase)
        core.showOn(hand, hand.center, radius, brightness = 0.5f + 0.7f * full, phase)
        lights.streak(
            hand.center.x, hand.center.y, radius * 1.5f, radius * 0.16f, 0f, HONEY, 0.8f * full * glow, heat = 0.6f
        )
        sparkle.draw(hand.center, radius, full * glow, frame.step, lights)
        // Facets that close around the rock like a cut stone.
        for (frame in 0 until FACETS) {
            val progress = (phase * 0.3f + frame / FACETS.toFloat()).mod(1f)
            val light = (0.3f + 0.7f * full) * glow * sin(progress * TWO_PI / 2)
            val turn = phase * 0.3f + frame * TWO_PI / 32
            fun corner(index: Int, scale: Float) =
                hand.center + direction(index * TWO_PI / CORNERS + turn, hand.size * (3.2f - 2f * progress) * scale)
            for (index in 0 until CORNERS) {
                lights.link(corner(index, 1f), corner(index + 1, 1f), hand.size * 0.026f, AMETHYST, 1.5f * light)
                lights.link(corner(index, 1f), corner(index, 0.8f), hand.size * 0.018f, HONEY, 1.2f * light)
            }
        }
    }

    override fun hideCharge() = rock.forEach(EffectModel::hide)

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        splinters.burst(hand, SPLINTERS, speed = 7f, HONEY to AMETHYST, random)
    }

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val glint = 0.4f + 0.6f * sin(frame.time * 2.7f + it.share * 45f).coerceAtLeast(0f)
        lights.spot(it.center.x, it.center.y, it.radius * 1.7f, NIGHT, 0.5f * it.glow)
        lights.star(it.center, it.radius * 1.9f, ICE, 0.8f * glint * it.glow, turn = frame.time * 0.5f + it.share * 8f)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        splinters.update(frame.step, drag = 1.8f, fall = 1.4f)
        splinters.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SPLINTERS = 110
        const val FACETS = 2
        const val CORNERS = 8
    }
}
