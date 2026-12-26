package com.phamthang.base.domain.hand

/** Runs tasks one after the other, away from the camera and the screen. */
interface BackgroundThread {
    fun run(task: () -> Unit)

    /** Lets the tasks finish that were given so far. */
    fun close()
}
