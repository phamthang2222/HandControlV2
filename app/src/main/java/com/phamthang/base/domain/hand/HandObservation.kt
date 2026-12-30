package com.phamthang.base.domain.hand

import com.phamthang.base.domain.character.Hand

/** One detected hand. */
data class HandObservation(
    /**
     * The 21 points in the order of [HandPoint], in the upright image: x to the right and y down,
     * both from 0 to 1, and z away from the camera on the scale of x.
     */
    val points: List<Vec3>,
    /** Which hand it looks like in the upright image, if known. In a mirrored image, that is the other one. */
    val looksLike: Hand? = null
)

/** Indices of the hand points that the app uses. */
object HandPoint {
    const val WRIST = 0
    const val THUMB_TIP = 4
    /** Where the thumb leaves the palm. Two joints follow, and then the tip. */
    const val THUMB_BASE = 1
    const val INDEX_BASE = 5
    const val INDEX_TIP = 8
    const val MIDDLE_BASE = 9
    const val MIDDLE_TIP = 12
    const val RING_BASE = 13
    const val LITTLE_BASE = 17
    const val COUNT = 21

    /** First point of every finger except the thumb. The next three run towards the tip. */
    val FINGERS = listOf(INDEX_BASE, MIDDLE_BASE, RING_BASE, LITTLE_BASE)
}
