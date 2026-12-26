package com.phamthang.base.engine.camera

import androidx.lifecycle.LifecycleOwner
import com.phamthang.base.domain.hand.CameraFrame
import kotlinx.coroutines.flow.SharedFlow
import java.io.File

/**
 * What the app needs from a camera. Screens talk to this interface only, so the camera library
 * behind it can be replaced without touching them.
 */
interface CameraController {

    val events: SharedFlow<CameraEvent>

    /** Opens and closes the camera with [owner]. Call it once the camera permission is granted. */
    fun start(owner: LifecycleOwner, withAudio: Boolean)

    /** Receives camera frames on a background thread. Frames are dropped while [listener] runs. */
    fun setFrameListener(listener: (CameraFrame) -> Unit)

    fun switchLens()

    /** Records with or without sound from now on. Needs the microphone permission to be on. */
    fun setAudio(isOn: Boolean)

    /** Takes a photo of the preview together with the effect drawn on top of it. */
    fun takePhoto(output: File)

    /** Records the preview together with the effect drawn on top of it. */
    fun startRecording(output: File)

    fun stopRecording()
}

sealed interface CameraEvent {
    data object Opened : CameraEvent
    data object RecordingStarted : CameraEvent
    data class RecordingSaved(val file: File) : CameraEvent
    data class PhotoSaved(val file: File) : CameraEvent

    /** The camera broke down and is about to be opened again. A running recording has ended. */
    data class Reopening(val cause: Throwable) : CameraEvent

    data class Failed(val cause: Throwable) : CameraEvent
}
