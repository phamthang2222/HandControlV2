package com.phamthang.base.engine.render.effect.tech

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.ORIGIN
import com.phamthang.base.engine.render.effect.camera.Trail
import com.phamthang.base.engine.render.effect.camera.corners
import com.phamthang.base.engine.render.effect.camera.curve
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.facet
import com.phamthang.base.engine.render.effect.camera.frame
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.settling
import com.phamthang.base.engine.render.effect.camera.zigzag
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
import com.phamthang.base.engine.render.effect.shared.Particles
import com.phamthang.base.engine.render.effect.shared.Stream
import com.phamthang.base.engine.render.effect.shared.link
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Cuts the camera image along lines of neon light, as with scissors. The pieces slide past each other. */
fun neonCutForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to SingleCut(random),
    HandGesture.TWO_FINGERS to SlidingStrip(),
    HandGesture.OPEN_PALM to TurningSlices(),
    HandGesture.FIST to CutToPieces(random)
)

private val NEON_MINT = LightColor(0.05f, 1f, 0.68f)
private val NEON_PINK = LightColor(1f, 0.08f, 0.55f)
private val NEON_LEMON = LightColor(0.95f, 0.95f, 0.1f)
private val NEONS = listOf(NEON_MINT, NEON_PINK, NEON_LEMON)

/** @param slip how far each side of the cut slides along it */
private class Cut(val through: Vec3, angle: Float, val slip: Float) {
    val along = direction(angle, 1f)
    val across = Vec3(-along.y, along.x, 0f)
    fun sideOf(point: Vec3) = (point - through) dot across
}

private class Slice(val corners: List<Vec3>, val shift: Vec3, val number: Int)

/** Parts a shape without dents. A side that nothing is left of is empty. */
private fun List<Vec3>.partedBy(cut: Cut, isAbove: Boolean): List<Vec3> {
    val sign = if (isAbove) 1f else -1f
    return indices.flatMap { index ->
        val from = this[index]
        val to = this[(index + 1) % size]
        val here = cut.sideOf(from) * sign
        val there = cut.sideOf(to) * sign
        val crossing = if (here * there < 0f) listOf(from + (to - from) * (here / (here - there))) else emptyList()
        if (here >= 0f) listOf(from) + crossing else crossing
    }
}

/** Cuts the image and lets its pieces slide. Where they end stays the same: the picture moves inside them. */
private fun CameraMesh.cut(cuts: List<Cut>) {
    val halfWidth = space.width / 2
    val halfHeight = space.height / 2
    val whole = listOf(
        Vec3(-halfWidth, -halfHeight, 0f), Vec3(halfWidth, -halfHeight, 0f), Vec3(halfWidth, halfHeight, 0f), Vec3(-halfWidth, halfHeight, 0f)
    )
    var slices = listOf(Slice(whole, ORIGIN, 0))
    for (cut in cuts) slices = slices.flatMap { slice ->
        listOf(true, false).mapNotNull { isAbove ->
            val part = slice.corners.partedBy(cut, isAbove).takeIf { it.size >= 3 } ?: return@mapNotNull null
            Slice(part, slice.shift + cut.along * if (isAbove) cut.slip else -cut.slip, slice.number * 2 + if (isAbove) 1 else 0)
        }
    }
    for (slice in slices) {
        val shade = 1f + 0.13f * ((slice.number * 5) % 3 - 1)
        piece(slice.corners.map { MeshPoint(it.x, it.y, it.x - slice.shift.x, it.y - slice.shift.y, shade) })
    }
}

/** The glowing edge of a cut, with sparks of light that run along it. */
private fun LightBatch.neon(cut: Cut, reach: Float, size: Float, color: LightColor, brightness: Float, time: Float) {
    if (brightness <= 0f) return
    for ((width, light, heat) in listOf(Triple(0.13f, 0.3f, 0f), Triple(0.022f, 1.9f, 0.8f))) curve(17) { part ->
        val away = (part - 0.5f) * 2f
        val at = cut.through + cut.along * (away * reach)
        LinePoint(at.x, at.y, size * width, color, brightness * light * (1f - 0.45f * away * away), heat)
    }
    repeat(3) { spark ->
        val away = ((time * 0.7f + spark / 3f).mod(1f) - 0.5f) * 2f
        val at = cut.through + cut.along * (away * reach)
        streak(at.x, at.y, size * 0.45f, size * 0.05f, kotlin.math.atan2(cut.along.y, cut.along.x), color, 2.2f * brightness * (1f - away * away), heat = 1f)
    }
}

private fun EffectFrame.across() = (space.width + space.height) * 0.75f

/** Cuts along the way that the finger moves. Old cuts heal behind it. */
private class SingleCut(private val random: Random) : EffectForm {

    private class Scar(val through: Vec3, val angle: Float, val slip: Float, val color: LightColor) {
        var age = 0f
    }

    private val presence = Presence(fadeInSeconds = 0.25f)
    private val trail = Trail(seconds = 0.4f)
    private val sparks = Particles(capacity = 90)
    private val scars = ArrayDeque<Scar>()
    private var angle = 0.5f
    private var count = 0
    private var rest = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 1.5f, fall = 1.2f)
        sparks.draw(lights, brightness = 2f)
        scars.forEach { it.age += frame.step / HEAL_SECONDS }
        scars.removeAll { it.age >= 1f || !frame.isChosen }
        val hand = presence.update(frame)
        trail.update(frame.hand?.indexTip, hand?.size ?: 1f, frame.step)
        rest += frame.step
        val cuts = mutableListOf<Cut>()
        if (hand != null) {
            val glow = ease(presence.glow)
            val isFast = trail.speed > SWIPE && trail.places.size > 4
            if (isFast) {
                val way = kotlin.math.atan2(trail.way.y, trail.way.x)
                angle = way
                if (rest > 0.32f) {
                    rest = 0f
                    if (scars.size == 2) scars.removeFirst()
                    scars.addLast(Scar(hand.indexTip.copy(z = 0f), way, hand.size * 0.42f, NEONS[++count % NEONS.size]))
                    repeat(24) {
                        val fly = (trail.way * (2f + 3f * random.nextFloat()) + direction(random.angle(), 1.2f)) * hand.size
                        sparks.add(hand.indexTip.x, hand.indexTip.y, fly.x, fly.y, hand.size * 0.035f, NEONS[count % NEONS.size], lifetime = 0.8f)
                    }
                }
            } else {
                angle += frame.step * 0.35f
            }
            val cut = Cut(hand.indexTip.copy(z = 0f), angle, hand.size * 0.24f * glow * (1f + 0.35f * sin(frame.time * 3f)))
            cuts += cut
            lights.neon(cut, frame.across() * ease(presence.glow), hand.size, NEONS[count % NEONS.size], glow, frame.time)
            lights.star(hand.indexTip, hand.size * 0.9f, NEONS[count % NEONS.size], glow, turn = frame.time)
        }
        for (scar in scars) {
            val left = 1f - scar.age
            val cut = Cut(scar.through, scar.angle, scar.slip * left * left)
            cuts += cut
            lights.neon(cut, frame.across(), scar.slip * 2.4f, scar.color, left, frame.time)
        }
        if (cuts.isNotEmpty()) frame.camera.cut(cuts)
    }

    private companion object {
        const val SWIPE = 5f
        const val HEAL_SECONDS = 1.3f
    }
}

/** Two cuts along the fingers. The strip between them slides up and down like film. */
private class SlidingStrip : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.3f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val angle = kotlin.math.atan2(hand.pointing.y, hand.pointing.x)
        val slip = hand.size * 0.62f * sin(frame.time * 1.7f) * glow
        val apart = hand.indexTip - hand.middleTip
        val least = (apart.normalizedOrNull() ?: Vec3(1f, 0f, 0f)) * maxOf(0f, hand.size * 0.32f - apart.length / 2)
        val left = Cut(hand.indexTip + least, angle, slip / 2)
        val right = Cut(hand.middleTip - least, angle, -slip / 2)
        frame.camera.cut(listOf(left, right))
        lights.neon(left, frame.across() * glow, hand.size, NEON_MINT, glow, frame.time)
        lights.neon(right, frame.across() * glow, hand.size, NEON_PINK, glow, -frame.time)
        // Rungs of light run through the strip.
        repeat(9) { rung ->
            val far = ((rung + frame.time * 1.6f) / 9f).mod(1f) * 2f - 1f
            val shift = left.along * (far * frame.across() * 0.7f)
            lights.link(left.through + shift, right.through + shift, hand.size * 0.014f, NEON_LEMON, 0.9f * glow * (1f - far * far))
        }
    }
}

/** Three cuts through the palm turn slowly, and the slices breathe in and out. */
private class TurningSlices : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.5f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val cuts = List(3) { index ->
            val angle = index * PI.toFloat() / 3 + frame.time * 0.32f
            Cut(hand.center + direction(angle + TWO_PI / 4, hand.size * 0.42f), angle, hand.size * 0.3f * glow * sin(frame.time * 1.9f + index * 2.1f))
        }
        frame.camera.cut(cuts)
        cuts.forEachIndexed { index, cut -> lights.neon(cut, frame.across() * glow, hand.size, NEONS[index], glow, frame.time + index * 0.2f) }
        for ((index, radius) in listOf(1.15f, 1.38f).withIndex()) {
            val shape = corners(3, hand.size * radius * glow, frame.time * if (index == 0) -0.8f else 0.8f)
            lights.frame(hand.center, shape, hand.size * 0.03f, NEONS[index], 1.5f * glow)
        }
    }
}

/** Zigzags of light. */
private val ZIGZAGS = FistStyle(
    colors = NEON_MINT to NEON_PINK,
    stream = Stream(perSecond = 20f, seconds = 1f, tail = 0.3f, points = 12, halfWidth = 0.04f) { progress, mote ->
        val out = 3.6f * (1f - progress)
        direction(mote.a * TWO_PI, out) + direction(mote.a * TWO_PI + TWO_PI / 4, 0.5f * (zigzag(progress * 5f) - 0.5f))
    },
    outline = Outline.polygon(3),
    spin = 0.8f
)

/** One cut after the other goes through the fist. When it opens, all slices jump apart and find their way back. */
private class CutToPieces(private val random: Random) : ChargedForm(
    random, ZIGZAGS, drawnFloaters(12, random, Drift(size = 0.3f, rock = 1.6f, bob = 0.2f, sway = 0.25f, circling = 0.06f, gather = Orbit.SPIRAL))
) {
    private var angles = newAngles()

    /** A cut close to a right angle with the last one makes better pieces. */
    private fun newAngles(): List<Float> {
        val first = random.angle()
        return List(CUTS) { first + it * 2.05f + (random.nextFloat() - 0.5f) * 0.4f }
    }

    private fun cuts(hand: HandInSpace, slip: (Int) -> Float) = angles.mapIndexed { index, angle ->
        val aside = direction(angle + TWO_PI / 4, hand.size * 0.55f * sin(index * 2.4f + 1f))
        Cut(hand.center + aside, angle, slip(index))
    }

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val cuts = cuts(hand) { index ->
            val on = ease((full * CUTS - index).coerceIn(0f, 1f))
            on * hand.size * (0.2f + 0.05f * sin(phase * 17f + index * 2f)) * glow * if (index % 2 == 0) 1f else -1f
        }.filterIndexed { index, _ -> full * CUTS > index }
        frame.camera.cut(cuts)
        cuts.forEachIndexed { index, cut ->
            val fresh = 1f - (full * CUTS - index - 0.4f).coerceIn(0f, 1f)
            lights.neon(cut, frame.across() * ease((full * CUTS - index).coerceIn(0f, 1f)), hand.size, NEONS[index % 3], (0.75f + 1.1f * fresh) * glow, frame.time)
        }
        val shape = corners(3, hand.size * (1.25f - 0.3f * full) * glow, phase * 1.1f)
        lights.frame(hand.center, shape, hand.size * 0.05f, NEON_PINK, 1.6f * glow)
        lights.frame(hand.center, shape.map { -it }, hand.size * 0.05f, NEON_MINT, 1.6f * glow)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEachIndexed { index, it ->
        val shape = corners(3, it.radius * ease(it.glow), turn = frame.time * (0.6f + it.share) + it.share * 9f)
        frame.camera.facet(it.center, shape, from = it.center + direction(it.share * 20f, it.radius * 2f), zoom = 1.6f, shade = 1.15f)
        lights.frame(it.center, shape, it.radius * 0.09f, NEONS[index % 3], 1.7f * it.glow)
        lights.spot(it.center.x, it.center.y, it.radius * 1.8f, NEONS[index % 3], 0.4f * it.glow)
    }

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        if (age > HEAL_SECONDS) {
            angles = newAngles()
            return false
        }
        val left = 1f - age / HEAL_SECONDS
        val cuts = cuts(hand) { index -> hand.size * 0.95f * settling(age, pace = 5f, calm = 1.6f) * left * if (index % 2 == 0) 1f else -1f }
        frame.camera.cut(cuts)
        cuts.forEachIndexed { index, cut -> lights.neon(cut, frame.across(), hand.size * (0.4f + 0.4f * left), NEONS[index % 3], 1.3f * left, frame.time) }
        return true
    }

    private companion object {
        const val CUTS = 5
        const val HEAL_SECONDS = 2.2f
    }
}
