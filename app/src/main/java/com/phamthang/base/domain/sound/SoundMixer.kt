package com.phamthang.base.domain.sound

import java.io.File
import kotlinx.coroutines.flow.Flow

/** Puts music into a video. */
interface SoundMixer {

    /**
     * Makes a new video next to [video] that has [sound] from its first to its last moment, over what
     * the microphone recorded. Ends with [Mix.Ready] or [Mix.Failed]. [video] is deleted, unless this fails.
     */
    fun mix(video: File, sound: Sound): Flow<Mix>
}

sealed interface Mix {
    /** @property percent from 0 to 100 */
    data class Running(val percent: Int) : Mix
    data class Ready(val video: File) : Mix
    data class Failed(val cause: Throwable) : Mix
}
