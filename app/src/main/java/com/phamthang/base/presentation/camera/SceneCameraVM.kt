package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import com.phamthang.base.domain.hand.CameraFrame
import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.TrackHandFrameUseCase
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.domain.video.VideoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class SceneCameraUiState(
    /** The id of the chosen template. */
    val templateId: String,
    override val capture: CaptureState = CaptureState()
) : CaptureUiState

@HiltViewModel
class SceneCameraVM @Inject constructor(
    savedState: SavedStateHandle,
    videoStore: VideoStore,
    private val handTracking: TrackHandFrameUseCase
) : CaptureVM(videoStore) {

    private val _uiState = MutableStateFlow(
        SceneCameraUiState(templateId = checkNotNull(savedState[KEY_TEMPLATE]) { "No template was chosen" })
    )
    override val uiState: StateFlow<SceneCameraUiState> = _uiState.asStateFlow()

    /** Separate from [uiState], as it changes with every camera frame. */
    val handFrame: StateFlow<HandFrame?> = handTracking.handFrame

    /** Where the drawing adds its share to the log. */
    val report: TrackingReport get() = handTracking.report

    init {
        handTracking.prepare()
    }

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    companion object {
        const val KEY_TEMPLATE = "template"
    }
}
