package com.phamthang.base.engine.render.effect.illusion

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.angle
import com.phamthang.base.engine.render.effect.camera.MeshPoint
import com.phamthang.base.engine.render.effect.camera.corners
import com.phamthang.base.engine.render.effect.camera.drawnFloaters
import com.phamthang.base.engine.render.effect.camera.facet
import com.phamthang.base.engine.render.effect.camera.frame
import com.phamthang.base.engine.render.effect.camera.pointing
import com.phamthang.base.engine.render.effect.camera.turned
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
import com.phamthang.base.engine.render.effect.shared.overFingers
import com.phamthang.base.engine.render.effect.shared.star
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** The camera image is a pane of glass: it cracks under a finger, and a fist breaks it to pieces. */
fun brokenGlassForms(random: Random = Random.Default): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to CrackedSpot(random),
    HandGesture.TWO_FINGERS to Fissure(random),
    HandGesture.OPEN_PALM to CutCrystal(),
    HandGesture.FIST to BreakingPane(random)
)

private val ICE = LightColor(0.5f, 0.85f, 1f)
private val ROSE = LightColor(1f, 0.4f, 0.75f)
private val LIME = LightColor(0.55f, 1f, 0.6f)

/** The colors in the edges of glass, which depend on the angle. */
private fun prism(angle: Float): LightColor {
    val part = zigzag(angle / TWO_PI * 3f)
    return if (part < 0.5f) ICE.mix(ROSE, part * 2f) else ROSE.mix(LIME, part * 2f - 1f)
}

/** Cracks that spread from a point: spokes, and rings that join them. Lengths are in palm lengths. */
private class Cracks(random: Random, private val spokes: Int, private val rings: Int, private val reach: Float) {

    /** One splinter between two spokes. Its corners are seen from its middle. */
    class Splinter(val middle: Vec3, val corners: List<Vec3>, val ring: Int, val shift: Vec3, val turn: Float, val shade: Float, val spin: Float)

    private val bends = List(spokes) { spoke -> (spoke + 0.5f * (random.nextFloat() - 0.5f)) * TWO_PI / spokes }

    /** The crossings of spokes and rings, ring by ring. */
    private val knots = List(rings + 1) { ring ->
        List(spokes) { spoke ->
            val far = reach * ring / rings * (0.65f + 0.35f * ring / rings)
            val jitter = if (ring == 0) 0f else 1f + 0.4f * (random.nextFloat() - 0.5f)
            direction(bends[spoke] + 0.22f * (random.nextFloat() - 0.5f) * ring / rings, far * jitter)
        }
    }

    val splinters = (0 until rings).flatMap { ring ->
        List(spokes) { spoke ->
            val next = (spoke + 1) % spokes
            val around = if (ring == 0) {
                listOf(knots[0][spoke], knots[1][spoke], knots[1][next])
            } else {
                listOf(knots[ring][spoke], knots[ring + 1][spoke], knots[ring + 1][next], knots[ring][next])
            }
            val middle = around.reduce(Vec3::plus) * (1f / around.size)
            Splinter(
                middle, around.map { it - middle }, ring, direction(random.angle(), 0.1f + 0.22f * random.nextFloat()),
                turn = (random.nextFloat() - 0.5f) * 0.5f, shade = 0.62f + 0.56f * random.nextFloat(), spin = (random.nextFloat() - 0.5f) * 9f
            )
        }
    }

    /**
     * @param grown how many rings have cracked
     * @param strength how much the splinters break the light, from 0 to 1
     */
    fun draw(center: Vec3, size: Float, grown: Float, strength: Float, frame: EffectFrame, lights: LightBatch) {
        if (strength <= 0f) return
        val gleam = frame.time * 0.35f
        for (splinter in splinters) {
            val shown = (grown - splinter.ring).coerceIn(0f, 1f) * strength
            if (shown <= 0f) continue
            val at = center + splinter.middle * size
            val glint = maxOf(0f, cos(splinter.spin * 5f + gleam * TWO_PI)).let { it * it * it * it }
            frame.camera.facet(
                at, splinter.corners.map { it * size }, from = at + splinter.shift * (size * shown), turn = splinter.turn * shown,
                shade = 1f + (splinter.shade - 1f + 0.3f * glint) * shown
            )
        }
        for (ring in 0 until rings) for (spoke in 0 until spokes) {
            val shown = (grown - ring).coerceIn(0f, 1f)
            if (shown <= 0f) continue
            val from = knots[ring][spoke]
            val to = from + (knots[ring + 1][spoke] - from) * shown
            val width = size * 0.013f * (1.4f - ring / rings.toFloat())
            lights.crack(center + from * size, center + to * size, width, prism(bends[spoke] + gleam), strength)
            // Not every splinter is loose all the way around, or the cracks would look like a web.
            if (shown == 1f && ring + 1 < rings && splinters[ring * spokes + spoke].spin > -2f) {
                val next = knots[ring + 1][(spoke + 1) % spokes]
                lights.crack(center + to * size, center + next * size, width * 0.8f, prism(bends[spoke] + ring + gleam), 0.8f * strength)
            }
        }
    }
}

private fun LightBatch.crack(from: Vec3, to: Vec3, halfWidth: Float, color: LightColor, brightness: Float) {
    line(listOf(
        LinePoint(from.x, from.y, halfWidth * 5f, color, 0.22f * brightness),
        LinePoint(to.x, to.y, halfWidth * 5f, color, 0.22f * brightness)
    ))
    line(listOf(
        LinePoint(from.x, from.y, halfWidth, color, 1.5f * brightness, heat = 0.7f),
        LinePoint(to.x, to.y, halfWidth, color, 1.5f * brightness, heat = 0.7f)
    ))
}

private class CrackedSpot(private val random: Random) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.25f, fadeOutSeconds = 0.35f)
    private val dust = Particles(capacity = 60)
    private var cracks = newCracks()
    private var held = 0f

    private fun newCracks() = Cracks(random, spokes = 11, rings = 3, reach = 1.35f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        dust.update(frame.step, drag = 0.8f, fall = 1.6f)
        dust.draw(lights, brightness = 1.6f)
        val hand = presence.update(frame)
        if (hand == null) {
            if (held > 0f) cracks = newCracks()
            held = 0f
            return
        }
        if (held == 0f) repeat(30) {
            val way = direction(random.angle(), hand.size * 2.4f * random.nextFloat())
            dust.add(hand.indexTip.x, hand.indexTip.y, way.x, way.y, hand.size * 0.03f, ICE, lifetime = 0.8f)
        }
        held += frame.step
        // It cracks in jerks, one ring after the other.
        val grown = minOf(3f, (held * 7f).let { it.toInt() + ease(minOf(1f, it.mod(1f) * 2f)) })
        cracks.draw(hand.indexTip, hand.size, grown, ease(presence.glow), frame, lights)
        lights.star(hand.indexTip, hand.size * 0.9f, ICE, presence.glow, turn = 0.4f)
    }
}

/** A crack that runs from between two fingers up to the edge of the screen and gapes. */
private class Fissure(private val random: Random) : EffectForm {

    private class Knot(val aside: Float, val left: Float, val right: Float, val shade: Float)

    private val presence = Presence(fadeInSeconds = 0.3f)
    private var knots = newKnots()
    private var length = 0f

    private fun newKnots() = List(KNOTS) { index ->
        Knot(
            aside = (random.nextFloat() - 0.5f) * 0.62f * minOf(1f, index / 2f), left = 0.25f + 0.5f * random.nextFloat(),
            right = 0.25f + 0.5f * random.nextFloat(), shade = 0.7f + 0.65f * random.nextFloat()
        )
    }

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            if (length > 0f) knots = newKnots()
            length = 0f
            return
        }
        val glow = ease(presence.glow)
        length = minOf(KNOTS - 1f, length + frame.step * 26f)
        val along = hand.pointing
        val across = Vec3(along.y, -along.x, 0f)
        val from = hand.overFingers(0.05f).copy(z = 0f)
        fun place(index: Int, aside: Float) = from + (along * (index * 0.42f) + across * aside) * hand.size
        val breath = 0.75f + 0.25f * sin(frame.time * 2.2f)
        for (index in 0 until length.toInt()) {
            val knot = knots[index]
            val next = knots[index + 1]
            val taper = minOf(1f, (index + 1) / 3f)
            for (side in listOf(-1f, 1f)) {
                val out = if (side < 0) knot.left else knot.right
                val outer = if (side < 0) next.left else next.right
                val quad = listOf(
                    place(index, knot.aside), place(index, knot.aside + side * out * taper),
                    place(index + 1, next.aside + side * outer), place(index + 1, next.aside)
                )
                // Both sides show what lies further out, so that the gap seems to open.
                val shift = (across * (side * 0.34f * breath) + along * ((knot.shade - 1f) * 0.5f)) * (hand.size * glow)
                frame.camera.piece(quad.mapIndexed { corner, it ->
                    val shade = if (corner == 0 || corner == 3) 1f - 0.55f * glow else 1f + (knot.shade - 1f) * glow
                    MeshPoint(it.x, it.y, it.x + shift.x, it.y + shift.y, shade)
                })
                lights.crack(quad[1], quad[2], hand.size * 0.012f, prism(index * 0.7f + side), 0.8f * glow)
                if (index % 2 == 0) lights.crack(quad[2], quad[3], hand.size * 0.012f, prism(index + side), 0.7f * glow)
            }
            val pulse = 1f + 1.2f * maxOf(0f, sin(frame.time * 7f - index * 0.8f))
            lights.crack(place(index, knot.aside), place(index + 1, next.aside), hand.size * 0.035f, ICE.mix(ROSE, index / KNOTS.toFloat()), pulse * glow)
        }
    }

    private companion object {
        const val KNOTS = 15
    }
}

/** Cut crystal in front of the palm. Every face shows its own small picture of what is behind. */
private class CutCrystal : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.5f)

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame) ?: return
        val glow = ease(presence.glow)
        val turn = 0.25f * sin(frame.time * 0.5f)
        val cell = hand.size * 0.52f
        for (q in -2..2) for (r in maxOf(-2, -q - 2)..minOf(2, -q + 2)) {
            val ring = maxOf(abs(q), abs(r), abs(q + r))
            val grown = ease((presence.glow * 3f - ring * 0.8f).coerceIn(0f, 1f))
            if (grown == 0f) continue
            val seat = Vec3(SQRT3 * (q + r / 2f), 1.5f * r, 0f).turned(turn) * cell
            val at = hand.center + seat
            val angle = kotlin.math.atan2(seat.y, seat.x)
            val sweep = maxOf(0f, cos(angle - frame.time * 1.3f + ring * 0.6f)).let { it * it * it }
            val shape = corners(6, cell * 0.95f * grown, turn)
            frame.camera.facet(at, shape, from = at + seat * 0.35f, zoom = 1f + 0.75f * glow, shade = 0.92f + 0.3f * sweep * glow)
            lights.frame(at, shape, hand.size * 0.017f, prism(angle + frame.time * 0.5f), (0.6f + 1.6f * sweep) * glow)
            if (sweep > 0.85f) lights.star(at + shape[ring % 6], hand.size * 0.45f, ICE, (sweep - 0.85f) * 6f * glow, turn = 0.3f)
        }
    }

    private companion object {
        const val SQRT3 = 1.7320508f
    }
}

/** Splinters of light that shoot straight in. */
private val SPLINTERS = FistStyle(
    colors = ICE to ROSE,
    stream = Stream(perSecond = 26f, seconds = 0.7f, tail = 0.35f, points = 3, halfWidth = 0.03f) { progress, mote ->
        direction(mote.a * TWO_PI, 3.8f * (1f - progress * progress))
    },
    outline = Outline.torn(teeth = 17, depth = 0.3f)
)

/** The pane cracks further and further around the fist. When the hand opens, it bursts, and splinters stay in the air. */
private class BreakingPane(private val random: Random) : ChargedForm(
    random, SPLINTERS, drawnFloaters(11, random, Drift(size = 0.34f, rock = 1.3f, sway = 0.25f, bob = 0.22f, exit = -1.4f, gather = Orbit.WHEEL))
) {
    private var cracks = newCracks()

    private fun newCracks() = Cracks(random, spokes = 14, rings = RINGS, reach = 5.4f)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val jolt = direction(phase * 41f, hand.size * 0.035f * full * maxOf(0f, sin(phase * 13f)))
        val grown = (full * RINGS).let { it.toInt() + ease(minOf(1f, it.mod(1f) * 1.8f)) }.coerceIn(0.6f, RINGS.toFloat())
        cracks.draw(hand.center + jolt, hand.size, grown, glow * (0.55f + 0.45f * full), frame, lights)
        lights.spot(hand.center.x, hand.center.y, hand.size * 1.1f, ICE, (0.4f + 0.5f * full) * glow)
    }

    override fun hideCharge() = Unit

    override fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch) = floaters.forEach {
        val turn = it.share * 40f + frame.time * (0.5f + it.share)
        val flat = 0.35f + 0.65f * abs(cos(frame.time * 0.9f + it.share * 20f))
        val shape = listOf(Vec3(-0.75f, -0.8f, 0f), Vec3(0.85f, -0.45f, 0f), Vec3(0.3f, 0.95f, 0f), Vec3(-0.5f, 0.5f, 0f))
            .map { corner -> Vec3(corner.x * flat, corner.y, 0f).turned(turn) * (it.radius * 1.25f * ease(it.glow)) }
        frame.camera.facet(it.center, shape, from = it.center + direction(turn, it.radius), zoom = 1.9f, turn = 0.6f, shade = 1.05f + 0.6f * (1f - flat))
        lights.frame(it.center, shape, it.radius * 0.055f, prism(turn), 1.5f * it.glow)
        lights.spot(it.center.x, it.center.y, it.radius * 1.7f, prism(turn + 1f), 0.4f * it.glow)
        if (flat > 0.95f) lights.star(it.center + shape[2], it.radius * 1.6f, ICE, (flat - 0.95f) * 20f * it.glow, turn)
    }

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = Unit

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val part = age / FALL_SECONDS
        if (part >= 1f) {
            cracks = newCracks()
            return false
        }
        val left = 1f - part
        frame.camera.ripple(hand.center, hand.size * 8f * part, hand.size, hand.size * 0.35f * left)
        for (splinter in cracks.splinters) {
            val away = splinter.middle.normalizedOrNull() ?: Vec3(0f, 1f, 0f)
            val home = hand.center + splinter.middle * hand.size
            val flown = away * (hand.size * (2.6f + abs(splinter.spin) * 0.5f) * (1f - left * left)) - Vec3(0f, hand.size * 6f * part * part, 0f)
            val flat = 0.25f + 0.75f * abs(cos(splinter.spin * age * 0.8f))
            val shape = splinter.corners.map { corner -> Vec3(corner.x * flat, corner.y, 0f).turned(splinter.spin * age * 0.6f) * (hand.size * (1f - 0.55f * part)) }
            val at = home + flown
            // Every splinter takes its part of the picture along.
            frame.camera.piece(shape.mapIndexed { index, it ->
                val source = home + splinter.corners[index] * hand.size
                MeshPoint(at.x + it.x, at.y + it.y, source.x, source.y, splinter.shade + 0.4f * (1f - flat))
            })
            lights.frame(at, shape, hand.size * 0.014f, prism(splinter.spin + age), 1.2f * left)
        }
        return true
    }

    private companion object {
        const val RINGS = 5
        const val FALL_SECONDS = 1.7f
    }
}
