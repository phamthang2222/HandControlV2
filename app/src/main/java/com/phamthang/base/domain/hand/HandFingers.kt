package com.phamthang.base.domain.hand

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.Hand

/** @property isRaised true if the finger is stretched out, and not folded in */
data class Fingertip(val finger: Finger, val place: ViewPoint, val isRaised: Boolean)

/**
 * The five fingertips of one hand.
 *
 * @property number tells hands apart. A hand that comes back gets a new one.
 * @property size length of the palm, from the wrist to the middle finger, relative to the view height
 * @property palm its middle, a little closer to the fingers. A closed fist is around it.
 */
data class HandFingers(
    val number: Int,
    val hand: Hand,
    val size: Float,
    val palm: ViewPoint,
    val tips: List<Fingertip>
)

/** @property timeMillis when the camera frame arrived in which they were seen last */
data class SeenFingers(val hands: List<HandFingers>, val timeMillis: Long)
