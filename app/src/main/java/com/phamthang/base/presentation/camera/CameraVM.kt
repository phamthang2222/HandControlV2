package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.CameraFrame
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.TrackHandsUseCase
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.domain.video.VideoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CameraVM @Inject constructor(
    private val savedState: SavedStateHandle,
    videoStore: VideoStore,
    private val effectRepository: EffectRepository,
    private val handTracking: TrackHandsUseCase
) : CaptureVM(videoStore) {

    private val _uiState = MutableStateFlow(CameraUiState())
    override val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    /** The hands in the newest camera frame. Separate from [uiState], as they change every frame. */
    val hands: StateFlow<List<HandPose?>> = handTracking.hands

    val report: TrackingReport get() = handTracking.report

    init {
        handTracking.prepare()
        val asked = savedState.get<String>(KEY_EFFECT)?.let(Effect::valueOf)
        if (asked != null) {
            onEffectClick(asked)
        } else {
            viewModelScope.launch {
                effectRepository.loadChosen().onSuccess { effect ->
                    if (effect != null) _uiState.update { it.copy(chosenEffect = effect) }
                }
            }
        }
    }

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    fun onEffectClick(effect: Effect) {
        savedState[KEY_EFFECT] = effect.name
        _uiState.update { it.copy(chosenEffect = effect) }
        // If this fails, the choice still holds until the screen is closed.
        viewModelScope.launch { effectRepository.saveChosen(effect) }
    }

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    companion object {
        /** The name of the [Effect] to start with. Without it, the last choice comes back. */
        const val KEY_EFFECT = "effect"
    }
}
