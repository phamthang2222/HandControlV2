package com.phamthang.base.engine.render.effect.party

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
import com.phamthang.base.engine.render.effect.shared.SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.Spin
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.TWIN_SPIN_MODELS
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.withSpin
import com.phamthang.base.engine.render.effect.shared.withTwinSpin
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Halloween: a little ghost, bats around the moon, a lantern carved from a pumpkin and a cauldron
 * that boils over with ghosts and bats. They come from Blender; mist and wisps are drawn here.
 *
 * @param newModel is called [HALLOWEEN_MODELS] times
 */
fun halloweenForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to LittleGhost(newModel(Part.ONE_FINGER))
        .withSpin(newModel, Spin(radius = 0.36f, colors = VIOLET to MIST, lights = 2, turns = 0.55f)),
    HandGesture.TWO_FINGERS to MoonAndBats(newModel(MOON), List(MOON_BATS) { newModel(BAT) })
        .withTwinSpin(newModel, Spin(radius = 0.29f, colors = POTION to VIOLET, lights = 2, climb = 0.8f)),
    HandGesture.OPEN_PALM to PumpkinLantern(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to Cauldron(
        random, newModel(CAULDRON), List(SPOOKS) { newModel(if (it % 2 == 0) SPOOK else BAT) }
    )
)

private const val MOON_BATS = 2
private const val SPOOKS = 9
const val HALLOWEEN_MODELS = 4 + MOON_BATS + SPOOKS + SPIN_MODELS + TWIN_SPIN_MODELS
private const val MOON = "${Part.TWO_FINGERS}_moon"
private const val BAT = "${Part.TWO_FINGERS}_bat"
private const val CAULDRON = "${Part.FIST}_cauldron"
private const val SPOOK = "${Part.FIST}_spook"

private val MIST = LightColor(0.22f, 0.12f, 0.8f)
private val VIOLET = LightColor(0.55f, 0.12f, 1f)
private val POTION = LightColor(0.25f, 1f, 0.12f)
private val CANDLE = LightColor(1f, 0.45f, 0.06f)
private val MOONLIGHT = LightColor(1f, 0.68f, 0.25f)

/** Ghost lights that circle a shape and leave a flickering tail. */
private fun LightBatch.wisps(center: Vec3, radius: Float, count: Int, glow: Float, time: Float) {
    for (wisp in 0 until count) {
        val color = if (wisp % 2 == 0) POTION else VIOLET
        fun at(moment: Float): Vec3 {
            val angle = moment * 1.7f + wisp * TWO_PI / count
            return center + Vec3(cos(angle) * radius, (0.35f * sin(angle) + 0.2f * sin(moment * 2.7f + wisp)) * radius, 0f)
        }
        line(List(WISP_POINTS) { index ->
            val behind = index / (WISP_POINTS - 1f)
            val point = at(time - behind * 0.55f)
            LinePoint(
                point.x, point.y + radius * 0.16f * behind * (1f + 0.4f * sin(time * 11f + index)),
                radius * 0.09f * (1f - behind), color, 1.3f * (1f - behind) * glow, heat = 0.5f * (1f - behind)
            )
        })
        val head = at(time)
        spot(head.x, head.y, radius * 0.14f, color, 1.4f * glow, heat = 1f)
    }
}

private const val WISP_POINTS = 12

private class LittleGhost(model: EffectModel) : HeldForm(model, radius = 0.52f, speed = 1.6f) {

    override fun place(hand: HandInSpace, time: Float) = hand.overIndex(0.58f)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size * 0.9f, MIST, 0.5f * glow)
        lights.wisps(center, size * 1.25f, count = 3, glow, frame.time)
    }
}

/** A crescent moon with bats that fly around it. */
private class MoonAndBats(private val moon: EffectModel, private val bats: List<EffectModel>) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            moon.hide()
            bats.forEach(EffectModel::hide)
            return
        }
        val glow = presence.glow
        val center = hand.overFingers(0.85f)
        val radius = hand.size * RADIUS * ease(glow)
        lights.spot(center.x, center.y, radius * 1.7f, MIST, 0.55f * glow)
        lights.halo(center, radius * 0.75f, MOONLIGHT, 0.22f * glow)
        moon.showOn(hand, center, radius, glow, frame.time)
        bats.forEachIndexed { index, bat ->
            val angle = frame.time * 1.9f + index * TWO_PI / bats.size
            val at = center + hand.right * (cos(angle) * radius * 1.15f) +
                hand.up * (radius * (0.3f * sin(angle) + 0.12f * sin(frame.time * 4f + index * 2f))) +
                Vec3(0f, 0f, sin(angle) * radius * 0.7f)
            // Leans into the turn.
            val lean = -0.5f * sin(angle)
            val up = (hand.up * cos(lean) + hand.right * sin(lean)).normalizedOrNull() ?: hand.up
            bat.show(at, up cross hand.normal, up, hand.normal, radius * 0.48f, glow, frame.time * 2.2f + index * 0.3f)
            val seen = at.onScreen()
            lights.spot(seen.x, seen.y, radius * 0.55f, VIOLET, 0.3f * glow)
        }
    }

    private companion object {
        /** In palm lengths. */
        const val RADIUS = 0.85f
    }
}

/** A lantern whose candle flickers and throws light through the carved face. */
private class PumpkinLantern(random: Random, model: EffectModel) : HeldForm(model, radius = 1.3f) {

    private val sparks = Dust(random, perSecond = 22f, CANDLE to MOONLIGHT, fall = -0.8f, endColor = VIOLET)

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        val flicker = 0.85f + 0.15f * sin(frame.time * 13f) * sin(frame.time * 5.3f)
        lights.halo(center, size, VIOLET, 0.22f * glow)
        lights.spot(center.x, center.y, size * 1.1f, CANDLE, 0.1f * flicker * glow)
        for (side in listOf(-1f, 1f)) {
            val eye = center + (hand.right * (0.32f * side) + hand.up * 0.12f) * size
            lights.spot(eye.x, eye.y, size * 0.3f, CANDLE, 0.5f * flicker * glow)
        }
        val mouth = center - hand.up * (size * 0.33f)
        lights.streak(mouth.x, mouth.y, size * 0.6f, size * 0.24f, 0f, CANDLE, 0.5f * flicker * glow)
        if (frame.hand != null) sparks.feed(center, size * 0.8f, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = sparks.update(frame.step, lights)
}

/** Ghost lights that creep up from the ground and wave from side to side. */
private val WILL_O_WISPS = FistStyle(
    colors = POTION to VIOLET,
    stream = Stream(perSecond = 15f, seconds = 2f, tail = 0.3f, points = 14, halfWidth = 0.085f) { progress, mote ->
        val left = 1f - progress
        val angle = -TWO_PI / 4 + (mote.a - 0.5f) * 3.6f
        val way = direction(angle, 3.3f * left)
        way + Vec3(-sin(angle), cos(angle), 0f) * (0.42f * sin(progress * 12f + mote.b * TWO_PI) * minOf(1f, left * 2f))
    },
    // Slime that runs in all directions.
    outline = Outline { angle -> 0.78f + 0.14f * sin(angle * 3f + 1f) + 0.08f * sin(angle * 7f) },
    spin = -0.5f
)

/** Ghosts and bats that bob on their way around the cauldron. */
private val HAUNTING: Gathering = { seat, full, phase ->
    Orbit.tilted(height = 0.24f)(seat, full, phase * 0.8f) + Vec3(0f, 0.35f * sin(phase * 1.8f + seat.number * 2.4f), 0f)
}

/** A cauldron that boils ever harder. Opening the hand lets out what is in it to haunt the screen. */
private class Cauldron(random: Random, private val pot: EffectModel, spooks: List<EffectModel>) :
    ChargedForm(
        random, WILL_O_WISPS,
        Floaters(
            spooks, random,
            Drift(
                size = 0.55f, sway = 0.42f, bob = 0.3f, pace = 1f, rock = 0.25f, exit = 1.2f, speed = 2.6f, gather = HAUNTING
            )
        )
    ) {

    private val fumes = Dust(random, perSecond = 45f, POTION to VIOLET, fall = -1.1f)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.1f + 0.12f * full) * (1f + 0.02f * full * sin(phase * 30f)) * glow
        val brim = hand.center + hand.up * (radius * 0.45f)
        lights.halo(hand.center, radius * 0.95f, VIOLET, (0.2f + 0.15f * full) * glow)
        pot.showOn(hand, hand.center, radius, brightness = 0.8f + 0.45f * full, phase * 1.6f)
        // Steam that winds up from the brew.
        for (plume in 0 until PLUMES) {
            lights.line(List(PLUME_POINTS) { index ->
                val along = index / (PLUME_POINTS - 1f)
                val sway = sin(along * 6f - phase * 3f + plume * 2.1f) * (0.1f + 0.3f * along)
                val at = brim + (hand.right * (sway + (plume - 1) * 0.2f) + hand.up * (along * (0.6f + 0.6f * full))) * radius
                LinePoint(
                    at.x, at.y, radius * (0.08f + 0.12f * along), POTION, 0.6f * (0.4f + 0.6f * full) * sin(along * PI.toFloat()) * glow
                )
            })
        }
        lights.streak(brim.x, brim.y, radius * 0.75f, radius * 0.3f, 0f, POTION, (0.5f + 0.6f * full) * glow, heat = 0.2f)
        if (frame.hand != null) fumes.feed(brim, radius * 0.4f, hand.size, frame.step)
    }

    override fun hideCharge() = pot.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        // Each of them trails mist.
        for (puff in 0 until TRAIL) {
            val sway = 0.3f * sin(frame.time * 1.7f + it.share * 25f - puff * 0.8f)
            lights.spot(
                it.center.x + it.radius * sway * puff, it.center.y - it.radius * 0.45f * puff, it.radius * (1.3f - 0.2f * puff),
                if (it.seat.number % 2 == 0) MIST else VIOLET, (0.6f - 0.15f * puff) * it.glow
            )
        }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / MIST_SECONDS
        if (left > 0f) {
            for (puff in 0 until PUFFS) {
                val way = direction(puff * TWO_PI / PUFFS - age * 0.7f, hand.size * 2f * (1f - left * left))
                lights.spot(
                    hand.center.x + way.x, hand.center.y + way.y, hand.size * (0.7f + 0.9f * (1f - left)),
                    if (puff % 2 == 0) POTION else VIOLET, 0.45f * left
                )
            }
        }
        return left > 0f
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = fumes.update(frame.step, lights)

    private companion object {
        const val PLUMES = 3
        const val PLUME_POINTS = 14
        const val MIST_SECONDS = 1.4f
        const val PUFFS = 7
        const val TRAIL = 3
    }
}
