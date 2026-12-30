package com.phamthang.base.domain.hand

/**
 * Compares bones with each other, so it works however the hand is turned.
 *
 * @param points the hand points, with the same unit on all three axes
 * @param base first point of the finger, one of [HandPoint.FINGERS]
 * @param wasStraight makes a finger that is half bent stay as it was
 */
internal fun isFingerStraight(points: List<Vec3>, base: Int, wasStraight: Boolean): Boolean {
    val palm = (points[base] - points[HandPoint.WRIST]).normalizedOrNull() ?: return false
    val lower = (points[base + 1] - points[base]).normalizedOrNull() ?: return false
    val upper = (points[base + 3] - points[base + 1]).normalizedOrNull() ?: return false
    val slack = if (wasStraight) SLACK else 0f
    return (lower dot upper) > STRAIGHT_COSINE - slack && (palm dot lower) > RAISED_COSINE - slack
}

/** A thumb hardly bends when it is folded in. What tells is how far its tip is from the other side of the palm. */
internal fun isThumbSpread(points: List<Vec3>, wasSpread: Boolean): Boolean {
    val little = points[HandPoint.LITTLE_BASE]
    val palmWidth = (points[HandPoint.INDEX_BASE] - little).length
    val reach = (points[HandPoint.THUMB_TIP] - little).length
    return reach > palmWidth * if (wasSpread) THUMB_STAYS else THUMB_SPREADS
}

private const val STRAIGHT_COSINE = 0.75f
private const val RAISED_COSINE = 0.5f

/** A straight finger has to bend this much further before it counts as bent. */
private const val SLACK = 0.2f

/** In palm widths. Folded in, it reaches up to 1.3, and spread out, from 1.7 to 2.3. */
private const val THUMB_SPREADS = 1.5f
private const val THUMB_STAYS = 1.35f
