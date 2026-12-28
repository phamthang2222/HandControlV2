package com.phamthang.base.engine.render.effect.art

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.camera.Trail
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
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.overIndex
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Black ink that spreads over the image as in water. Its edges and veins are of gold. */
fun inkBloomForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to InkBrush(random),
    HandGesture.TWO_FINGERS to InkSerpents(),
    HandGesture.OPEN_PALM to InkFlower(),
    HandGesture.FIST to InkFlood(random)
)

private val GOLD = LightColor(1f, 0.66f, 0.16f)
private val PALE_GOLD = LightColor(1f, 0.88f, 0.55f)
private val VIOLET = LightColor(0.42f, 0.2f, 0.95f)

/** An uneven edge that flows, as of ink on wet paper. */
private fun wet(seed: Float, time: Float, depth: Float = 1f) = Outline { angle ->
    1f + depth * (0.16f * sin(angle * 3f + seed + time) + 0.1f * sin(angle * 5f - seed * 2f - time * 1.6f) + 0.06f * cos(angle * 9f + seed * 3f + time * 0.8f))
}

/** Petals with pointed tips. */
private fun lotus(petals: Int, turn: Float, depth: Float = 0.42f) = Outline { angle ->
    val part = kotlin.math.abs(sin((angle - turn) * petals / 2f))
    1f - depth * (1f - part) * (1f - part) * 1.3f
}

/** A blot with a gold rim. */
private fun drawBlot(center: Vec3, radius: Float, reach: Outline, glow: Float, frame: EffectFrame, lights: LightBatch, rim: Float = 1f, points: Int = 28) {
    frame.camera.shadow(center, radius, 0.93f * glow, soft = 0.14f, points = points, reach = reach)
    if (rim > 0f) lights.curve(points, isClosed = true) { part ->
        val angle = part * TWO_PI * (points - 1f) / points
        val at = center + direction(angle, radius * reach.at(angle) * 0.97f)
        val shine = 0.55f + 0.45f * sin(angle * 2f + frame.time * 2.2f)
        LinePoint(at.x, at.y, radius * (0.02f + 0.025f * shine), GOLD.mix(PALE_GOLD, shine), 1.35f * rim * glow * (0.35f + 0.65f * shine), heat = 0.25f * shine)
    }
}

/** A flower of ink with gold veins, and stamens in the middle. A big one has two rows of petals. */
private fun drawLotus(center: Vec3, radius: Float, petals: Int, turn: Float, glow: Float, frame: EffectFrame, lights: LightBatch, isSmall: Boolean = false) {
    if (radius <= 0f) return
    val veins = if (isSmall) 0 else 1
    val stamens = if (isSmall) 5 else 12
    repeat(if (isSmall) 1 else 2) { row ->
        val size = radius * (1f - 0.36f * row)
        val slant = turn + row * PI.toFloat() / petals
        drawBlot(center, size, lotus(petals, slant), glow, frame, lights, points = petals * if (isSmall) 5 else 8)
        repeat(petals) { petal ->
            val angle = slant + (petal + 0.5f) * TWO_PI / petals
            for (vein in -veins..veins) lights.curve(if (isSmall) 4 else 6) { part ->
                val at = center + direction(angle + vein * 0.2f * sin(part * PI.toFloat()), size * (0.25f + 0.65f * part * (1f - 0.12f * vein * vein)))
                LinePoint(at.x, at.y, radius * 0.011f * (1.3f - part), GOLD, (1f - 0.25f * vein * vein) * glow * (1f - 0.7f * part))
            }
        }
    }
    repeat(stamens) { index ->
        val tip = center + direction(index * TWO_PI / stamens - turn, radius * 0.17f)
        lights.link(center, tip, radius * 0.012f, GOLD, glow)
        lights.spot(tip.x, tip.y, radius * 0.035f, PALE_GOLD, 1.5f * glow, heat = 0.5f)
    }
    lights.spot(center.x, center.y, radius * 0.5f, VIOLET, 0.55f * glow)
}

/** Writes with ink. The strokes run together, and drops beside them open into small flowers. */
private class InkBrush(private val random: Random) : EffectForm {

    private class Drop(val place: Vec3, val size: Float, val seed: Float) {
        var age = 0f
    }

    private val presence = Presence(fadeInSeconds = 0.35f)
    private val trail = Trail(seconds = 1.5f)
    private val drops = ArrayDeque<Drop>()
    private val emitter = Emitter(perSecond = 4f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        trail.update(frame.hand?.indexTip, frame.hand?.size ?: 1f, frame.step)
        if (!frame.isChosen) {
            trail.clear()
            drops.clear()
        }
        // One blot for every third step keeps the stroke whole and costs little.
        val stroke = trail.places.filterIndexed { index, _ -> index % 3 == 0 }
        stroke.forEachIndexed { index, step ->
            val size = step.size * 0.27f * (1f - step.age * 0.55f) * (1f + 0.25f * sin(index * 1.7f))
            frame.camera.shadow(step.place, size, 0.9f * (1f - step.age * step.age), soft = 0.35f, points = 12, reach = wet(index.toFloat(), frame.time))
        }
        if (trail.places.size > 2) lights.line(trail.places.mapIndexed { index, step ->
            val swing = step.size * 0.09f * sin(index * 0.5f - frame.time * 3f)
            LinePoint(step.place.x + swing, step.place.y + swing, step.size * 0.025f * (1f - step.age), GOLD.mix(PALE_GOLD, 1f - step.age), 1.5f * (1f - step.age), heat = 0.4f * (1f - step.age))
        })
        for (drop in drops) {
            drop.age += frame.step / DROP_SECONDS
            val shown = minOf(1f, drop.age * 5f) * minOf(1f, (1f - drop.age).coerceAtLeast(0f) * 3f)
            drawLotus(drop.place, drop.size * ease(minOf(1f, drop.age * 3f)), petals = 5, drop.seed, shown, frame, lights, isSmall = true)
        }
        drops.removeAll { it.age >= 1f }
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val tip = hand.overIndex(0.32f)
        if (frame.hand != null) repeat(emitter.count(frame.step)) {
            if (drops.size < 7) drops.addLast(Drop(tip + direction(random.angle(), hand.size * (0.55f + 0.5f * random.nextFloat())), hand.size * (0.16f + 0.12f * random.nextFloat()), random.angle()))
        }
        frame.camera.pull(tip, hand.size * 0.9f, 0.3f * glow, twist = 0.6f * glow)
        drawBlot(tip, hand.size * 0.36f * glow, wet(2f, frame.time * 2f), glow, frame, lights)
        repeat(3) { arm ->
            lights.curve(12) { part ->
                val at = tip + direction(frame.time * 2.4f + arm * TWO_PI / 3 + part * 2.4f, hand.size * 0.55f * part)
                LinePoint(at.x, at.y, hand.size * 0.03f * (1f - part), GOLD, 1.4f * glow * (1f - part), heat = 0.4f * (1f - part))
            }
        }
    }

    private companion object {
        const val DROP_SECONDS = 1.8f
    }
}

/** Two long bodies of ink with golden scales climb from the fingers and wind around each other. */
private class InkSerpents : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.6f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val along = hand.pointing
        val across = Vec3(along.y, -along.x, 0f)
        val length = hand.size * 3f * glow
        for ((index, tip) in listOf(hand.indexTip, hand.middleTip).withIndex()) {
            val side = if (index == 0) 1f else -1f
            val base = (tip - hand.overFingers(0f))
            fun body(part: Float): Vec3 {
                val swing = side * 0.62f * sin(part * 7.5f - frame.time * 2.6f) * minOf(1f, part * 3f)
                return hand.overFingers(0f) + base * (1f - part).coerceAtLeast(0f) + along * (length * part) + across * (hand.size * swing)
            }
            repeat(SEGMENTS) { segment ->
                val part = segment / (SEGMENTS - 1f)
                val at = body(part)
                val thick = hand.size * (0.1f + 0.14f * sin(part * PI.toFloat()))
                frame.camera.shadow(at, thick, 0.92f * glow, soft = 0.3f, points = 10)
                val scale = 0.5f + 0.5f * sin(part * 26f - frame.time * 6f)
                lights.curve(9, isClosed = true) { turn ->
                    val edge = at + direction(turn * TWO_PI * 8 / 9, thick * 0.55f)
                    LinePoint(edge.x, edge.y, hand.size * 0.012f, GOLD, 0.95f * glow * scale)
                }
            }
            for (rim in listOf(-1f, 1f)) lights.curve(34) { part ->
                val here = body(part)
                val way = (body(part + 0.02f) - here).normalizedOrNull() ?: along
                val thick = hand.size * (0.1f + 0.14f * sin(part * PI.toFloat()))
                val at = here + Vec3(way.y, -way.x, 0f) * (thick * 0.9f * rim)
                LinePoint(at.x, at.y, hand.size * 0.02f, GOLD.mix(PALE_GOLD, part), 1.25f * glow, heat = 0.2f)
            }
            // The head: two eyes and long whiskers.
            val head = body(1f)
            val way = (head - body(0.96f)).normalizedOrNull() ?: along
            val beside = Vec3(way.y, -way.x, 0f)
            drawBlot(head, hand.size * 0.2f * glow, lotus(3, kotlin.math.atan2(way.y, way.x) - PI.toFloat(), depth = 0.3f), glow, frame, lights, points = 18)
            for (eye in listOf(-1f, 1f)) {
                val at = head + beside * (hand.size * 0.075f * eye) + way * (hand.size * 0.04f)
                lights.spot(at.x, at.y, hand.size * 0.05f, PALE_GOLD, 2f * glow, heat = 0.8f)
                lights.curve(10) { part ->
                    val hair = head + beside * (hand.size * eye * (0.1f + 0.4f * part)) + way * (hand.size * (0.12f + 0.12f * sin(part * 6f - frame.time * 5f)))
                    LinePoint(hair.x, hair.y, hand.size * 0.018f * (1f - part), GOLD, 1.2f * glow * (1f - part))
                }
            }
        }
    }

    private companion object {
        const val SEGMENTS = 17
    }
}

/** A lotus of ink opens behind the hand, and rings run over the image as over a pond. */
private class InkFlower : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.9f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val radius = hand.size * 1.5f * glow
        val breath = 1f + 0.04f * sin(frame.time * 1.8f)
        frame.camera.ripple(hand.center, radius * (1.15f + 0.9f * (frame.time * 0.4f).mod(1f)), hand.size * 0.5f, hand.size * 0.2f * glow * (1f - (frame.time * 0.4f).mod(1f)))
        drawLotus(hand.center, radius * breath, petals = 8, frame.time * 0.16f, glow, frame, lights)
        // Tendrils with buds grow out between the petals.
        repeat(8) { index ->
            val angle = frame.time * 0.16f + index * TWO_PI / 8
            val curl = if (index % 2 == 0) 1f else -1f
            lights.curve(16) { part ->
                val at = hand.center + direction(angle + curl * 0.55f * part * part, radius * (0.72f + 0.75f * part))
                LinePoint(at.x, at.y, hand.size * 0.024f * (1.2f - part), GOLD, 1.25f * glow)
            }
            val bud = hand.center + direction(angle + curl * 0.55f, radius * 1.47f)
            drawBlot(bud, hand.size * 0.14f * glow, lotus(4, frame.time + index), glow, frame, lights, points = 12)
        }
    }
}

/** Dark threads with a glint of gold creep in like roots. */
private val ROOTS = FistStyle(
    colors = GOLD to VIOLET,
    stream = Stream(perSecond = 20f, seconds = 1.5f, tail = 0.4f, points = 14, halfWidth = 0.028f) { progress, mote ->
        val angle = mote.a * TWO_PI + 0.35f * sin(progress * 14f + mote.b * 6f) + 0.2f * sin(progress * 31f)
        direction(angle, 3.6f * (1f - progress))
    },
    outline = Outline { angle -> 1f - 0.4f * (1f - kotlin.math.abs(sin(angle * 4f))) },
    spin = 0.35f
)

/** Ink floods the image from the fist. When the hand opens it bursts into blots, and each blooms in gold. */
private class InkFlood(private val random: Random) : ChargedForm(
    random, ROOTS, drawnFloaters(9, random, Drift(size = 0.34f, circling = -0.07f, bob = 0.16f, sway = 0.24f, pace = 0.7f, rock = 0.5f, exit = -0.5f, gather = Orbit.WHEEL))
) {
    private class Blot(val way: Vec3, val size: Float, val seed: Float)

    private var blots = emptyList<Blot>()

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.7f + 0.85f * full) * glow
        frame.camera.pull(hand.center, radius * 2.6f, (0.2f + 0.6f * full) * glow, twist = -1.1f * full * glow)
        // Arms of ink, thick at the fist and thin at the end.
        repeat(ARMS) { arm ->
            val start = arm * TWO_PI / ARMS + 0.2f * sin(phase + arm)
            fun place(part: Float) = hand.center + direction(start + 0.9f * part + 0.18f * sin(part * 9f - phase * 3f + arm), radius * (0.6f + 1.5f * part * full))
            repeat(7) { bead ->
                val part = bead / 6f
                frame.camera.shadow(place(part), hand.size * (0.3f - 0.22f * part) * glow, 0.92f * glow, soft = 0.35f, points = 10)
            }
            lights.curve(20) { part ->
                val at = place(part)
                LinePoint(at.x, at.y, hand.size * 0.03f * (1.1f - part), GOLD.mix(PALE_GOLD, part), 1.35f * glow, heat = 0.2f)
            }
        }
        drawBlot(hand.center, radius, wet(1f, phase * 1.5f), glow, frame, lights, points = 40)
        lights.spot(hand.center.x, hand.center.y, radius * 0.9f, VIOLET, (0.4f + 0.4f * full) * glow)
        // Cracks of gold open as it fills.
        repeat(9) { crack ->
            val angle = crack * TWO_PI / 9 + 0.3f * sin(crack * 5f)
            lights.curve(9) { part ->
                val at = hand.center + direction(angle + 0.3f * sin(part * 13f + crack * 2f), radius * 0.88f * part * full)
                LinePoint(at.x, at.y, hand.size * 0.03f * (1.15f - part), PALE_GOLD, 1.5f * full * glow, heat = 0.6f * (1f - part))
            }
        }
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        drawLotus(it.center, it.radius * 1.15f * ease(it.glow), petals = 5 + index % 3, frame.time * 0.4f + index, it.glow, frame, lights, isSmall = true)
        lights.spot(it.center.x, it.center.y, it.radius * 1.7f, GOLD, 0.25f * it.glow)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) {
        blots = List(12) { index ->
            Blot(direction(index * 2.4f, 1f + 0.48f * index.toFloat() * (0.7f + 0.3f * random.nextFloat())), 0.35f + 0.5f * random.nextFloat(), random.angle())
        }
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / SPLASH_SECONDS
        if (part >= 1f) return false
        val fly = 1f - (1f - minOf(1f, age * 3.4f)).let { it * it * it }
        val left = minOf(1f, (1f - part) * 2.2f)
        frame.camera.ripple(hand.center, hand.size * 6.5f * fly, hand.size * 1.3f, hand.size * 0.5f * (1f - part))
        for ((index, blot) in blots.withIndex()) {
            val at = hand.center + blot.way * (hand.size * fly)
            val bloom = ease(((age - 0.35f - index * 0.03f) * 2.2f).coerceIn(0f, 1f))
            val size = hand.size * blot.size * fly
            if (bloom < 1f) drawBlot(at, size * (1f - 0.35f * bloom), wet(blot.seed, 0f, depth = 1.5f), left, frame, lights, rim = 0.4f, points = 14)
            if (bloom > 0f) {
                drawLotus(at, size * 0.95f * bloom, petals = 5, blot.seed + age * 0.4f, left, frame, lights, isSmall = true)
                lights.spot(at.x, at.y, size * 1.3f, GOLD, 0.7f * left * bloom * (1f - part))
            }
        }
        return true
    }

    private companion object {
        const val ARMS = 7
        const val SPLASH_SECONDS = 2.4f
    }
}
