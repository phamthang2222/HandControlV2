package com.phamthang.base.engine.render.scene

/**
 * Lowers the resolution of a scene until the phone draws it fast enough.
 *
 * Measuring stalls the GPU for a moment, so it only happens now and then.
 */
class ResolutionGovernor {

    /** 1 is full resolution. */
    var scale = 1f
        private set

    private var frames = 0
    private var fastest = Float.MAX_VALUE
    private var measured = 0

    /** Call it once for every frame. True if this frame has to be measured. */
    fun nextFrame(): Boolean {
        frames++
        return frames > WARM_UP && (measured > 0 || (frames - WARM_UP) % FRAMES_BETWEEN == 1)
    }

    /** @return true if [scale] has changed */
    fun onMeasured(millis: Float): Boolean {
        fastest = minOf(fastest, millis)
        measured++
        if (measured < SAMPLES) return false
        // Other work can hold up single frames. If even the fastest was slow, the scene is to blame.
        val isTooSlow = fastest > BUDGET_MILLIS
        measured = 0
        fastest = Float.MAX_VALUE
        if (!isTooSlow || scale <= MIN_SCALE) return false
        scale = maxOf(scale * STEP, MIN_SCALE)
        frames = 0
        return true
    }

    fun reset() {
        scale = 1f
        frames = 0
        measured = 0
        fastest = Float.MAX_VALUE
    }

    private companion object {
        /** The camera delivers a frame every 33 ms, and the hand detection needs the phone too. */
        const val BUDGET_MILLIS = 14f
        const val WARM_UP = 8
        const val SAMPLES = 3
        const val FRAMES_BETWEEN = 240
        const val STEP = 0.8f
        const val MIN_SCALE = 0.5f
    }
}
