package com.phamthang.base.engine.camera

import android.graphics.ImageFormat
import android.os.SystemClock
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.otaliastudios.cameraview.CameraException
import com.otaliastudios.cameraview.CameraListener
import com.otaliastudios.cameraview.CameraOptions
import com.otaliastudios.cameraview.CameraView
import com.otaliastudios.cameraview.PictureResult
import com.otaliastudios.cameraview.VideoResult
import com.otaliastudios.cameraview.controls.Audio
import com.otaliastudios.cameraview.controls.Facing
import com.otaliastudios.cameraview.filter.Filter
import com.otaliastudios.cameraview.filter.NoFilter
import com.otaliastudios.cameraview.size.AspectRatio
import com.otaliastudios.cameraview.size.SizeSelectors
import com.phamthang.base.domain.hand.CameraFrame
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import java.io.File
import java.io.IOException

/** [CameraController] on top of natario1's CameraView. */
class CameraViewController(
    private val cameraView: CameraView,
    effectFilter: Filter = NoFilter()
) : CameraController {

    private val _events = MutableSharedFlow<CameraEvent>(extraBufferCapacity = EVENT_BUFFER)
    override val events: SharedFlow<CameraEvent> = _events.asSharedFlow()

    private val reopenPolicy = ReopenPolicy()
    private var owner: LifecycleOwner? = null
    private var photoOutput: File? = null

    private val listener = object : CameraListener() {
        override fun onCameraOpened(options: CameraOptions) {
            _events.tryEmit(CameraEvent.Opened)
        }

        override fun onVideoRecordingStart() {
            _events.tryEmit(CameraEvent.RecordingStarted)
        }

        override fun onVideoTaken(result: VideoResult) {
            _events.tryEmit(CameraEvent.RecordingSaved(result.file))
        }

        override fun onPictureTaken(result: PictureResult) {
            val output = photoOutput ?: return
            photoOutput = null
            result.toFile(output) { file ->
                _events.tryEmit(
                    if (file != null) CameraEvent.PhotoSaved(file)
                    else CameraEvent.Failed(IOException("Cannot write $output"))
                )
            }
        }

        override fun onCameraError(exception: CameraException) {
            // CameraView has closed the camera by now, and would leave the preview black.
            val delay = if (exception.isUnrecoverable) reopenPolicy.onFailure(SystemClock.uptimeMillis()) else null
            if (delay == null) {
                _events.tryEmit(CameraEvent.Failed(exception))
                return
            }
            photoOutput = null
            _events.tryEmit(CameraEvent.Reopening(exception))
            cameraView.postDelayed(::reopen, delay)
        }
    }

    init {
        cameraView.addCameraListener(listener)
        cameraView.filter = effectFilter
        cameraView.setPreviewStreamSize(
            SizeSelectors.or(
                SizeSelectors.and(
                    SizeSelectors.aspectRatio(AspectRatio.of(9, 16), 0f),
                    SizeSelectors.maxWidth(MAX_STREAM_WIDTH),
                    SizeSelectors.biggest()
                ),
                SizeSelectors.and(SizeSelectors.maxWidth(MAX_STREAM_WIDTH), SizeSelectors.biggest()),
                SizeSelectors.biggest()
            )
        )
        // Photos are taken from the preview. The camera reserves memory for full ones all the same,
        // so ask for small ones: cheap phones run short of it.
        cameraView.setPictureSize(
            SizeSelectors.and(SizeSelectors.minWidth(MIN_PICTURE_WIDTH), SizeSelectors.smallest())
        )
    }

    /** If the screen is in the background, CameraView opens the camera when it comes back. */
    private fun reopen() {
        val state = owner?.lifecycle?.currentState ?: return
        if (state.isAtLeast(Lifecycle.State.RESUMED) && !cameraView.isOpened) cameraView.open()
    }

    override fun start(owner: LifecycleOwner, withAudio: Boolean) {
        // CameraView refuses to open when audio is on and the microphone permission is missing.
        setAudio(withAudio)
        this.owner = owner
        cameraView.setLifecycleOwner(owner)
    }

    override fun setFrameListener(listener: (CameraFrame) -> Unit) {
        cameraView.clearFrameProcessors()
        cameraView.addFrameProcessor { frame ->
            if (frame.format == ImageFormat.NV21) {
                listener(
                    CameraFrame(
                        data = frame.getData(),
                        width = frame.size.width,
                        height = frame.size.height,
                        rotation = frame.rotationToView,
                        isMirrored = cameraView.facing == Facing.FRONT
                    )
                )
            }
        }
    }

    override fun switchLens() {
        if (!cameraView.isTakingVideo) cameraView.toggleFacing()
    }

    override fun setAudio(isOn: Boolean) {
        cameraView.audio = if (isOn) Audio.ON else Audio.OFF
    }

    override fun takePhoto(output: File) {
        if (cameraView.isTakingPicture) return
        photoOutput = output
        cameraView.takePictureSnapshot()
    }

    override fun startRecording(output: File) {
        if (!cameraView.isTakingVideo) cameraView.takeVideoSnapshot(output)
    }

    override fun stopRecording() {
        if (cameraView.isTakingVideo) cameraView.stopVideo()
    }

    private companion object {
        const val EVENT_BUFFER = 8
        const val MAX_STREAM_WIDTH = 720
        const val MIN_PICTURE_WIDTH = 480
    }
}
