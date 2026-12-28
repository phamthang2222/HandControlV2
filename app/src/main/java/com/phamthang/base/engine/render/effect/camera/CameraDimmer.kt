package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import kotlin.math.exp

/** Darkens the camera image while a fist is held, so that the light of the effect stands out in a bright room. */
class CameraDimmer {

    /** How much of the camera image is taken away, from 0 to 1. Any thread may read it. */
    @Volatile
    var darkness = 0f
        private set

    /** Moves on by one frame of [step] seconds. */
    fun update(step: Float, hands: List<HandPose?>) {
        val hasFist = hands.any { it?.gesture == HandGesture.FIST }
        val target = if (hasFist) FIST_DARKNESS else 0f
        val seconds = if (target > darkness) DARKEN_SECONDS else BRIGHTEN_SECONDS
        darkness += (target - darkness) * (1f - exp(-step / seconds))
    }

    companion object {
        const val FIST_DARKNESS = 0.6f
        /** Times to get about two thirds of the way. */
        private const val DARKEN_SECONDS = 0.2f
        /** Slower, so that the release still goes off in the dark. */
        private const val BRIGHTEN_SECONDS = 0.7f
    }
}
