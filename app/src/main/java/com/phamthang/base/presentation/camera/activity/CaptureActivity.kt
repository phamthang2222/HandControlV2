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
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.engine.camera.CameraController
import com.phamthang.base.engine.camera.CameraEvent
import com.phamthang.base.presentation.camera.CaptureMode
import com.phamthang.base.presentation.camera.CaptureState
import com.phamthang.base.presentation.camera.CaptureVM
import com.phamthang.base.presentation.camera.RecordingState
import com.phamthang.base.presentation.camera.SoundSheet
import java.io.File
import com.phamthang.base.engine.sound.SoundPlayer

/** A camera screen that records videos and takes photos. Subclasses add what is drawn on top. */
abstract class CaptureActivity<VM : CaptureVM> : BaseActivity<VM, ActivityCameraBinding>() {

    protected lateinit var camera: CameraController
        private set

    private val soundPlayer by lazy { SoundPlayer(this) }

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
        SoundSheet.onChosen(this, ::onSoundChosen)
        // After a rotation, the music is chosen already.
        soundPlayer.load(viewModel.uiState.value.capture.sound)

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

    override fun onPause() {
        soundPlayer.pause()
        super.onPause()
    }

    override fun onDestroy() {
        soundPlayer.release()
        super.onDestroy()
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

    private fun onSoundChosen(sound: Sound?) {
        viewModel.onSoundChosen(sound)
        camera.setAudio(viewModel.uiState.value.capture.isMicrophoneOn)
        soundPlayer.load(sound)
        soundPlayer.playOnce()
    }

    /** Lets the user move to the music, unless the microphone would record it from the speaker. */
    private fun playSoundForRecording() {
        val isMicrophoneOn = viewModel.uiState.value.capture.isMicrophoneOn
        if (!isMicrophoneOn || soundPlayer.isOnHeadphones()) soundPlayer.playForRecording()
    }

    private fun onRecordClick() {
        soundPlayer.pause()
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

            is RecordingState.Saving -> Unit
        }
    }

    private fun onCameraEvent(event: CameraEvent) {
        when (event) {
            CameraEvent.Opened -> Unit
            CameraEvent.RecordingStarted -> {
                viewModel.onRecordingStarted()
                playSoundForRecording()
            }

            is CameraEvent.RecordingSaved -> {
                soundPlayer.pause()
                viewModel.onRecordingSaved(event.file)
            }

            is CameraEvent.PhotoSaved -> viewModel.onPhotoSaved(event.file)
            is CameraEvent.Reopening -> {
                Log.w(TAG, "Camera failure, opening it again", event.cause)
                soundPlayer.pause()
                viewModel.onRecordingFinished()
            }

            is CameraEvent.Failed -> {
                soundPlayer.pause()
                viewModel.onRecordingFinished()
                showFailure(event.cause)
            }
        }
    }

    private fun showNewCapture() {
        // Otherwise it is shown when the user comes back.
        if (!lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) return
        val file = viewModel.uiState.value.capture.newCapture ?: return
        viewModel.onNewCaptureShown()
        startActivity(CaptureResultActivity.newIntent(this, file))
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
        btnRecord.isEnabled = capture.recording !is RecordingState.Saving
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

        renderSaving(capture.recording as? RecordingState.Saving)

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

        if (capture.hasMixFailed) {
            viewModel.onMixFailureShown()
            toast(R.string.music_not_added)
        }
        if (capture.newCapture != null) showNewCapture()
    }

    private fun renderSaving(saving: RecordingState.Saving?) = with(binding) {
        llSaving.isVisible = saving != null
        val percent = saving?.percent
        if (percent != null) {
            progressSaving.setProgressCompat(percent, true)
            tvSaving.text = getString(R.string.adding_music, percent)
        } else {
            // It can only go back to turning while it is hidden.
            if (saving == null) progressSaving.isIndeterminate = true
            tvSaving.setText(R.string.saving_video)
        }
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
