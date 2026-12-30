package com.phamthang.base.domain.hand

/** Reads the gesture from which fingers are straight. Remembers the last hand, to avoid flutter. */
class GestureClassifier {

    private val isStraight = BooleanArray(HandPoint.FINGERS.size)
    private var gesture: HandGesture? = null
    private var candidate: HandGesture? = null
    private var candidateSince = 0L
    private var lastMillis: Long? = null

    /**
     * Returns the gesture once it has been held for a moment, and until then the one before it.
     * Null means that the fingers match no gesture.
     *
     * @param points the hand points, with the same unit on all three axes
     */
    fun classify(points: List<Vec3>, timeMillis: Long): HandGesture? {
        HandPoint.FINGERS.forEachIndexed { finger, base ->
            isStraight[finger] = isFingerStraight(points, base, wasStraight = isStraight[finger])
        }
        val seen = gestureOf(index = isStraight[0], middle = isStraight[1], isStraight[2], isStraight[3])
        if (seen != candidate) {
            candidate = seen
            candidateSince = timeMillis
        }
        // Slow phones would only notice a new gesture at the second look, half a second later.
        val isRareLook = lastMillis?.let { timeMillis - it >= MILLIS_OF_RARE_LOOK } ?: false
        lastMillis = timeMillis
        if (isRareLook && seen != null) gesture = seen
        val heldMillis = timeMillis - candidateSince
        if (heldMillis >= if (seen == null) MILLIS_TO_LEAVE else MILLIS_TO_CHANGE) gesture = seen
        return gesture
    }

    fun reset() {
        isStraight.fill(false)
        gesture = null
        candidate = null
        lastMillis = null
    }

    private fun gestureOf(index: Boolean, middle: Boolean, ring: Boolean, little: Boolean) = when {
        index && middle && ring && little -> HandGesture.OPEN_PALM
        index && middle && !ring && !little -> HandGesture.TWO_FINGERS
        index && !middle && !ring && !little -> HandGesture.ONE_FINGER
        !index && !middle && !ring && !little -> HandGesture.FIST
        else -> null
    }

    private companion object {
        const val MILLIS_TO_CHANGE = 80L
        const val MILLIS_TO_LEAVE = 200L

        /** Looks this far apart hardly ever catch a hand in the middle of a change. */
        const val MILLIS_OF_RARE_LOOK = 250L
    }
}
