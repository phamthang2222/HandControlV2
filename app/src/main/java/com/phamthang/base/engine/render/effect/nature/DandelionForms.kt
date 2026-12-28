package com.phamthang.base.engine.render.effect.nature

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.direction
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.shared.ChargedForm
import com.phamthang.base.engine.render.effect.shared.Drift
import com.phamthang.base.engine.render.effect.shared.Emitter
import com.phamthang.base.engine.render.effect.shared.FistStyle
import com.phamthang.base.engine.render.effect.shared.Floater
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import com.phamthang.base.engine.render.effect.shared.LinePoint
import com.phamthang.base.engine.render.effect.shared.Orbit
import com.phamthang.base.engine.render.effect.shared.Outline
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.halo
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/** Dandelions of light. The wind carries their seeds over the screen, and an open hand calls them back. */
fun dandelionForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SingleDandelion(random),
    HandGesture.TWO_FINGERS to BlownSeeds(random),
    HandGesture.OPEN_PALM to GrowingGlobe(random),
    HandGesture.FIST to WishInHand(random)
)

private val DOWN = LightColor(0.72f, 0.88f, 1f)
private val POLLEN = LightColor(1f, 0.68f, 0.14f)
private val STALK = LightColor(0.35f, 0.9f, 0.3f)
private val DAWN = LightColor(1f, 0.48f, 0.55f)

/** A seed with its parachute. [angle] is where the parachute points. */
private fun LightBatch.seed(at: Vec3, size: Float, angle: Float, brightness: Float, hairs: Int = 7) {
    if (brightness <= 0f) return
    val top = at + direction(angle, size)
    link(at, top, size * 0.045f, POLLEN, 1.1f * brightness)
    streak(at.x, at.y, size * 0.2f, size * 0.08f, angle, POLLEN, 1.6f * brightness, heat = 0.4f)
    repeat(hairs) { hair ->
        val spread = (hair / (hairs - 1f) - 0.5f) * 2.3f
        val tip = top + direction(angle + spread, size * 0.62f)
        line(listOf(
            LinePoint(top.x, top.y, size * 0.03f, DOWN, 1.3f * brightness, heat = 0.3f),
            LinePoint(tip.x, tip.y, size * 0.045f, DOWN, 0.9f * brightness)
        ))
    }
    spot(top.x, top.y, size * 0.12f, DOWN, 1.4f * brightness, heat = 0.6f)
}

/** Even places on a ball, as seeds sit on a flower. z points to the viewer. */
private fun onBall(index: Int, count: Int, turn: Float): Vec3 {
    val z = 1f - 2f * (index + 0.5f) / count
    val around = sqrt(1f - z * z)
    val angle = index * 2.399963f + turn
    // The axis lies across, so that the turning can be seen.
    return Vec3(z, cos(angle) * around, sin(angle) * around)
}

/**
 * A round head full of seeds. In it the image looks as through a drop of dew.
 *
 * @param grown how many of the seeds are there, from 0 to 1
 */
private fun drawHead(center: Vec3, radius: Float, count: Int, grown: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
    if (radius <= 0f) return
    frame.camera.pull(center, radius * 1.1f, -0.38f * glow)
    lights.halo(center, radius * 0.92f, DOWN, 0.45f * glow)
    val turn = frame.time * 0.5f
    val reach = radius * 0.74f
    for (index in 0 until count) {
        val shown = ((grown * count - index) * 0.25f).coerceIn(0f, 1f)
        if (shown <= 0f) break
        val seat = onBall((index * 7) % count, count, turn)
        val near = 0.55f + 0.45f * seat.z
        val angle = kotlin.math.atan2(seat.y, seat.x)
        val flat = sqrt(seat.x * seat.x + seat.y * seat.y)
        val top = center + Vec3(seat.x, seat.y, 0f) * reach
        val light = glow * shown * near
        lights.link(center + Vec3(seat.x, seat.y, 0f) * (radius * 0.15f), top, radius * 0.008f, POLLEN.mix(DOWN, 0.6f), 0.8f * light)
        repeat(6) { hair ->
            val way = direction(hair * TWO_PI / 6 + index, 1f)
            // A little umbrella, seen from the side at the edge and from above in the middle.
            val along = direction(angle, radius * 0.24f * flat * 0.7f)
            val open = Vec3(way.x * (1f - 0.75f * flat * cos(angle) * cos(angle)), way.y * (1f - 0.75f * flat * sin(angle) * sin(angle)), 0f) * (radius * 0.19f)
            val tip = top + along + open
            lights.line(listOf(
                LinePoint(top.x, top.y, radius * 0.008f, DOWN, 1.2f * light),
                LinePoint(tip.x, tip.y, radius * 0.014f, DOWN, 0.9f * light)
            ))
        }
        lights.spot(top.x, top.y, radius * 0.028f, DOWN, 1.5f * light, heat = 0.7f)
    }
    lights.spot(center.x, center.y, radius * 0.26f, POLLEN, 1.3f * glow, heat = 0.5f)
    lights.spot(center.x, center.y, radius * 0.9f, DAWN, 0.45f * glow)
}

/** Seeds that sail on the wind until they fade. */
private class LooseSeeds(private val random: Random, private val most: Int) {

    private class Seed(var place: Vec3, val speed: Vec3, val size: Float, val phase: Float, val seconds: Float) {
        var age = 0f
    }

    private val seeds = ArrayDeque<Seed>()

    fun add(place: Vec3, speed: Vec3, size: Float, seconds: Float) {
        if (seeds.size == most) seeds.removeFirst()
        seeds.addLast(Seed(place, speed, size, random.angle(), seconds))
    }

    fun update(frame: EffectFrame, lights: LightBatch) {
        for (seed in seeds) {
            seed.age += frame.step
            val sway = Vec3(sin(seed.age * 1.9f + seed.phase), 0.5f * cos(seed.age * 1.3f + seed.phase), 0f) * (seed.size * 1.6f)
            seed.place += (seed.speed * kotlin.math.exp(-seed.age * 0.7f) + sway) * frame.step
            val part = seed.age / seed.seconds
            lights.seed(seed.place, seed.size, TWO_PI / 4 + 0.5f * sin(seed.age * 1.6f + seed.phase), minOf(1f, part * 6f) * (1f - part).coerceAtLeast(0f), hairs = 5)
        }
        seeds.removeAll { it.age >= it.seconds || !frame.isChosen }
    }
}

private class SingleDandelion(private val random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)
    private val loose = LooseSeeds(random, most = 14)
    private val emitter = Emitter(perSecond = 2.6f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        loose.update(frame, lights)
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val sway = 0.16f * sin(frame.time * 1.4f)
        val height = hand.size * 1.05f * glow
        fun stalk(part: Float) = hand.indexTip + hand.pointing * (height * part) + Vec3(hand.size * sway * part * part, 0f, 0f)
        lights.curve(10) { part ->
            val at = stalk(part)
            LinePoint(at.x, at.y, hand.size * 0.035f, STALK, 1.3f * glow, heat = 0.15f)
        }
        val head = stalk(1f)
        drawHead(head, hand.size * 0.62f * glow, count = 34, grown = 1f, glow, frame, lights)
        if (frame.hand != null) repeat(emitter.count(frame.step)) {
            val way = direction(random.angle(), hand.size * 0.45f)
            loose.add(head + way, way * 0.8f + Vec3(hand.size * 0.8f, hand.size * 0.7f, 0f), hand.size * 0.17f, seconds = 2.6f)
        }
    }
}

/** A breeze blows from the two fingers and takes a stream of seeds along. */
private class BlownSeeds(private val random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.4f)
    private val loose = LooseSeeds(random, most = 30)
    private val emitter = Emitter(perSecond = 11f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        loose.update(frame, lights)
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val along = hand.pointing
        val across = Vec3(along.y, -along.x, 0f)
        repeat(4) { gust ->
            val at = hand.overFingers(0.7f + gust * 0.9f)
            frame.camera.push(at, hand.size * 1.1f, (across * sin(frame.time * 3f - gust * 1.5f) + along * 0.4f) * (hand.size * 0.26f * glow))
        }
        repeat(6) { wind ->
            val start = (frame.time * 0.6f + wind / 6f).mod(1f)
            lights.curve(20) { behind ->
                val part = (start - behind * 0.28f).coerceAtLeast(0f)
                val swing = (wind / 5f - 0.5f) * (0.5f + 2.2f * part) + 0.28f * sin(part * 9f + wind)
                val at = hand.overFingers(0.1f) + (along * (part * 4.2f) + across * swing) * hand.size
                LinePoint(at.x, at.y, hand.size * 0.028f * (1f - behind), DOWN.mix(DAWN, wind / 5f), 1.2f * glow * (1f - behind) * (1f - part), heat = 0.2f)
            }
        }
        for (tip in listOf(hand.indexTip, hand.middleTip)) {
            drawHead(tip + along * (hand.size * 0.32f), hand.size * 0.33f * glow, count = 16, grown = 1f, glow, frame, lights)
        }
        if (frame.hand != null) repeat(emitter.count(frame.step)) {
            val way = along * (2.2f + 1.8f * random.nextFloat()) + across * ((random.nextFloat() - 0.5f) * 2.2f)
            loose.add(hand.overFingers(0.35f), way * hand.size, hand.size * (0.13f + 0.09f * random.nextFloat()), seconds = 2.4f)
        }
    }
}

/** Seeds come from all over the screen and build a great globe above the hand, as long as it is held up. */
private class GrowingGlobe(private val random: Random) : EffectForm {

    private class Traveller(val from: Vec3, val bend: Float, val pace: Float) {
        var way = 0f
    }

    private val presence = Presence(fadeInSeconds = 0.4f, fadeOutSeconds = 0.35f)
    private val travellers = ArrayDeque<Traveller>()
    private val emitter = Emitter(perSecond = 13f)
    private var grown = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            grown = 0f
            travellers.clear()
            return
        }
        val glow = ease(presence.glow)
        if (frame.hand != null) grown = minOf(1f, grown + frame.step / GROW_SECONDS)
        val radius = hand.size * (0.55f + 0.95f * ease(grown)) * glow
        val lift = hand.pointing * (hand.size * 1.3f + radius * 0.8f)
        val top = frame.space.height / 2 - radius
        val center = (hand.center + lift).let { Vec3(it.x, minOf(it.y, top), 0f) }
        repeat(emitter.count(frame.step)) {
            if (travellers.size < 26) {
                val side = direction(random.angle(), 0.62f)
                travellers.addLast(Traveller(Vec3(side.x * frame.space.width * 1.1f, side.y * frame.space.height, 0f), (random.nextFloat() - 0.5f) * 1.6f, 0.4f + 0.3f * random.nextFloat()))
            }
        }
        frame.camera.pull(center, radius * 2.6f, 0.22f * glow)
        drawHead(center, radius, count = 72, grown = 0.25f + 0.75f * grown, glow, frame, lights)
        for (seed in travellers) {
            seed.way += frame.step * seed.pace
            val part = ease(minOf(1f, seed.way))
            val path = center - seed.from
            val bow = Vec3(-path.y, path.x, 0f) * (seed.bend * part * (1f - part))
            val at = seed.from + path * part + bow
            val heading = kotlin.math.atan2(-path.y, -path.x)
            lights.seed(at, hand.size * 0.2f, heading, glow * minOf(1f, seed.way * 5f) * minOf(1f, (1f - part) * 5f), hairs = 6)
        }
        travellers.removeAll { it.way >= 1f }
        // The hand holds it with a thread of light.
        lights.curve(12) { part ->
            val at = hand.center + (center - hand.center) * part + Vec3(hand.size * 0.1f * sin(part * 6f + frame.time * 2f) * (1f - part), 0f, 0f)
            LinePoint(at.x, at.y, hand.size * 0.03f, STALK, 0.9f * glow * (0.4f + 0.6f * part))
        }
    }

    private companion object {
        const val GROW_SECONDS = 3.5f
    }
}

/** Down that drifts in on wavy ways, each light with a small star. */
private val DRIFTING_DOWN = FistStyle(
    colors = DOWN to POLLEN,
    stream = Stream(perSecond = 18f, seconds = 1.6f, tail = 0.12f, points = 6, halfWidth = 0.022f, head = 0.24f) { progress, mote ->
        val out = 3.7f * (1f - progress)
        direction(mote.a * TWO_PI + 0.4f * sin(progress * 8f + mote.b * 6f), out)
    },
    outline = Outline { angle -> 1f + 0.05f * cos(angle * 16f) }
)

/** The fist folds a dandelion up. When it opens, the whole head is blown away and seeds float everywhere. */
private class WishInHand(private val random: Random) : ChargedForm(
    random, DRIFTING_DOWN, drawnFloaters(16, random, Drift(size = 0.3f, climb = 0.05f, sway = 0.42f, bob = 0.2f, pace = 0.9f, rock = 0.6f, exit = 0.7f, gather = Orbit.WHEEL))
) {
    private val loose = LooseSeeds(random, most = 36)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val breath = 1f + 0.05f * sin(phase * 7f)
        drawHead(hand.center, hand.size * (0.75f + 0.55f * full) * breath * glow, count = 60, grown = 0.3f + 0.7f * full, glow, frame, lights)
        lights.spot(hand.center.x, hand.center.y, hand.size * (0.4f + 0.4f * full), POLLEN, (0.7f + 0.8f * full) * glow, heat = 0.7f * full)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        lights.seed(it.center, it.radius, TWO_PI / 4 + 0.5f * sin(frame.time * 1.2f + index), it.glow, hairs = 9)
        lights.spot(it.center.x, it.center.y + it.radius, it.radius * 1.1f, DOWN, 0.3f * it.glow)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = repeat(36) { index ->
        val way = direction(index * TWO_PI / 36, 2f + 5f * random.nextFloat())
        loose.add(hand.center, way * hand.size, hand.size * (0.16f + 0.1f * random.nextFloat()), seconds = 2.6f + random.nextFloat())
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / 1.4f
        if (left <= 0f) return false
        frame.camera.ripple(hand.center, hand.size * 6f * (1f - left * left), hand.size * 1.4f, hand.size * 0.34f * left)
        lights.spot(hand.center.x, hand.center.y, hand.size * 2.4f, DAWN, 0.8f * left)
        return true
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = loose.update(frame, lights)
}
