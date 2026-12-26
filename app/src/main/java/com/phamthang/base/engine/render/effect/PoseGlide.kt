package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import kotlin.math.exp

/**
 * Moves an effect smoothly from one hand detection to the next.
 *
 * Slow phones detect hands only a few times a second, and the effect would hop along. Where
 * detection keeps up with the camera, this changes nothing, so it adds no lag.
 */
class PoseGlide {

    private var target: HandPose? = null
    private var shown: HandPose? = null
    private var secondsSinceTarget = 0f
    private var interval = 0f

    /** @param step seconds since the last call */
    fun update(pose: HandPose?, step: Float): HandPose? {
        secondsSinceTarget += step
        if (pose !== target) {
            interval = if (target == null) 0f else secondsSinceTarget.coerceAtMost(MAX_INTERVAL)
            secondsSinceTarget = 0f
            target = pose
        }
        val from = shown
        val easing = (interval - SMOOTH_INTERVAL) * EASING
        shown = if (pose == null || from == null || easing <= 0f) {
            pose
        } else {
            between(from, pose, 1 - exp(-step / easing))
        }
        return shown
    }

    private fun between(from: HandPose, to: HandPose, part: Float): HandPose {
        fun mix(a: Float, b: Float) = a + (b - a) * part
        fun mix(a: ViewPoint, b: ViewPoint) = ViewPoint(mix(a.x, b.x), mix(a.y, b.y))
        fun mix(a: Vec3, b: Vec3) = a + (b - a) * part
        val up = mix(from.up, to.up).normalizedOrNull() ?: to.up
        val normal = mix(from.normal, to.normal)
        return HandPose(
            gesture = to.gesture,
            center = mix(from.center, to.center),
            indexTip = mix(from.indexTip, to.indexTip),
            middleTip = mix(from.middleTip, to.middleTip),
            indexBase = mix(from.indexBase, to.indexBase),
            size = mix(from.size, to.size),
            up = up,
            // Mixing the axes one by one skews them a little.
            normal = (normal - up * (normal dot up)).normalizedOrNull() ?: to.normal
        )
    }

    private companion object {
        /** Detections this many seconds apart look smooth as they are. */
        const val SMOOTH_INTERVAL = 0.07f
        const val MAX_INTERVAL = 0.4f

        /** Part of the interval. More is smoother but trails further behind the hand. */
        const val EASING = 0.4f
    }
}
