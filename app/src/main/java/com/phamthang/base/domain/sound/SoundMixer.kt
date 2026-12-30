package com.phamthang.base.domain.sound

import java.io.File

/** Puts music into a video. */
interface SoundMixer {

    /**
     * Returns a new video next to [video] that has [sound] from its first to its last moment, over what
     * the microphone recorded. [video] is deleted, unless this fails.
     */
    suspend fun mix(video: File, sound: Sound): Result<File>
}
