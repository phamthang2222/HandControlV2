package com.phamthang.base.engine.render.effect.art

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.camera.Trail
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.turned
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Ribbons of silk in the colors of a sunset. They follow the hand and fold as they turn. */
fun silkDanceForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to RibbonStroke(),
    HandGesture.TWO_FINGERS to RibbonLoops(),
    HandGesture.OPEN_PALM to SilkOrbit(),
    HandGesture.FIST to SilkCocoon(random)
)

private val SAFFRON = LightColor(1f, 0.68f, 0.1f)
private val CORAL = LightColor(1f, 0.26f, 0.16f)
private val ROSE = LightColor(1f, 0.12f, 0.45f)
private val PLUM = LightColor(0.55f, 0.12f, 0.85f)
private val SUNSET = listOf(SAFFRON, CORAL, ROSE, PLUM)

private fun sunset(part: Float): LightColor {
    val place = part.coerceIn(0f, 1f) * (SUNSET.size - 1)
    val index = minOf(place.toInt(), SUNSET.size - 2)
    return SUNSET[index].mix(SUNSET[index + 1], place - index)
}

/**
 * A ribbon made of threads that lie side by side. Where it folds, the threads come close and shine.
 *
 * @param middle the place along the ribbon, from 0 to 1
 * @param half half of its width there. A negative one shows its back.
 */
private inline fun LightBatch.silk(threads: Int, points: Int, thread: Float, brightness: Float, colors: (Float) -> LightColor, middle: (Float) -> Vec3, half: (Float) -> Float) {
    val places = List(points) { middle(it / (points - 1f)) }
    val aside = List(points) { index ->
        val way = places[minOf(index + 1, points - 1)] - places[maxOf(index - 1, 0)]
        val across = Vec3(-way.y, way.x, 0f).normalizedOrNull() ?: Vec3(1f, 0f, 0f)
        across * half(index / (points - 1f))
    }
    repeat(threads) { number ->
        val lane = if (threads == 1) 0f else number / (threads - 1f) * 2f - 1f
        val isHem = number == 0 || number == threads - 1
        val color = colors(number / maxOf(1f, threads - 1f))
        line(List(points) { index ->
            val part = index / (points - 1f)
            val at = places[index] + aside[index] * lane
            val fold = 1f - minOf(1f, aside[index].length / (thread * threads * 0.7f))
            val ends = minOf(1f, part * 9f, (1f - part) * 5f)
            LinePoint(at.x, at.y, thread * (if (isHem) 0.55f else 1f), if (isHem) SAFFRON else color, brightness * ends * ((if (isHem) 1.5f else 0.72f) + 0.5f * fold), heat = 0.25f * fold)
        })
    }
}

/** Draws in the air like a gymnast. While the hand rests, the ribbon turns in a spiral. */
private class RibbonStroke : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)
    private val trail = Trail(seconds = 1.1f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        trail.update(frame.hand?.indexTip, frame.hand?.size ?: 1f, frame.step)
        if (!frame.isChosen) trail.clear()
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val steps = trail.places
        fun past(part: Float): Vec3 = if (steps.isEmpty()) hand.indexTip else steps[(part * (steps.size - 1)).toInt()].place
        // It is pulled along behind the finger, and hangs and curls where the finger rests.
        repeat(4) { index ->
            val at = past(index / 4f)
            frame.camera.push(at, hand.size * 0.9f, trail.way * (hand.size * 0.05f * minOf(6f, trail.speed) * glow))
        }
        lights.silk(
            threads = 11, points = 44, thread = hand.size * 0.026f, 1.25f * glow, colors = ::sunset,
            middle = { part ->
                val curl = hand.size * 0.42f * part
                past(part) + hand.pointing * (hand.size * (0.12f + 1.5f * part * (1f - minOf(1f, trail.speed / 5f)))) +
                    direction(part * 11f - frame.time * 4.5f, curl)
            },
            half = { part -> hand.size * 0.19f * cos(part * 8f - frame.time * 3f) * (0.5f + 0.5f * part) }
        )
        val tip = hand.overIndex(0.1f)
        lights.star(tip, hand.size * 0.55f, SAFFRON, 1.2f * glow, turn = frame.time)
        repeat(9) { index ->
            val part = (index / 9f + frame.time * 0.5f).mod(1f)
            val at = past(part) + direction(index * 2.4f + frame.time, hand.size * (0.3f + 0.7f * part))
            lights.spot(at.x, at.y, hand.size * 0.045f, sunset(index / 9f), 1.7f * glow * (1f - part), heat = 0.5f)
        }
    }
}

/** A ribbon from each finger. Together they draw a bow with two loops. */
private class RibbonLoops : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val along = hand.pointing
        val across = Vec3(along.y, -along.x, 0f)
        val center = hand.overFingers(1.15f)
        frame.camera.pull(center, hand.size * 1.6f, 0.12f * glow, twist = 0.8f * glow * sin(frame.time * 1.2f))
        for ((index, tip) in listOf(hand.indexTip, hand.middleTip).withIndex()) {
            val side = if (index == 0) 1f else -1f
            lights.silk(
                threads = 9, points = 54, thread = hand.size * 0.026f, 1.2f * glow,
                colors = { lane -> if (index == 0) sunset(lane * 0.55f) else sunset(1f - lane * 0.5f) },
                middle = { part ->
                    val angle = part * TWO_PI * 1.15f + 0.35f * sin(frame.time * 1.5f)
                    val loop = center + across * (side * hand.size * 1.15f * sin(angle) * (0.85f + 0.15f * cos(frame.time * 2f))) +
                        along * (hand.size * 0.62f * sin(angle * 2f) + hand.size * 0.15f * sin(frame.time * 1.7f + part * 5f))
                    val start = ease(minOf(1f, part * 5f))
                    tip + (loop - tip) * (start * glow)
                },
                half = { part -> hand.size * 0.17f * cos(part * 9f + frame.time * 2f * side) * minOf(1f, part * 6f) }
            )
            lights.spot(tip.x, tip.y, hand.size * 0.13f, SAFFRON, 1.4f * glow, heat = 0.7f)
        }
        lights.star(center, hand.size * 0.7f, SAFFRON, glow, turn = frame.time * 0.8f)
    }
}

/** Wide ribbons circle the hand on tilted ways, some in front and some behind. */
private class SilkOrbit : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.7f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val radius = hand.size * 1.65f * glow
        frame.camera.ripple(hand.center, radius, hand.size * 0.9f, hand.size * 0.16f * glow * sin(frame.time * 1.6f))
        repeat(RIBBONS) { ribbon ->
            val slant = ribbon * PI.toFloat() / RIBBONS + 0.12f * sin(frame.time + ribbon)
            val head = frame.time * (1.5f + 0.2f * ribbon) + ribbon * 2.1f
            lights.silk(
                threads = 7, points = 38, thread = hand.size * 0.039f, 1.1f * glow,
                colors = { lane -> sunset((ribbon + lane) / RIBBONS) },
                middle = { part ->
                    val angle = head - part * 4.7f
                    val wave = 1f + 0.09f * sin(angle * 5f + frame.time * 2f)
                    hand.center + Vec3(cos(angle), sin(angle) * 0.4f, 0f).turned(slant) * (radius * wave)
                },
                half = { part ->
                    val angle = head - part * 4.7f
                    hand.size * 0.23f * (0.35f + 0.65f * abs(cos(angle))) * cos(part * 5f - frame.time * 1.6f + ribbon)
                }
            )
        }
        repeat(14) { index ->
            val angle = frame.time * 0.9f + index * TWO_PI / 14
            val at = hand.center + direction(angle, radius * (1.05f + 0.22f * sin(frame.time * 1.3f + index * 2f)))
            lights.spot(at.x, at.y, hand.size * (0.03f + 0.02f * sin(frame.time * 4f + index)), SAFFRON, 1.8f * glow, heat = 0.6f)
        }
    }

    private companion object {
        const val RIBBONS = 4
    }
}

/** Threads come in on waves, as if someone were spinning. */
private val SPINNING = FistStyle(
    colors = CORAL to SAFFRON,
    stream = Stream(perSecond = 22f, seconds = 1.3f, tail = 0.42f, points = 18, halfWidth = 0.034f) { progress, mote ->
        val out = 3.7f * (1f - progress)
        val angle = mote.a * TWO_PI
        direction(angle + progress * 0.8f, out) + direction(angle + TWO_PI / 4, 0.32f * sin(progress * 16f + mote.b * 6f) * (1f - progress))
    },
    outline = Outline { angle -> 1f + 0.1f * sin(angle * 4f) + 0.05f * sin(angle * 11f) },
    spin = 1.1f
)

/** The silk winds itself into a cocoon around the fist. Opened, it unrolls in long spirals over the screen. */
private class SilkCocoon(random: Random) : ChargedForm(
    random, SPINNING, drawnFloaters(9, random, Drift(size = 0.27f, climb = -0.05f, sway = 0.45f, bob = 0.18f, pace = 1f, rock = 1.2f, exit = -0.7f, gather = Orbit.COLUMN))
) {
    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.35f - 0.3f * full) * glow
        frame.camera.pull(hand.center, hand.size * (2.2f + 1.2f * full), (0.15f + 0.5f * full) * glow, twist = (0.4f + 1.4f * full) * glow)
        val wraps = 4 + (6 * full).toInt()
        repeat(wraps) { wrap ->
            val slant = wrap * 2.4f
            val head = phase * 3f + wrap * 1.7f
            lights.silk(
                threads = 5, points = 20, thread = hand.size * 0.034f, 1.05f * glow,
                colors = { lane -> sunset(((wrap % 4) + lane) / 4f) },
                middle = { part ->
                    val angle = head - part * 3.9f
                    hand.center + Vec3(cos(angle), sin(angle) * (0.35f + 0.09f * (wrap % 5)), 0f).turned(slant) * radius
                },
                half = { part -> hand.size * 0.13f * (0.55f + 0.45f * cos(part * 6f + wrap)) }
            )
        }
        lights.spot(hand.center.x, hand.center.y, radius * (0.5f + 0.5f * full), SAFFRON, (0.5f + 0.8f * full) * glow, heat = 0.6f * full)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        // Short pieces of ribbon that sink and turn over.
        val turn = index * 1.9f + 0.7f * sin(frame.time * 1.1f + index)
        lights.silk(
            threads = 5, points = 11, thread = it.radius * 0.15f, 1.2f * it.glow,
            colors = { lane -> sunset(((index % 4) + lane) / 4f) },
            middle = { part ->
                it.center + Vec3((part - 0.5f) * 3f, 0.42f * sin(part * 7f + frame.time * 2.2f + index), 0f).turned(turn) * it.radius
            },
            half = { part -> it.radius * 0.42f * cos(part * 4f + frame.time * 1.7f + index) }
        )
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / UNROLL_SECONDS
        if (part >= 1f) return false
        val left = 1f - part
        val reach = hand.size * 7f * (1f - left * left)
        frame.camera.pull(hand.center, reach * 1.1f + hand.size, 0f, twist = -1.5f * left * left)
        frame.camera.ripple(hand.center, reach, hand.size * 1.2f, hand.size * 0.35f * left)
        repeat(STREAMERS) { streamer ->
            val start = streamer * TWO_PI / STREAMERS + age * 1.3f
            lights.silk(
                threads = 6, points = 22, thread = hand.size * (0.035f + 0.053f * part), 1.2f * minOf(1f, left * 1.6f),
                colors = { lane -> sunset(((streamer % 4) + lane) / 4f) },
                middle = { out ->
                    val far = reach * (0.15f + 0.85f * out)
                    hand.center + direction(start + out * 2.4f + 0.16f * sin(out * 13f - age * 7f), far)
                },
                half = { out -> hand.size * (0.12f + 0.3f * part) * cos(out * 9f - age * 5f + streamer) }
            )
        }
        lights.spot(hand.center.x, hand.center.y, hand.size * 1.4f * left, SAFFRON, 1.2f * left, heat = 0.6f * left)
        return true
    }

    private companion object {
        const val STREAMERS = 7
        const val UNROLL_SECONDS = 2.1f
    }
}
