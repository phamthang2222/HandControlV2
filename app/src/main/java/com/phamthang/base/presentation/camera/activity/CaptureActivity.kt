package com.phamthang.base.presentation.camera.activity

import android.Manifest
import android.util.Log
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.lifecycle.Lifecycle
import com.phamthang.base.R
import com.phamthang.base.core.base.BaseActivity
import com.phamthang.base.core.extension.collectLifecycleFlow
import com.phamthang.base.core.extension.tap
import com.phamthang.base.core.extension.visibleOrGone
import com.phamthang.base.core.util.PermissionManager
import com.phamthang.base.databinding.ActivityCameraBinding
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraEvent
import com.phamthang.base.presentation.camera.CaptureMode
import com.phamthang.base.presentation.camera.CaptureState
import com.phamthang.base.presentation.camera.CaptureVM
import com.phamthang.base.presentation.camera.RecordingState
import com.phamthang.base.presentation.camera.SoundSheet
import java.io.File

/** A camera screen that records videos and takes photos. Subclasses add what is drawn on top. */
abstract class CaptureActivity<VM : CaptureVM> : BaseActivity<VM, ActivityCameraBinding>() {

    protected lateinit var camera: CameraController
        private set

    private val permissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {
            startCamera()
        }

    protected abstract fun createCamera(): CameraController

    override fun inflateBinding(): ActivityCameraBinding =
        ActivityCameraBinding.inflate(layoutInflater)

    override fun initView() {
        camera = createCamera()
        with(binding) {
            btnRecord.tap { onRecordClick() }
            btnSwitchCamera.tap { camera.switchLens() }
            btnMicrophone.tap { onMicrophoneClick() }
            btnSound.tap {
                SoundSheet.newInstance(viewModel.uiState.value.capture.sound?.id)
                    .safeShow(supportFragmentManager)
            }
            tvVideo.tap { viewModel.onModeClick(CaptureMode.VIDEO) }
            tvPhoto.tap { viewModel.onModeClick(CaptureMode.PHOTO) }
        }
        SoundSheet.onChosen(this, viewModel::onSoundChosen)

        val required = arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
        if (required.all { PermissionManager.hasPermission(it, this) }) {
            startCamera()
        } else {
            permissionLauncher.launch(required)
        }
    }

    override fun bindViewModel() {
        // CREATED, so a recording that ends because the app went to the background is not missed.
        collectLifecycleFlow(camera.events, Lifecycle.State.CREATED, ::onCameraEvent)
    }

    override fun onResume() {
        super.onResume()
        showNewCapture()
    }

    /** The camera works offline, so losing the connection must not cover it. */
    override fun onNetworkChanged(isConnected: Boolean) = Unit

    private fun startCamera() {
        if (!PermissionManager.hasPermission(Manifest.permission.CAMERA, this)) {
            toast(R.string.camera_permission_needed)
            finish()
            return
        }
        if (!hasMicrophone()) {
            viewModel.onMicrophoneRefused()
            toast(R.string.recording_without_sound)
        }
        camera.start(this, withAudio = viewModel.uiState.value.capture.isMicrophoneOn)
    }

    private fun hasMicrophone(): Boolean =
        PermissionManager.hasPermission(Manifest.permission.RECORD_AUDIO, this)

    private fun onMicrophoneClick() {
        if (!hasMicrophone()) {
            toast(R.string.recording_without_sound)
            return
        }
        viewModel.onMicrophoneClick()
        camera.setAudio(viewModel.uiState.value.capture.isMicrophoneOn)
    }

    private fun onRecordClick() {
        val capture = viewModel.uiState.value.capture
        when (capture.recording) {
            RecordingState.Idle -> when (capture.mode) {
                CaptureMode.VIDEO -> viewModel.newVideoFile().onSuccess(camera::startRecording)
                CaptureMode.PHOTO -> viewModel.newPhotoFile().onSuccess(camera::takePhoto)
            }.onFailure(::showFailure)

            is RecordingState.Recording -> {
                viewModel.onRecordingStopping()
                camera.stopRecording()
            }

            RecordingState.Saving -> Unit
        }
    }

    private fun onCameraEvent(event: CameraEvent) {
        when (event) {
            CameraEvent.Opened -> Unit
            CameraEvent.RecordingStarted -> viewModel.onRecordingStarted()
            is CameraEvent.RecordingSaved -> {
                viewModel.onRecordingFinished()
                onCaptured(event.file)
            }

            is CameraEvent.PhotoSaved -> onCaptured(event.file)
            is CameraEvent.Reopening -> {
                Log.w(TAG, "Camera failure, opening it again", event.cause)
                viewModel.onRecordingFinished()
            }

            is CameraEvent.Failed -> {
                viewModel.onRecordingFinished()
                showFailure(event.cause)
            }
        }
    }

    private fun onCaptured(file: File) {
        viewModel.onCaptured(file)
        // Otherwise it is shown when the user comes back.
        if (lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) showNewCapture()
    }

    private fun showNewCapture() {
        viewModel.takeNewCapture()?.let { startActivity(CaptureResultActivity.newIntent(this, it)) }
    }

    /** Call it with every new state of the screen. */
    protected fun renderCapture(capture: CaptureState) = with(binding) {
        val recording = capture.recording as? RecordingState.Recording
        val isIdle = capture.recording == RecordingState.Idle
        val isVideo = capture.mode == CaptureMode.VIDEO

        tvRecordingTime.visibleOrGone(recording != null)
        recording?.let {
            tvRecordingTime.text = getString(R.string.recording_time, it.seconds / 60, it.seconds % 60)
        }
        btnRecord.isEnabled = capture.recording != RecordingState.Saving
        btnRecord.setImageResource(
            if (recording != null) R.drawable.ic_record_stop else R.drawable.ic_record_start
        )
        btnRecord.contentDescription = getString(
            when {
                recording != null -> R.string.stop_recording
                isVideo -> R.string.start_recording
                else -> R.string.take_photo
            }
        )

        // While recording, only the time and the record button are left.
        toolbar.isVisible = isIdle
        llMode.isVisible = isIdle
        btnThumbnail.isInvisible = !isIdle
        btnSide.isInvisible = !isIdle

        tvVideo.isSelected = isVideo
        tvPhoto.isSelected = !isVideo
        btnSound.isVisible = isVideo
        btnMicrophone.isVisible = isVideo
        btnMicrophone.setImageResource(
            if (capture.isMicrophoneOn) R.drawable.ic_mic else R.drawable.ic_mic_off
        )
        btnMicrophone.contentDescription = getString(
            if (capture.isMicrophoneOn) R.string.turn_microphone_off else R.string.turn_microphone_on
        )
        val sound = capture.sound?.name ?: getString(R.string.add_sound)
        if (tvSound.text.toString() != sound) tvSound.text = sound
    }

    private fun showFailure(cause: Throwable) {
        Log.e(TAG, "Camera failure", cause)
        toast(R.string.camera_failed)
    }

    private fun toast(message: Int) = Toast.makeText(this, message, Toast.LENGTH_LONG).show()

    private companion object {
        const val TAG = "CaptureActivity"
    }
}
