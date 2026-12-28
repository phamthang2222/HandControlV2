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
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.Floaters
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.ring
import com.phamthang.base.engine.render.effect.showOn
import kotlin.random.Random

/**
 * Magic in gold: a seal, a clock, a great circle and a star inside a gyroscope, all from Blender.
 *
 * @param newModel is called [CIRCLE_MODELS] times
 */
fun magicCircleForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to MagicCircle(newModel(Part.ONE_FINGER), radius = 0.55f, speed = 2f) { it.indexTip },
    HandGesture.TWO_FINGERS to MagicCircle(newModel(Part.TWO_FINGERS), radius = 1f, speed = 1.5f) {
        (it.indexTip + it.middleTip) * 0.5f
    },
    HandGesture.OPEN_PALM to MagicCircle(newModel(Part.OPEN_PALM), radius = 1.35f, speed = 1f) { it.center },
    HandGesture.FIST to Gyroscope(random, List(ECHOES) { newModel(Part.FIST) }, List(SEALS) { newModel(SEAL) })
)

private const val ECHOES = 3
private const val SEALS = 7
const val CIRCLE_MODELS = 3 + ECHOES + SEALS
private const val SEAL = "loose_seal"

private val GOLD = LightColor(1f, 0.5f, 0.1f)
private val AMBER = LightColor(1f, 0.25f, 0.03f)

/** A circle that turns over a part of the hand. [radius] is in palm lengths. */
private class MagicCircle(
    private val model: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return model.hide()
        model.showOn(hand, place(hand), hand.size * radius * ease(presence.glow), brightness = 1f, frame.time * speed)
    }
}

/** Lights that march in on the six lines of a turning star. */
private val SIX_LINES = FistStyle(
    colors = GOLD to AMBER,
    stream = Stream(perSecond = 40f, seconds = 1.2f, tail = 0.12f, points = 4, halfWidth = 0.03f) { progress, mote ->
        direction(mote.number % 6 * TWO_PI / 6 + progress * 1.3f, 3f * (1f - progress))
    },
    outline = Outline.star(points = 12, depth = 0.2f),
    spin = 1.4f
)

/**
 * A gyroscope that closes in on the fist while circles of runes shrink around it. Opening the hand sends
 * it out in several echoes and leaves seals in the air, which turn like coins.
 */
private class Gyroscope(random: Random, private val models: List<EffectModel>, seals: List<EffectModel>) : ChargedForm(
    random, SIX_LINES,
    Floaters(seals, random, Drift(size = 0.46f, sway = 0.05f, rock = 0.6f, tumble = 1.3f, circling = 0.09f, gather = Orbit.WHEEL))
) {

    private var isSpreading = false

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.4f - 0.4f * full) * glow
        lights.spot(hand.center.x, hand.center.y, hand.size * (0.5f + 0.7f * full), GOLD, 0.6f * full * glow)
        models.first().showOn(hand, hand.center, radius, brightness = 0.7f + 0.6f * full, phase)
        models.drop(1).forEach(EffectModel::hide)
        for (circle in 0 until RUNE_CIRCLES) drawRunes(hand, circle, full, glow, lights)
    }

    /** A circle that shrinks into the fist. Its runes are strokes of different lengths. */
    private fun drawRunes(hand: HandInSpace, circle: Int, full: Float, glow: Float, lights: LightBatch) {
        val progress = (phase * 0.28f + circle / RUNE_CIRCLES.toFloat()).mod(1f)
        val radius = hand.size * (3.4f - 2.3f * progress)
        val light = (0.4f + 0.6f * full) * glow * minOf(1f, progress * 4f, (1f - progress) * 4f)
        val turn = phase * (if (circle % 2 == 0) 0.5f else -0.5f)
        lights.ring(hand.center, radius, hand.size * 0.018f, GOLD, 1.6f * light, heat = 0.3f)
        for (rune in 0 until RUNES) {
            val angle = turn + rune * TWO_PI / RUNES
            val length = hand.size * (0.08f + 0.06f * ((rune * 7 + circle * 3) % 4))
            val middle = hand.center + direction(angle, radius - length - hand.size * 0.04f)
            // Every third one lies across.
            val slope = angle + if (rune % 3 == 0) TWO_PI / 4 else 0f
            lights.streak(middle.x, middle.y, length, hand.size * 0.026f, slope, AMBER.mix(GOLD, 0.6f), 1.8f * light, heat = 0.4f)
        }
    }

    override fun hideCharge() {
        if (!isSpreading) models.forEach(EffectModel::hide)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        isSpreading = true
    }

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        lights.spot(it.center.x, it.center.y, it.radius * 1.5f, AMBER, 0.45f * it.glow)
        lights.spot(it.center.x, it.center.y, it.radius * 0.28f, GOLD, 1.2f * it.glow, heat = 0.8f)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / SPREAD_SECONDS
        isSpreading = left > 0f
        if (!isSpreading) return false
        models.forEachIndexed { index, model ->
            val reach = 1f + (0.8f + 0.9f * index) * (1f - left * left)
            model.showOn(hand, hand.center, hand.size * reach, brightness = 1.3f * left * left, phase + index)
        }
        return true
    }

    private companion object {
        const val SPREAD_SECONDS = 0.8f
        const val RUNE_CIRCLES = 3
        const val RUNES = 18
    }
}
