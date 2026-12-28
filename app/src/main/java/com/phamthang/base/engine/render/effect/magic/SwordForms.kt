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
import com.phamthang.base.engine.render.effect.angle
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
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.burst
import com.phamthang.base.engine.render.effect.showOn
import kotlin.math.sin
import kotlin.random.Random

/**
 * Swords: one that flies above a finger, two that cross, a wheel of eight and a circle of eight that
 * stands guard around the fist. They come from Blender; the light on their blades is drawn here.
 *
 * @param newModel is called [SWORD_MODELS] times
 */
fun swordForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FlyingSword(newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to DrawnSwords(random, newModel(Part.TWO_FINGERS), radius = 1.1f, speed = 1f) {
        (it.indexTip + it.middleTip) * 0.5f + it.up * (it.size * 0.75f)
    },
    HandGesture.OPEN_PALM to DrawnSwords(random, newModel(Part.OPEN_PALM), radius = 1.5f, speed = 1.5f) { it.center },
    HandGesture.FIST to SwordRain(random, newModel(Part.FIST), List(RAIN) { newModel(LOOSE_SWORD) })
)

private const val RAIN = 9
const val SWORD_MODELS = 4 + RAIN
private const val LOOSE_SWORD = "loose_sword"

private val JADE = LightColor(0.2f, 0.75f, 1f)
private val STEEL = LightColor(0.06f, 0.3f, 1f)

/** A sword that hovers above one fingertip and leaves a trail of light when it moves. */
private class FlyingSword(private val sword: EffectModel) : EffectForm {

    private val presence = Presence()
    private val trail = ArrayDeque<Vec3>()

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            trail.clear()
            return sword.hide()
        }
        val glow = presence.glow
        val radius = hand.size * RADIUS * ease(glow)
        val center = hand.indexTip + hand.up * (radius * 1.15f + hand.size * 0.05f * sin(frame.time * 3f))
        trail.addFirst(center)
        while (trail.size > TRAIL_POINTS) trail.removeLast()
        lights.line(trail.mapIndexed { index, point ->
            val left = 1f - index / TRAIL_POINTS.toFloat()
            LinePoint(point.x, point.y, hand.size * 0.22f * left, JADE, 0.6f * left * glow, heat = 0.4f * left)
        })
        lights.spot(center.x, center.y, radius * 1.1f, STEEL, 0.4f * glow)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.2f, JADE, 0.8f * glow, heat = 0.5f)
        sword.showOn(hand, center, radius, glow, frame.time * 1.5f)
    }

    private companion object {
        /** In palm lengths. */
        const val RADIUS = 0.62f
        const val TRAIL_POINTS = 14
    }
}

/** Several swords that move as one, with sparks that fly off their blades. */
private class DrawnSwords(
    private val random: Random,
    private val swords: EffectModel,
    private val radius: Float,
    private val speed: Float,
    private val place: (HandInSpace) -> Vec3
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val sparks = Particles(MAX_SPARKS)
    private val emitter = Emitter(SPARKS_PER_SECOND)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.5f, fall = 0.8f)
        sparks.draw(lights, brightness = 1.8f)
        val hand = presence.update(frame) ?: return swords.hide()
        val center = place(hand)
        val size = hand.size * radius * ease(presence.glow)
        lights.spot(center.x, center.y, size * 1.2f, STEEL, 0.4f * presence.glow)
        lights.spot(center.x, center.y, size * 0.3f, JADE, 0.6f * presence.glow, heat = 0.4f)
        swords.showOn(hand, center, size, presence.glow, frame.time * speed)
        if (frame.hand == null) return
        repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), size)
            val at = center + way * random.nextFloat()
            sparks.add(
                at.x, at.y, way.x * 0.8f, way.y * 0.8f,
                radius = hand.size * (0.015f + 0.025f * random.nextFloat()),
                color = JADE, lifetime = 0.3f + 0.5f * random.nextFloat()
            )
        }
    }

    private companion object {
        const val MAX_SPARKS = 50
        const val SPARKS_PER_SECOND = 45f
    }
}

/** Fast, straight cuts through the air that all meet in the fist. */
private val CUTS = FistStyle(
    colors = JADE to STEEL,
    stream = Stream(perSecond = 26f, seconds = 0.4f, tail = 0.7f, points = 4, halfWidth = 0.034f) { progress, mote ->
        val aim = direction(mote.a * TWO_PI, 1f)
        aim * (3.8f * (1f - progress)) + Vec3(-aim.y, aim.x, 0f) * ((mote.b - 0.5f) * 0.7f)
    },
    outline = Outline.spikes(count = 4, depth = 0.85f),
    spin = 1.2f
)

/**
 * Swords that circle the fist and point at it. Opening the hand throws them into the air, where they
 * hang over the screen until they come down as rain.
 */
private class SwordRain(private val random: Random, private val guard: EffectModel, swords: List<EffectModel>) : ChargedForm(
    random, CUTS,
    Floaters(
        swords, random,
        Drift(
            size = 0.66f, sway = 0.03f, bob = 0.07f, rock = 0.05f, exit = FALL, isAimed = true, isUpsideDown = true,
            speed = 4f, gather = Orbit.WHEEL
        )
    )
) {

    private val blast = Particles(BLAST_PARTICLES)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.25f - 0.15f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.2f, STEEL, (0.3f + 0.3f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.4f * full, JADE, 0.6f * full * glow, heat = 0.3f)
        // Leans towards the viewer, so that the circle looks like one.
        val normal = (hand.normal - hand.up * LEAN).normalizedOrNull() ?: hand.normal
        guard.show(
            hand.center, hand.right, normal cross hand.right, normal, radius, brightness = 0.7f + 0.5f * full, phase
        )
    }

    override fun hideCharge() = guard.hide()

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) {
        for (floater in floaters) {
            lights.spot(floater.center.x, floater.center.y, floater.radius * 0.9f, STEEL, 0.5f * floater.glow)
            // A streak above the ones that fall.
            val fall = if (floater.age > 1f) 1f - floater.glow else 0f
            if (fall <= 0f) continue
            val tail = floater.center + Vec3(0f, floater.radius * 4f * fall, 0f)
            lights.line(
                listOf(
                    LinePoint(floater.center.x, floater.center.y, floater.radius * 0.16f, JADE, 1.4f * floater.glow, heat = 0.5f),
                    LinePoint(tail.x, tail.y, floater.radius * 0.04f, JADE, 0f)
                )
            )
        }
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        blast.burst(hand, BLAST_PARTICLES, speed = 7f, JADE to STEEL, random)

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        blast.update(frame.step, drag = 2.2f)
        blast.draw(lights, brightness = 2f)
    }

    private companion object {
        const val LEAN = 0.4f
        const val BLAST_PARTICLES = 90
    }
}

/** How hard the swords fall in the end. */
private const val FALL = -26f
