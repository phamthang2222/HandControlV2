package com.phamthang.base.engine.render.effect.shared

import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectForm
import com.phamthang.base.engine.render.effect.EffectFrame
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.HandInSpace
import com.phamthang.base.engine.render.effect.Presence
import com.phamthang.base.engine.render.effect.ease
import com.phamthang.base.engine.render.effect.showOn

/**
 * Basis for forms that hold one shape over a part of the hand for as long as the gesture lasts.
 *
 * @param radius size of the shape, in palm lengths
 * @param speed how fast the shape plays its animation
 */
abstract class HeldForm(
    private val model: EffectModel,
    private val radius: Float,
    private val speed: Float = 1f
) : EffectForm {

    private val presence = Presence(fadeInSeconds = 0.35f)

    final override fun update(frame: EffectFrame, lights: LightBatch) {
        drawAlways(frame, lights)
        val hand = presence.update(frame) ?: return model.hide()
        val center = place(hand, frame.time)
        val size = hand.size * radius * ease(presence.glow)
        drawLights(hand, center, size, presence.glow, frame, lights)
        model.showOn(hand, center, size, presence.glow, frame.time * speed)
    }

    /** Where the middle of the shape goes. */
    protected abstract fun place(hand: HandInSpace, time: Float): Vec3

    /**
     * Draws the light around the shape.
     *
     * @param size radius of the shape in the scene
     */
    protected abstract fun drawLights(
        hand: HandInSpace, center: Vec3, size: Float, glow: Float, frame: EffectFrame, lights: LightBatch
    )

    /** Moves on and draws lights that live on by themselves, such as particles. */
    protected open fun drawAlways(frame: EffectFrame, lights: LightBatch) = Unit
}

/** The place in the middle of two raised fingers, [above] their tips in palm lengths. */
internal fun HandInSpace.overFingers(above: Float): Vec3 = (indexTip + middleTip) * 0.5f + up * (size * above)

/** The place [above] the tip of the index finger, in palm lengths. */
internal fun HandInSpace.overIndex(above: Float): Vec3 = indexTip + up * (size * above)
