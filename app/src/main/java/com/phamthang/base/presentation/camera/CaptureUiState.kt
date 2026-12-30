package com.phamthang.base.presentation.camera

import com.phamthang.base.domain.sound.Sound
import java.io.File

/** What the screens that record with the camera have in common. */
interface CaptureUiState {
    val capture: CaptureState
}

data class CaptureState(
    val mode: CaptureMode = CaptureMode.VIDEO,
    val recording: RecordingState = RecordingState.Idle,
    val isMicrophoneOn: Boolean = true,
    /** The music to record with, or null for none. */
    val sound: Sound? = null,
    /** A new photo or video that was not shown yet. */
    val newCapture: File? = null,
    /** The music could not be put into the last video, and the user was not told yet. */
    val hasMixFailed: Boolean = false
)

enum class CaptureMode { VIDEO, PHOTO }

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Recording(val seconds: Int) : RecordingState

    /** Recording has stopped, and the file is still being written or gets its music. */
    data class Saving(
        /** How much of the music is in the video, from 0 to 100, or null while there is nothing to tell. */
        val percent: Int? = null
    ) : RecordingState
}
