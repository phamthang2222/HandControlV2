package com.phamthang.base.domain.hand

/** Remembers the last camera frames, so that a detection that took long can catch up through them. */
class RecentFrames {

    private class Moment(val luma: LumaPyramid) {
        var number = -1L
    }

    private val moments = arrayOfNulls<Moment>(SIZE)

    /** The newest frame. It counts from 0, and is -1 before the first one. */
    var number = -1L
        private set

    /** How the frames are turned. */
    var turn = ImageTurn(rotation = 0, isMirrored = false)
        private set

    val newest: LumaPyramid? get() = this[number]

    /** The oldest frame that is still known, or a later one if [wanted] is later. */
    fun nearest(wanted: Long): Long = maxOf(wanted, number - SIZE + 1)

    /** @return false if the frame does not go on from the last one, so that all earlier ones are gone */
    fun add(frame: CameraFrame): Boolean {
        val turn = ImageTurn(frame.rotation, frame.isMirrored)
        val goesOn = turn == this.turn && newest?.fits(frame) != false
        if (!goesOn) clear()
        this.turn = turn
        number++
        val slot = (number % SIZE).toInt()
        val moment = moments[slot]?.takeIf { it.luma.fits(frame) }
            ?: Moment(LumaPyramid(frame.width, frame.height)).also { moments[slot] = it }
        moment.luma.read(frame)
        moment.number = number
        return goesOn
    }

    /** Null if the frame is too old, or from before [clear]. */
    operator fun get(number: Long): LumaPyramid? =
        if (number < 0) null else moments[(number % SIZE).toInt()]?.takeIf { it.number == number }?.luma

    fun clear() = moments.forEach { it?.number = -1 }

    companion object {
        /** 0.8 seconds at 30 a second. */
        const val SIZE = 24
    }
}
