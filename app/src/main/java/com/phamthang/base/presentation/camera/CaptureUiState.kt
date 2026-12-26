package com.phamthang.base.presentation.camera

import com.phamthang.base.domain.sound.Sound

/** What the screens that record with the camera have in common. */
interface CaptureUiState {
    val capture: CaptureState
}

data class CaptureState(
    val mode: CaptureMode = CaptureMode.VIDEO,
    val recording: RecordingState = RecordingState.Idle,
    val isMicrophoneOn: Boolean = true,
    /** The music to record with, or null for none. */
    val sound: Sound? = null
)

enum class CaptureMode { VIDEO, PHOTO }

sealed interface RecordingState {
    data object Idle : RecordingState
    data class Recording(val seconds: Int) : RecordingState

    /** Recording has stopped and the file is still being written. */
    data object Saving : RecordingState
}
