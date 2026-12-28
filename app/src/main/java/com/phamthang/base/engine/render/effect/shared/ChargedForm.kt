package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.FistCharge
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.ease
import kotlin.random.Random

/**
 * What makes the fist of one effect different from that of another.
 *
 * @param colors of the lights that it draws in and of the wave that it sends out
 * @param stream how lights flow into the fist
 * @param outline shape of the wave when the hand opens
 * @param spin how far the wave turns on its way, in radians
 */
class FistStyle(
    val colors: Pair<LightColor, LightColor>,
    val stream: Stream,
    val outline: Outline = Outline.CIRCLE,
    val spin: Float = 0f
)

/**
 * Basis for forms that fill up in a fist and go off when the hand opens.
 *
 * @param floaters loose shapes that the fist gathers. They float on the screen after the release.
 * @param keepsStage whether other forms wait until all of the release is over, and not just its start
 */
abstract class ChargedForm(
    random: Random,
    style: FistStyle,
    private val floaters: Floaters,
    private val keepsStage: Boolean = false
) : EffectForm {

    private val presence = Presence()
    private val charge = FistCharge()
    private val inflow = Inflow(random, style.colors, style.stream)
    private val wave = ShockWave(style.outline, style.spin)
    private var origin: HandInSpace? = null

    /** Colors of the wave when the hand opens. Read after [onRelease]. */
    protected open val waveColors: Pair<LightColor, LightColor> = style.colors

    /** Grows faster as the charge fills up, so that shapes speed up smoothly. */
    protected var phase = 0f
        private set

    final override val isFinishing: Boolean get() = charge.isReleasing || (keepsStage && origin != null)

    final override fun update(frame: EffectFrame, lights: LightBatch) {
        val hand = presence.update(frame)
        if (charge.update(frame) && hand != null) {
            origin = hand
            inflow.clear()
            floaters.release(hand, frame.space)
            onRelease(hand, frame)
            wave.start(hand, waveColors)
        }
        phase += frame.step * (1f + 3f * charge.level)
        inflow.update(frame.step, isFlowing = frame.hand != null)
        if (hand != null && !charge.isReleasing) {
            inflow.draw(hand.center, hand.size, presence.glow, lights)
            drawCharge(hand, ease(charge.level), presence.glow, frame, lights)
        } else {
            hideCharge()
        }
        wave.update(frame.step, lights)
        origin?.let { if (!drawRelease(it, charge.sinceRelease, frame, lights)) origin = null }
        floaters.update(frame, frame.hand, charge.level)
        drawAround(floaters.shown, frame, lights)
        drawAlways(frame, lights)
    }

    /**
     * Draws the form on a closed fist.
     *
     * @param full how full the charge is, from 0 to 1
     */
    protected abstract fun drawCharge(
        hand: HandInSpace, full: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    )

    /** Hides the models that [drawCharge] shows. */
    protected abstract fun hideCharge()

    /** Draws light around the shapes that the fist gathers or that float on the screen, and between them. */
    protected abstract fun drawAround(floaters: List<Floater>, frame: EffectFrame, lights: LightBatch)

    protected open fun onRelease(hand: HandInSpace, frame: EffectFrame) = Unit

    /**
     * Draws what comes out of the hand, apart from the wave and the loose shapes.
     *
     * @param age time since the release, in seconds
     * @return false once it is over. It has to hide its models by then.
     */
    protected open fun drawRelease(hand: HandInSpace, age: Float, frame: EffectFrame, lights: LightBatch): Boolean = false

    /** Draws lights that live on by themselves, such as particles. */
    protected open fun drawAlways(frame: EffectFrame, lights: LightBatch) = Unit
}
