package com.phamthang.base.engine.render.effect.element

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
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.star
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Ice: a spike, a bow, a great snowflake and a block that shatters. The crystals come from Blender,
 * the snow and the frost around them are drawn here.
 *
 * @param newModel is called [ICE_MODELS] times
 */
fun iceForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FrozenShape(random, newModel(Part.ONE_FINGER), radius = 0.5f, speed = 1.5f) {
        it.indexTip + it.up * (it.size * 0.42f)
    },
    HandGesture.TWO_FINGERS to FrozenShape(random, newModel(Part.TWO_FINGERS), radius = 0.95f, speed = 1f) {
        (it.indexTip + it.middleTip) * 0.5f + it.up * (it.size * 0.55f)
    },
    HandGesture.OPEN_PALM to FrozenShape(random, newModel(Part.OPEN_PALM), radius = 1.3f, speed = 1f) { it.center },
    HandGesture.FIST to IceBlock(random, newModel(BLOCK), newModel(SHARDS), List(CRYSTALS) { newModel(Part.ONE_FINGER) })
)

private const val CRYSTALS = 8
const val ICE_MODELS = 5 + CRYSTALS
private const val BLOCK = "${Part.FIST}_block"
private const val SHARDS = "${Part.FIST}_shards"

private val FROST = LightColor(0.45f, 0.8f, 1f)
private val DEEP = LightColor(0.06f, 0.28f, 1f)

/** Flakes that sink slowly and sway on the way. */
private class Snow(private val random: Random) {

    private val flakes = Particles(MAX_FLAKES)
    private val emitter = Emitter(FLAKES_PER_SECOND)

    fun update(step: Float, lights: LightBatch) {
        flakes.update(step, drag = 0.8f, fall = 0.35f)
        flakes.draw(lights, brightness = 1.4f, heat = 0.7f)
    }

    fun feed(center: Vec3, radius: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        val angle = random.nextFloat() * TWO_PI
        val distance = radius * (0.4f + 0.8f * random.nextFloat())
        flakes.add(
            center.x + cos(angle) * distance, center.y + sin(angle) * distance,
            (random.nextFloat() - 0.5f) * size * 0.8f, (random.nextFloat() - 0.6f) * size * 0.6f,
            radius = size * (0.018f + 0.035f * random.nextFloat()),
            color = FROST, lifetime = 0.7f + 1.1f * random.nextFloat()
        )
    }

    private companion object {
        const val MAX_FLAKES = 80
        const val FLAKES_PER_SECOND = 50f
    }
}

/** A shape of ice in a flurry of snow. [radius] is in palm lengths. */
private class FrozenShape(
    random: Random,
    private val model: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val snow = Snow(random)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        snow.update(frame.step, lights)
        val hand = presence.update(frame) ?: return model.hide()
        val center = place(hand)
        val size = hand.size * radius * ease(presence.glow)
        lights.spot(center.x, center.y, size * 1.4f, DEEP, 0.4f * presence.glow)
        lights.spot(center.x, center.y, size * 0.5f, FROST, 0.35f * presence.glow)
        model.showOn(hand, center, size, presence.glow, frame.time * speed)
        if (frame.hand != null) snow.feed(center, size, hand.size, frame.step)
    }
}

/** Snowflakes that drift down to the fist. */
private val SNOWFALL = FistStyle(
    colors = FROST to DEEP,
    stream = Stream(perSecond = 26f, seconds = 1.5f, tail = 0.07f, points = 3, halfWidth = 0.02f, head = 0.24f) { progress, mote ->
        val left = 1f - progress
        val drift = 0.3f * sin(progress * 10f + mote.b * TWO_PI) * left
        Vec3((mote.a - 0.5f) * 4.8f * left + drift, (1.6f + 1.8f * mote.b) * left, 0f)
    },
    outline = Outline.star(points = 6, depth = 0.6f)
)

/**
 * Ice that freezes around the fist while frost grows out of it. Opening the hand shatters it, and crystals
 * sink slowly through the air.
 */
private class IceBlock(
    private val random: Random,
    private val block: EffectModel,
    private val shards: EffectModel,
    crystals: List<EffectModel>
) : ChargedForm(
    random, SNOWFALL,
    Floaters(
        crystals, random,
        Drift(
            size = 0.42f, climb = -0.1f, sway = 0.3f, pace = 0.9f, rock = 0.5f, tumble = 0.8f, exit = -0.5f,
            gather = Orbit.tilted(height = 0.3f, slant = 0.5f)
        )
    )
) {

    private val snow = Snow(random)
    private val splinters = Particles(SPLINTERS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.75f + 0.4f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.5f, DEEP, (0.3f + 0.3f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.7f, FROST, 0.5f * full * glow)
        block.showOn(hand, hand.center, radius, brightness = 0.6f + 0.6f * full, phase * 0.7f)
        drawFrost(hand, full, glow, lights)
        if (frame.hand != null) snow.feed(hand.center, radius, hand.size, frame.step)
    }

    /** Six feathers of frost, which grow as the charge fills. */
    private fun drawFrost(hand: HandInSpace, full: Float, glow: Float, lights: LightBatch) {
        val length = hand.size * (0.9f + 1.5f * full)
        for (arm in 0 until ARMS) {
            val angle = arm * TWO_PI / ARMS + TWO_PI / 4
            val end = hand.center + direction(angle, length)
            lights.link(hand.center + direction(angle, hand.size * 0.7f), end, hand.size * 0.028f, FROST, 1.5f * full * glow)
            for (twig in 1..TWIGS) {
                val along = 0.35f + 0.6f * twig / TWIGS
                val foot = hand.center + direction(angle, length * along)
                val reach = length * 0.34f * (1.15f - along)
                for (side in listOf(-1f, 1f)) {
                    lights.link(
                        foot, foot + direction(angle + side * TWO_PI / 6, reach), hand.size * 0.02f, FROST.mix(DEEP, 0.4f),
                        1.4f * full * glow
                    )
                }
            }
        }
    }

    override fun hideCharge() = block.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val glint = sin(frame.time * 2.3f + it.share * 60f).coerceAtLeast(0f)
        lights.spot(it.center.x, it.center.y, it.radius * 1.4f, DEEP, 0.6f * it.glow)
        lights.star(it.center, it.radius * 1.9f, FROST, glint * glint * it.glow, turn = it.share * 7f)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        splinters.burst(hand, SPLINTERS, speed = 7f, FROST to DEEP, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / SHATTER_SECONDS
        if (left <= 0f) {
            shards.hide()
            return false
        }
        val reach = 0.9f + 2.8f * (1f - left * left)
        shards.showOn(hand, hand.center, hand.size * reach, brightness = 1.4f * left, age * 3f)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        snow.update(frame.step, lights)
        splinters.update(frame.step, drag = 1.8f, fall = 1.6f)
        splinters.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SPLINTERS = 130
        const val ARMS = 6
        const val TWIGS = 4
        const val SHATTER_SECONDS = 0.85f
    }
}
