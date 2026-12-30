package com.phamthang.base.engine.render.character

import com.phamthang.base.domain.character.Finger

/** What the fingers of a hand are doing, as far as [HandShow] cares. */
internal class HandState(val x: Float, val y: Float, val size: Float, val raised: Int)

/**
 * Runs the effect of one hand: it starts when the hand closes to a fist, and ends when it opens.
 *
 * @param choose the effect for the next fist
 */
internal class HandShow(private val choose: () -> HandEffect) {

    var effect: HandEffect? = null
        private set
    var isClosed = false
        private set
    private var seconds = 0f
    private var heldSeconds = 0f
    private var halfOpenSeconds = 0f

    /** Goes down to 0 when the hand is out of sight. */
    var opacity = 1f
        private set
    private var last = HandState(0f, 0f, 0f, 0)

    /** By the finger that they stand on. */
    private var performers = emptyMap<Finger, Performer>()

    val isOver: Boolean get() = effect == null || opacity == 0f

    fun performer(finger: Finger): Performer? = performers[finger]

    /**
     * Goes on by [step] seconds.
     *
     * @param hand null while it is out of sight
     * @param cast the colors of the fingers that have a character, and where the characters are
     * @param tipOf where a finger is
     */
    fun update(hand: HandState?, step: Float, cast: () -> Map<Finger, Pair<FloatArray, Pose>>, tipOf: (Finger) -> Pose) {
        opacity = (opacity + if (hand == null) -step / FADE_SECONDS else step / FADE_SECONDS).coerceIn(0f, 1f)
        if (hand != null) last = hand
        if (opacity == 0f) stop()
        seconds += step
        if (effect != null && isClosed) heldSeconds = seconds
        if (hand != null) react(hand, step, cast)
        val effect = effect ?: return
        if (!isClosed && seconds >= effect.openSeconds) {
            stop()
            return
        }
        for ((finger, performer) in performers) {
            val tip = tipOf(finger)
            performer.tipX = tip.x
            performer.tipY = tip.y
        }
        val scene = scene()
        scene.performers.forEachIndexed { index, performer ->
            performer.pose =
                if (isClosed) effect.closedPose(scene, performer, index) else effect.openPose(scene, performer, index)
        }
    }

    private fun react(hand: HandState, step: Float, cast: () -> Map<Finger, Pair<FloatArray, Pose>>) {
        if (!isClosed) {
            if (hand.raised > 0) return
            val characters = cast()
            if (characters.isEmpty()) return
            performers = characters.mapValues { (_, one) -> Performer(one.first).also { it.pose = one.second } }
            effect = choose()
            heldSeconds = 0f
            begin(isClosed = true)
            return
        }
        // One finger alone is often a mistake of the detection, so that has to last a while.
        halfOpenSeconds = if (hand.raised in 1 until OPEN_FINGERS) halfOpenSeconds + step else 0f
        if (hand.raised >= OPEN_FINGERS || halfOpenSeconds > HALF_OPEN_SECONDS) begin(isClosed = false)
    }

    private fun begin(isClosed: Boolean) {
        this.isClosed = isClosed
        seconds = 0f
        halfOpenSeconds = 0f
        for (performer in performers.values) {
            performer.start = with(performer.pose) { Pose(x - last.x, y - last.y, scale, opacity, turn) }
        }
    }

    private fun stop() {
        effect = null
        isClosed = false
        performers = emptyMap()
    }

    private fun scene() = HandScene(last.x, last.y, last.size, seconds, heldSeconds, performers.values.toList())

    fun drawBehind(out: PictureBuilder) {
        effect?.drawBehind(scene(), isClosed, out)
    }

    fun drawInFront(out: PictureBuilder) {
        effect?.drawInFront(scene(), isClosed, out)
    }

    private companion object {
        const val OPEN_FINGERS = 3
        const val HALF_OPEN_SECONDS = 0.5f
        const val FADE_SECONDS = 0.25f
    }
}
