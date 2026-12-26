package com.phamthang.base.presentation.camera

import com.phamthang.base.domain.video.VideoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class PlainCameraUiState(
    override val capture: CaptureState = CaptureState()
) : CaptureUiState

@HiltViewModel
class PlainCameraVM @Inject constructor(videoStore: VideoStore) : CaptureVM(videoStore) {

    private val _uiState = MutableStateFlow(PlainCameraUiState())
    override val uiState: StateFlow<PlainCameraUiState> = _uiState.asStateFlow()

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }
}
