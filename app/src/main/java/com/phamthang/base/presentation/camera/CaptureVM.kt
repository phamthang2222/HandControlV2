package com.phamthang.base.presentation.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.sound.Mix
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.sound.SoundMixer
import com.phamthang.base.domain.video.VideoStore
import java.io.File
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Runs the capture part of a camera screen. The rest of the screen's state is up to the subclass. */
abstract class CaptureVM(
    private val videoStore: VideoStore,
    private val soundMixer: SoundMixer
) : ViewModel() {

    abstract val uiState: StateFlow<CaptureUiState>

    private var timer: Job? = null

    /** Whether the microphone was on before a sound was chosen, to turn it on again without one. */
    private var wasMicrophoneOn = false

    protected abstract fun updateCapture(change: (CaptureState) -> CaptureState)

    fun onModeClick(mode: CaptureMode) = updateCapture {
        if (it.recording == RecordingState.Idle) it.copy(mode = mode) else it
    }

    fun onMicrophoneClick() = updateCapture { it.copy(isMicrophoneOn = !it.isMicrophoneOn) }

    fun onMicrophoneRefused() = updateCapture { it.copy(isMicrophoneOn = false) }

    /** Music turns the microphone off, like in other camera apps. It can be turned on again. */
    fun onSoundChosen(sound: Sound?) {
        val capture = uiState.value.capture
        if (capture.sound == null && sound != null) wasMicrophoneOn = capture.isMicrophoneOn
        val isMicrophoneOn = when {
            capture.sound == null && sound != null -> false
            capture.sound != null && sound == null -> capture.isMicrophoneOn || wasMicrophoneOn
            else -> capture.isMicrophoneOn
        }
        updateCapture { it.copy(sound = sound, isMicrophoneOn = isMicrophoneOn) }
    }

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
        show(RecordingState.Saving())
    }

    fun onRecordingFinished() {
        timer?.cancel()
        show(RecordingState.Idle)
    }

    /** Puts the chosen music into a new video. Without the music, the video is still worth keeping. */
    fun onRecordingSaved(video: File) {
        onRecordingStopping()
        val sound = uiState.value.capture.sound
        if (sound == null) {
            onVideoReady(video)
            return
        }
        viewModelScope.launch {
            soundMixer.mix(video, sound).collect { mix ->
                when (mix) {
                    is Mix.Running -> show(RecordingState.Saving(mix.percent))
                    is Mix.Ready -> onVideoReady(mix.video)
                    is Mix.Failed -> onVideoReady(video, hasMixFailed = true)
                }
            }
        }
    }

    private fun onVideoReady(video: File, hasMixFailed: Boolean = false) = updateCapture {
        it.copy(recording = RecordingState.Idle, newCapture = video, hasMixFailed = hasMixFailed)
    }

    fun onPhotoSaved(photo: File) = updateCapture { it.copy(newCapture = photo) }

    fun onNewCaptureShown() = updateCapture { it.copy(newCapture = null) }

    fun onMixFailureShown() = updateCapture { it.copy(hasMixFailed = false) }

    private fun show(recording: RecordingState) = updateCapture { it.copy(recording = recording) }

    private companion object {
        const val ONE_SECOND = 1_000L
    }
}
