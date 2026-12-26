package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.atan2
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

/**
 * Technology: a sight that locks on, a cube within a cube, a reactor with its display and a dome of
 * hexagons that fires a beam. They come from Blender; data streams and beams are drawn here.
 *
 * @param newModel is called [CYBER_MODELS] times
 */
fun cyberForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to Sight(newModel(Part.ONE_FINGER)),
    HandGesture.TWO_FINGERS to DataCube(random, newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to Reactor(newModel(Part.OPEN_PALM)),
    HandGesture.FIST to HexagonDome(random, newModel(DOME), newModel(PANELS))
)

const val CYBER_MODELS = 5
private const val DOME = "${Part.FIST}_dome"
private const val PANELS = "${Part.FIST}_parts"

private val NEON = LightColor(0.05f, 0.7f, 1f)
private val ABYSS = LightColor(0.02f, 0.2f, 0.6f)
private val AMBER = LightColor(1f, 0.4f, 0.05f)

/** A sight around the fingertip with a label that is typed out beside it. */
private class Sight(model: EffectModel) : HeldForm(model, radius = 0.48f, speed = 1.8f) {

    override fun place(hand: HandInSpace, time: Float) = hand.indexTip

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size, ABYSS, 0.4f * glow)
        fun line(from: Vec3, to: Vec3, brightness: Float) = lights.line(
            listOf(from, to).map { LinePoint(it.x, it.y, hand.size * 0.016f, NEON, brightness * glow, heat = 0.3f * glow) }
        )
        val corner = center + Vec3(size * 1.35f, size * 0.95f, 0f)
        val end = corner + Vec3(hand.size * 0.75f, 0f, 0f)
        line(center + Vec3(size * 0.75f, size * 0.55f, 0f), corner, 1.3f)
        line(corner, end, 1.3f)
        // Bars that jump like the readings of an instrument.
        for (row in 0 until ROWS) {
            val level = 0.45f + 0.5f * sin(frame.time * (2.3f + row) + row * 1.9f)
            val start = corner + Vec3(hand.size * 0.06f, hand.size * (0.09f + 0.075f * row), 0f)
            line(start, start + Vec3(hand.size * (0.1f + 0.5f * level), 0f, 0f), 0.9f)
        }
        lights.spot(end.x, end.y, hand.size * 0.05f, AMBER, 1.6f * glow, heat = 0.7f)
    }

    private companion object {
        const val ROWS = 3
    }
}

/** A cube that two fingers feed with streams of data. */
private class DataCube(private val random: Random, model: EffectModel) : HeldForm(model, radius = 0.95f, speed = 1.5f) {

    private class Bit(val fromIndex: Boolean, val aside: Float, val color: LightColor) {
        var progress = 0f
    }

    private val bits = ArrayDeque<Bit>()
    private val emitter = Emitter(BITS_PER_SECOND)

    override fun place(hand: HandInSpace, time: Float) = hand.overFingers(0.95f + 0.04f * sin(time * 1.8f))

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.halo(center, size * 0.85f, ABYSS, 0.4f * glow)
        lights.spot(center.x, center.y, size * 0.4f, AMBER, 0.45f * glow)
        bits.forEach { it.progress += frame.step / BIT_SECONDS }
        bits.removeAll { it.progress >= 1f }
        if (frame.hand != null) {
            repeat(emitter.count(frame.step)) {
                bits.addLast(
                    Bit(random.nextBoolean(), random.nextFloat() - 0.5f, if (random.nextFloat() < 0.25f) AMBER else NEON)
                )
            }
        }
        for (bit in bits) {
            val tip = if (bit.fromIndex) hand.indexTip else hand.middleTip
            val at = tip + (center - tip) * (bit.progress * 0.8f) + hand.right * (bit.aside * hand.size * 0.22f)
            val light = sin(bit.progress * PI.toFloat())
            lights.streak(
                at.x, at.y, hand.size * 0.07f, hand.size * 0.014f, PI.toFloat() / 2, bit.color, 1.9f * light * glow, heat = 0.5f
            )
        }
        for (tip in listOf(hand.indexTip, hand.middleTip)) {
            lights.ring(tip, hand.size * 0.13f, hand.size * 0.016f, NEON, 1.2f * glow, heat = 0.3f, flatness = 0.4f)
        }
    }

    private companion object {
        const val BITS_PER_SECOND = 34f
        const val BIT_SECONDS = 0.7f
    }
}

private class Reactor(model: EffectModel) : HeldForm(model, radius = 1.4f, speed = 1.4f) {

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.2f, ABYSS, 0.7f * glow)
        lights.spot(center.x, center.y, size * 0.3f, NEON, (0.9f + 0.25f * sin(frame.time * 6f)) * glow, heat = 0.5f)
        // Rings that leave the core one after the other.
        for (pulse in 0 until PULSES) {
            val progress = (frame.time * 0.55f + pulse / PULSES.toFloat()).mod(1f)
            lights.ring(center, size * (0.2f + 0.85f * progress), size * 0.03f, NEON, 0.7f * (1f - progress) * glow)
        }
    }

    private companion object {
        const val PULSES = 2
    }
}

/** A dome of hexagons that charges. Opening the hand fires a beam and blows the dome apart. */
private class HexagonDome(private val random: Random, private val dome: EffectModel, private val panels: EffectModel) :
    ChargedForm(random, NEON to AMBER) {

    private val sparks = Particles(SPARKS)

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (1.2f - 0.15f * full) * glow
        lights.halo(hand.center, radius, ABYSS, (0.45f + 0.35f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.55f, NEON, 0.8f * full * glow, heat = 0.6f)
        // A line that scans the dome from top to bottom.
        val scan = sin(phase * 1.6f)
        val half = radius * 0.98f * sqrt(1f - scan * scan)
        lights.streak(
            hand.center.x, hand.center.y + scan * radius, half, hand.size * 0.035f, 0f, NEON, 1.6f * glow, heat = 0.6f
        )
        dome.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
    }

    override fun hideCharge() = dome.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) =
        sparks.burst(hand, SPARKS, speed = 7f, NEON to AMBER, random)

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        val left = 1f - age / BEAM_SECONDS
        if (left <= 0f) {
            panels.hide()
            return false
        }
        panels.showOn(
            hand, hand.center, hand.size * (1f + 1.7f * (1f - left * left)), brightness = 1.2f * left * left * left, age * 2f
        )
        drawBeam(hand, age, minOf(1f, left * 2.5f), lights)
        return true
    }

    /** A beam along the arm, with rings that race up it. */
    private fun drawBeam(hand: HandInSpace, age: Float, power: Float, lights: LightBatch) {
        val reach = hand.size * 14f * minOf(1f, age * 5f)
        val aim = Vec3(hand.up.x, hand.up.y, 0f).normalizedOrNull() ?: Vec3(0f, 1f, 0f)
        val end = hand.center + aim * reach
        val shake = 1f + 0.12f * sin(age * 61f)
        for ((width, color, light) in listOf(
            Triple(0.85f, ABYSS, 1f), Triple(0.42f, NEON, 1.3f), Triple(0.14f, NEON, 2f)
        )) {
            val halfWidth = hand.size * width * power * shake
            lights.line(
                listOf(
                    LinePoint(hand.center.x, hand.center.y, halfWidth * 0.4f, color, 0f),
                    LinePoint(
                        hand.center.x + aim.x * hand.size * 0.5f, hand.center.y + aim.y * hand.size * 0.5f,
                        halfWidth, color, light * power, heat = if (width < 0.2f) 1.4f else 0f
                    ),
                    LinePoint(
                        hand.center.x + aim.x * reach * 0.7f, hand.center.y + aim.y * reach * 0.7f,
                        halfWidth * 1.2f, color, light * power, heat = if (width < 0.2f) 1.4f else 0f
                    ),
                    LinePoint(end.x, end.y, halfWidth * 1.3f, color, 0f)
                )
            )
        }
        val slant = atan2(aim.y, aim.x) - PI.toFloat() / 2
        for (ring in 0 until BEAM_RINGS) {
            val along = (age * 1.7f + ring / BEAM_RINGS.toFloat()).mod(1f)
            val at = hand.center + aim * (hand.size * (0.6f + 7f * along))
            lights.ring(
                at, hand.size * (0.5f + 0.5f * along), hand.size * 0.035f, if (ring % 2 == 0) NEON else AMBER,
                1.4f * power * (1f - along), heat = 0.3f, flatness = 0.3f, slant = slant
            )
        }
        lights.spot(hand.center.x, hand.center.y, hand.size * 0.9f, NEON, 1.4f * power, heat = 1f)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) {
        sparks.update(frame.step, drag = 2f)
        sparks.draw(lights, brightness = 2f)
    }

    private companion object {
        const val SPARKS = 90
        const val BEAM_SECONDS = 1.1f
        const val BEAM_RINGS = 5
    }
}
