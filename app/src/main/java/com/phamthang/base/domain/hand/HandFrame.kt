package com.phamthang.base.domain.hand

/** The tips of the index finger and the thumb of one hand. */
data class Fingertips(val index: ViewPoint, val thumb: ViewPoint)

/** The frame that two hands open between their index fingers and thumbs. */
data class HandFrame(val first: Fingertips, val second: Fingertips)
