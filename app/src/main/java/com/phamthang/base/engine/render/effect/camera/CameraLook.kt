package com.phamthang.base.engine.render.effect.camera

import com.phamthang.base.domain.hand.Vec3

/**
 * Redraws all of the camera image in another style.
 *
 * An [amount] of 0 shows the image as it is, but gets the style ready. The first use of a style takes a moment,
 * so an effect asks for it some time before it needs it.
 *
 * @param center where the lines of the style come from
 * @param hole radius of the black ball in the middle of [Style.INK]
 * @param progress how far the burst of [Style.BLAST] has come, from 0 to 1
 * @param seconds a clock that moves the lines
 */
data class CameraLook(
    val style: Style,
    val center: Vec3,
    val amount: Float,
    val hole: Float = 0f,
    val progress: Float = 0f,
    val seconds: Float = 0f
) {
    enum class Style {
        /** Black and white like a drawn page: outlines, and lines that rush out from the middle. */
        INK,

        /** Violet light that bursts out of the middle, with jagged rings around it. */
        BLAST
    }
}
