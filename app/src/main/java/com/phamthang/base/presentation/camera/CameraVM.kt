package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.catalog.ControlEffect
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.catalog.FileType
import com.phamthang.base.domain.catalog.controlEffects
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.CameraFrame
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.TrackHandsUseCase
import com.phamthang.base.domain.hand.TrackingReport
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

@HiltViewModel
class CameraVM @Inject constructor(
    private val savedState: SavedStateHandle,
    videoStore: VideoStore,
    soundMixer: SoundMixer,
    private val effectRepository: EffectRepository,
    private val catalog: EffectCatalog,
    private val handTracking: TrackHandsUseCase
) : CaptureVM(videoStore, soundMixer) {

    private val downloader = EffectDownloader(viewModelScope, catalog)
    private val _uiState = MutableStateFlow(CameraUiState())
    override val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    /** The hands in the newest camera frame. Separate from [uiState], as they change every frame. */
    val hands: StateFlow<List<HandPose?>> = handTracking.hands

    val report: TrackingReport get() = handTracking.report

    init {
        handTracking.prepare()
        catalog.effects.filterNotNull()
            .onEach { effects -> _uiState.update { it.copy(effects = effects.controlEffects()) } }
            .launchIn(viewModelScope)
        downloader.state.onEach(::onDownload).launchIn(viewModelScope)
        // The list is gone if Android has restarted the app.
        if (catalog.effects.value == null) viewModelScope.launch { catalog.refresh() }
        viewModelScope.launch { startEffect() }
    }

    private suspend fun startEffect() {
        val wanted = savedState.get<String>(KEY_EFFECT)?.let(Effect::valueOf) ?: effectRepository.loadChosen().getOrNull()
        val effects = catalog.effects.filterNotNull().first().controlEffects()
        val effect = effects.find { it.motion == wanted } ?: effects.firstOrNull()
        if (effect != null) onEffectClick(effect)
    }

    private fun onDownload(download: DownloadState) {
        val ready = download as? DownloadState.Ready
        val effect = ready?.let { _uiState.value.effects.find { effect -> effect.details.code == it.effect.code } }
        if (ready == null || effect == null) {
            _uiState.update { it.copy(download = download) }
            return
        }
        _uiState.update {
            it.copy(shown = ShownEffect(effect, ready.files[FileType.MODEL]), download = DownloadState.Idle)
        }
        // If this fails, the choice still holds until the screen is closed.
        viewModelScope.launch { effectRepository.saveChosen(effect.motion) }
    }

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    /** The last effect stays until this one is on the phone. */
    fun onEffectClick(effect: ControlEffect) {
        savedState[KEY_EFFECT] = effect.motion.name
        downloader.start(effect.details)
    }

    fun onDownloadFailureShown() = downloader.clear()

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    companion object {
        /** The name of the [Effect] to start with. Without it, the last choice comes back. */
        const val KEY_EFFECT = "effect"
    }
}
