package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.hand.CameraFrame
import com.phamthang.base.domain.hand.HandFrame
import com.phamthang.base.domain.hand.TrackHandFrameUseCase
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.sound.SoundMixer
import com.phamthang.base.domain.video.VideoStore
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.EffectDownloader
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SceneCameraUiState(
    /** The chosen template with its files. They are on the phone already, so it is ready almost at once. */
    val template: DownloadState = DownloadState.Idle,
    override val capture: CaptureState = CaptureState()
) : CaptureUiState

@HiltViewModel
class SceneCameraVM @Inject constructor(
    savedState: SavedStateHandle,
    videoStore: VideoStore,
    soundMixer: SoundMixer,
    private val catalog: EffectCatalog,
    private val handTracking: TrackHandFrameUseCase
) : CaptureVM(videoStore, soundMixer) {

    private val kind = TemplateKind.valueOf(checkNotNull(savedState[KEY_KIND]))
    private val code: String = checkNotNull(savedState[KEY_TEMPLATE]) { "No template was chosen" }
    private val downloader = EffectDownloader(viewModelScope, catalog)
    private val _uiState = MutableStateFlow(SceneCameraUiState())
    override val uiState: StateFlow<SceneCameraUiState> = _uiState.asStateFlow()

    /** Separate from [uiState], as it changes with every camera frame. */
    val handFrame: StateFlow<HandFrame?> = handTracking.handFrame

    /** Where the drawing adds its share to the log. */
    val report: TrackingReport get() = handTracking.report

    init {
        handTracking.prepare()
        downloader.state
            .onEach { template -> _uiState.update { it.copy(template = template) } }
            .launchIn(viewModelScope)
        prepareTemplate()
    }

    /** Also downloads the files again, in case Android has deleted them. */
    fun prepareTemplate() {
        // The list is gone if Android has restarted the app.
        if (catalog.effects.value == null) viewModelScope.launch { catalog.refresh() }
        viewModelScope.launch {
            catalog.effects.filterNotNull().first()
                .find { it.feature == kind.feature && it.code == code }
                ?.let(downloader::start)
        }
    }

    fun onDownloadShown() = downloader.clear()

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    companion object {
        /** The name of a [TemplateKind]. */
        const val KEY_KIND = "kind"

        /** The code of the template. */
        const val KEY_TEMPLATE = "template"
    }
}
