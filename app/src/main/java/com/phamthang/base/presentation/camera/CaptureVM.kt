package com.phamthang.base.presentation.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.video.VideoStore
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Runs the capture part of a camera screen. The rest of the screen's state is up to the subclass. */
abstract class CaptureVM(private val videoStore: VideoStore) : ViewModel() {

    abstract val uiState: StateFlow<CaptureUiState>

    private var timer: Job? = null
    private var newCapture: File? = null

    protected abstract fun updateCapture(change: (CaptureState) -> CaptureState)

    fun onModeClick(mode: CaptureMode) = updateCapture {
        if (it.recording == RecordingState.Idle) it.copy(mode = mode) else it
    }

    fun onMicrophoneClick() = updateCapture { it.copy(isMicrophoneOn = !it.isMicrophoneOn) }

    fun onMicrophoneRefused() = updateCapture { it.copy(isMicrophoneOn = false) }

    fun onSoundChosen(sound: Sound?) = updateCapture { it.copy(sound = sound) }

    fun newVideoFile(): Result<File> = videoStore.newVideoFile()

    fun newPhotoFile(): Result<File> = videoStore.newPhotoFile()

    fun onRecordingStarted() {
        timer?.cancel()
        timer = viewModelScope.launch {
            var seconds = 0
            while (true) {
                show(RecordingState.Recording(seconds++))
                delay(ONE_SECOND)
            }
        }
    }

    fun onRecordingStopping() {
        timer?.cancel()
        show(RecordingState.Saving)
    }

    fun onRecordingFinished() {
        timer?.cancel()
        show(RecordingState.Idle)
    }

    /** Keeps a new photo or video until the screen can show it. */
    fun onCaptured(file: File) {
        newCapture = file
    }

    /** The photo or video that was not shown yet. The next call returns null. */
    fun takeNewCapture(): File? = newCapture.also { newCapture = null }

    private fun show(recording: RecordingState) = updateCapture { it.copy(recording = recording) }

    private companion object {
        const val ONE_SECOND = 1_000L
    }
}
