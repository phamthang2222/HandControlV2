package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.CombinedForm
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.NewModel
import com.phamthang.base.engine.render.effect.Part
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.TWO_PI
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.onScreen
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * How a ring turns around a fingertip. Lengths are in palm lengths.
 *
 * @param colors of the lights that race around with the ring
 * @param lights how many of them there are
 * @param climb how far they wind along the finger on the way, in radii of the ring. 0 keeps them on it.
 * @param turns how often the ring goes around in a second
 */
class Spin(
    val radius: Float,
    val colors: Pair<LightColor, LightColor>,
    val lights: Int = 2,
    val climb: Float = 0f,
    val turns: Float = 0.5f
)

/**
 * A ring of small shapes that turns around a raised fingertip, in front of the finger and behind it.
 *
 * @param finger is invisible and hides what is behind the finger
 * @param isMiddle whether it is on the middle finger. That one turns the other way.
 * @param isTwin whether both fingers have a ring, which then get smaller when the fingers are close to each other
 */
class FingerSpin(
    private val ring: EffectModel,
    private val finger: EffectModel,
    private val spin: Spin,
    private val isMiddle: Boolean = false,
    private val isTwin: Boolean = false
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.45f)
    private val way = if (isMiddle) -1f else 1f
    private var turn = 0f

    override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (hand == null) {
            ring.hide()
            finger.hide()
            return
        }
        val growth = ease(presence.glow)
        // Whirls up at first and then settles down.
        turn = (turn + way * frame.step * TWO_PI * spin.turns * (1f + 3f * (1f - growth))).mod(TWO_PI)
        val tip = if (isMiddle) hand.middleTip else hand.indexTip
        val along = hand.alongFinger()
        val across = (along cross TOWARDS_VIEWER).normalizedOrNull() ?: Vec3(1f, 0f, 0f)
        // Leans towards the viewer, so that the ring looks round, and sways a little.
        val lean = LEAN + SWAY * sin(frame.time * 1.9f + way)
        val aside = SWAY * sin(frame.time * 1.3f)
        val axis = (along * cos(lean) + TOWARDS_VIEWER * sin(lean) + across * aside).normalizedOrNull() ?: along
        val side = (across - axis * (across dot axis)).normalizedOrNull() ?: across
        val front = side cross axis
        val center = tip - along * (hand.size * BELOW_TIP)
        val radius = hand.size * growth * if (isTwin) minOf(spin.radius, hand.roomPerFinger()) else spin.radius
        ring.show(
            center, side * cos(turn) - front * sin(turn), axis, side * sin(turn) + front * cos(turn),
            radius, brightness = 1.1f * presence.glow, phase = 0f
        )
        finger.show(tip, across, along, TOWARDS_VIEWER, hand.size, brightness = 1f, phase = 0f)
        repeat(spin.lights) { index ->
            drawLight(center, side, axis, front, radius, hand.size, turn + index * TWO_PI / spin.lights, lights)
        }
        lights.spot(tip.x, tip.y, hand.size * 0.45f, spin.colors.first, 0.35f * presence.glow)
    }

    /** A light with a long tail. It is dim while it is behind the finger. */
    private fun drawLight(
        center: Vec3, side: Vec3, axis: Vec3, front: Vec3, radius: Float, size: Float, start: Float, lights: LightBatch
    ) {
        val points = List(TAIL_POINTS) { index ->
            val behind = index / (TAIL_POINTS - 1f)
            val angle = start - way * behind * TAIL_ANGLE
            val height = spin.climb * radius * (0.5f - behind)
            val reach = radius * (REACH - 0.2f * behind * minOf(1f, spin.climb))
            val place = center + side * (sin(angle) * reach) + front * (cos(angle) * reach) + axis * height
            val at = place.onScreen()
            val light = (1f - behind) * (0.55f + 0.45f * cos(angle)) * presence.glow
            LinePoint(
                at.x, at.y, size * (0.035f - 0.022f * behind),
                spin.colors.first.mix(spin.colors.second, behind), 2.1f * light, heat = 0.8f * (1f - behind) * light
            )
        }
        lights.line(points)
        lights.spot(points[0].x, points[0].y, size * 0.055f, spin.colors.first, points[0].brightness, heat = 1f)
    }

    /** The fingers are close to each other and point the same way. */
    private fun HandInSpace.alongFinger(): Vec3 {
        val base = if (isMiddle) center + up * ((indexBase - center) dot up) else indexBase
        return ((if (isMiddle) middleTip else indexTip) - base).normalizedOrNull() ?: up
    }

    private fun HandInSpace.roomPerFinger(): Float =
        ((indexTip - middleTip).length / size * 0.6f).coerceAtLeast(SMALLEST_RADIUS)

    private companion object {
        val TOWARDS_VIEWER = Vec3(0f, 0f, 1f)
        const val LEAN = 0.42f
        const val SWAY = 0.16f
        const val BELOW_TIP = 0.1f
        const val SMALLEST_RADIUS = 0.17f
        const val REACH = 1.22f
        const val TAIL_POINTS = 16
        const val TAIL_ANGLE = PI.toFloat() * 0.8f
    }
}

/** The names of the parts that turn around the fingertips. */
private const val FINGER = "finger"

/** Adds a ring to a form for one finger. Takes [SPIN_MODELS] models. */
internal fun EffectForm.withSpin(newModel: NewModel, spin: Spin): EffectForm =
    CombinedForm(this, FingerSpin(newModel("spin_${Part.ONE_FINGER}"), newModel(FINGER), spin))

/** Adds a ring on each finger to a form for two fingers. Takes [TWIN_SPIN_MODELS] models. */
internal fun EffectForm.withTwinSpin(newModel: NewModel, index: Spin, middle: Spin = index): EffectForm {
    fun on(spin: Spin, isMiddle: Boolean) =
        FingerSpin(newModel("spin_${Part.TWO_FINGERS}"), newModel(FINGER), spin, isMiddle, isTwin = true)
    return CombinedForm(this, on(index, isMiddle = false), on(middle, isMiddle = true))
}

internal const val SPIN_MODELS = 2
internal const val TWIN_SPIN_MODELS = 4
