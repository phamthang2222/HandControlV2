package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin
import kotlin.random.Random

/**
 * Hearts: one that beats, two that are linked by an arrow, a winged one and one in turning hoops that
 * scatters when it is let go. They come from Blender; the small hearts and the pulse are drawn here.
 *
 * @param newModel is called [HEART_MODELS] times
 */
fun heartForms(random: Random = Random.Default, newModel: NewModel): Map<HandGesture, EffectForm> = mapOf(
    HandGesture.ONE_FINGER to FloatingHeart(random, newModel(Part.ONE_FINGER), radius = 0.42f, above = 0.55f),
    HandGesture.TWO_FINGERS to LinkedHearts(newModel(Part.TWO_FINGERS)),
    HandGesture.OPEN_PALM to WingedHeart(random, newModel(Part.OPEN_PALM)),
    HandGesture.FIST to CagedHeart(random, newModel(Part.FIST), List(SCATTERED) { newModel(Part.ONE_FINGER) })
)

private const val SCATTERED = 9
const val HEART_MODELS = 4 + SCATTERED

private val ROSE = LightColor(1f, 0.16f, 0.4f)
private val WINE = LightColor(0.7f, 0.03f, 0.3f)
private val LILAC = LightColor(0.55f, 0.2f, 1f)

/** The outline of a heart. */
private fun LightBatch.heart(
    center: Vec3, radius: Float, halfWidth: Float, color: LightColor, brightness: Float, points: Int = SMALL_HEART_POINTS
) =
    line(
        List(points) { index ->
            val angle = index * TWO_PI / points
            val x = 16f * sin(angle).pow(3)
            val y = 13f * cos(angle) - 5f * cos(2 * angle) - 2f * cos(3 * angle) - cos(4 * angle) + 2f
            LinePoint(
                center.x + x * radius / 16f, center.y + y * radius / 16f, halfWidth, color, brightness, heat = 0.4f * brightness
            )
        },
        isClosed = true
    )

private const val SMALL_HEART_POINTS = 20
private const val BIG_HEART_POINTS = 64

/** Small hearts that rise, sway and fade. */
private class RisingHearts(private val random: Random, perSecond: Float) {

    private class Rising(val x: Float, val y: Float, val size: Float, val turn: Float, val color: LightColor) {
        var age = 0f
    }

    private val hearts = ArrayDeque<Rising>()
    private val emitter = Emitter(perSecond)

    fun feed(center: Vec3, spread: Float, size: Float, step: Float) = repeat(emitter.count(step)) {
        hearts.addLast(
            Rising(
                x = center.x + (random.nextFloat() - 0.5f) * 2f * spread,
                y = center.y + (random.nextFloat() - 0.3f) * spread,
                size = size * (0.06f + 0.07f * random.nextFloat()),
                turn = random.angle(),
                color = ROSE.mix(LILAC, random.nextFloat() * 0.7f)
            )
        )
    }

    fun update(step: Float, lights: LightBatch) {
        hearts.forEach { it.age += step / SECONDS }
        hearts.removeAll { it.age >= 1f }
        for (heart in hearts) {
            val glow = sin(heart.age * PI.toFloat())
            val at = Vec3(
                heart.x + heart.size * 1.6f * sin(heart.age * 7f + heart.turn),
                heart.y + heart.size * 11f * heart.age, 0f
            )
            lights.heart(at, heart.size, heart.size * 0.28f, heart.color, 1.5f * glow)
        }
    }

    private companion object {
        const val SECONDS = 1.7f
    }
}

/** A heart that beats over a fingertip and sends up small ones. */
private class FloatingHeart(random: Random, model: EffectModel, radius: Float, private val above: Float) :
    HeldForm(model, radius, speed = 2f) {

    private val rising = RisingHearts(random, perSecond = 4f)

    override fun place(hand: HandInSpace, time: Float) =
        hand.overIndex(above + 0.05f * sin(time * 2.4f))

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.9f, WINE, 0.45f * glow)
        lights.spot(hand.indexTip.x, hand.indexTip.y, hand.size * 0.14f, ROSE, 0.8f * glow, heat = 0.5f)
        if (frame.hand != null) rising.feed(center, size, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = rising.update(frame.step, lights)
}

/** Two hearts on one arrow. A thread of light ties them to both fingertips. */
private class LinkedHearts(model: EffectModel) : HeldForm(model, radius = 0.9f) {

    override fun place(hand: HandInSpace, time: Float) = hand.overFingers(0.72f)

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x - size * 0.35f, center.y, size * 0.95f, WINE, 0.5f * glow)
        lights.spot(center.x + size * 0.35f, center.y, size * 0.95f, LILAC, 0.35f * glow)
        for ((tip, color, side) in listOf(Triple(hand.indexTip, LILAC, 1f), Triple(hand.middleTip, ROSE, -1f))) {
            val end = center + hand.right * (size * 0.3f * side) - hand.up * (size * 0.42f)
            lights.line(List(THREAD_POINTS) { index ->
                val along = index / (THREAD_POINTS - 1f)
                val bow = sin(along * PI.toFloat()) * hand.size * 0.1f * sin(frame.time * 3f + along * 5f + side)
                val at = tip + (end - tip) * along + hand.right * bow
                LinePoint(at.x, at.y, hand.size * 0.02f, color, 1.4f * glow, heat = 0.4f)
            })
            lights.spot(tip.x, tip.y, hand.size * 0.13f, color, glow, heat = 0.6f)
        }
    }

    private companion object {
        const val THREAD_POINTS = 14
    }
}

/** A heart with wings that beat, in a circle of hearts. */
private class WingedHeart(random: Random, model: EffectModel) : HeldForm(model, radius = 1.35f) {

    private val rising = RisingHearts(random, perSecond = 5f)

    override fun place(hand: HandInSpace, time: Float) = hand.center

    override fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    ) {
        lights.spot(center.x, center.y, size * 1.25f, WINE, 0.45f * glow)
        if (frame.hand != null) rising.feed(center, size * 0.9f, hand.size, frame.step)
    }

    override fun drawAlways(frame: EffectFrame, lights: LightBatch) = rising.update(frame.step, lights)
}

/** A heart that beats faster in its hoops while a pulse runs past. Opening the hand sets hearts free. */
private class CagedHeart(random: Random, private val cage: EffectModel, scattered: List<EffectModel>) :
    ChargedForm(random, ROSE to LILAC) {

    private val swarm = Swarm(
        scattered, random, Flight(seconds = 1.9f, reach = 3.4f, size = 0.42f, climb = 0.5f, sway = 0.12f, speed = 2.5f)
    )

    override fun drawCharge(hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch) {
        val radius = hand.size * (0.95f + 0.2f * full) * glow
        lights.spot(hand.center.x, hand.center.y, radius * 1.4f, WINE, (0.35f + 0.35f * full) * glow)
        lights.spot(hand.center.x, hand.center.y, radius * 0.5f, ROSE, 0.7f * full * glow)
        drawPulse(hand, glow, lights)
        cage.showOn(hand, hand.center, radius, brightness = 0.7f + 0.5f * full, phase)
    }

    /** The line of a heart monitor, which is brightest where it was just drawn. */
    private fun drawPulse(hand: HandInSpace, glow: Float, lights: LightBatch) {
        val head = (phase * 0.45f).mod(1f)
        lights.line(List(PULSE_POINTS) { index ->
            val along = index / (PULSE_POINTS - 1f)
            val behind = (head - along).mod(1f)
            val beat = (along * 3f).mod(1f) - 0.5f
            val height = when {
                abs(beat) < 0.06f -> 0.42f * (1f - abs(beat) / 0.06f)
                beat in 0.06f..0.16f -> -0.18f * sin((beat - 0.06f) * 31f)
                else -> 0f
            }
            val at = hand.onPalm((along - 0.5f) * 3.6f, height)
            val edge = sin(along * PI.toFloat())
            LinePoint(at.x, at.y, hand.size * 0.03f, ROSE, 2.2f * exp(-behind * 3.5f) * edge * glow, heat = 0.7f)
        })
    }

    override fun hideCharge() = cage.hide()

    override fun onRelease(hand: HandInSpace, frame: EffectFrame) = swarm.start()

    override fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean {
        for (echo in 0 until ECHOES) {
            val progress = (age - echo * 0.12f) / 1.1f
            if (progress !in 0f..1f) continue
            val left = 1f - progress
            lights.heart(
                hand.center, hand.size * (0.6f + 3f * (1f - left * left)), hand.size * (0.05f + 0.08f * left),
                if (echo % 2 == 0) ROSE else LILAC, 1.6f * left, BIG_HEART_POINTS
            )
        }
        return swarm.draw(hand, age) { center, radius, glow ->
            lights.spot(center.x, center.y, radius * 1.6f, WINE, 0.5f * glow)
        }
    }

    private companion object {
        const val PULSE_POINTS = 90
        const val ECHOES = 3
    }
}
