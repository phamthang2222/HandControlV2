package com.phamthang.base.presentation.camera

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.character.CastMember
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.hand.CameraFrame
import com.phamthang.base.domain.hand.SeenFingers
import com.phamthang.base.domain.hand.TrackFingersUseCase
import com.phamthang.base.domain.hand.TrackingReport
import com.phamthang.base.domain.sound.SoundMixer
import com.phamthang.base.domain.video.VideoStore
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CharacterCameraUiState(
    /** The chosen characters that are on the phone. The others join them when they are downloaded. */
    val cast: Map<FingerSlot, CastMember> = emptyMap(),
    val hasFailed: Boolean = false,
    override val capture: CaptureState = CaptureState()
) : CaptureUiState

@HiltViewModel
class CharacterCameraVM @Inject constructor(
    savedState: SavedStateHandle,
    videoStore: VideoStore,
    soundMixer: SoundMixer,
    private val characterRepository: CharacterRepository,
    private val handTracking: TrackFingersUseCase
) : CaptureVM(videoStore, soundMixer) {

    private val chosen: Map<FingerSlot, String> =
        FingerSlot.all.zip(savedState.get<Array<String>>(KEY_CAST).orEmpty()).filter { (_, id) -> id != NOBODY }.toMap()
    private val _uiState = MutableStateFlow(CharacterCameraUiState())
    override val uiState: StateFlow<CharacterCameraUiState> = _uiState.asStateFlow()
    private var loading: Job? = null

    /** Separate from [uiState], as they change with every camera frame. */
    val fingers: StateFlow<SeenFingers> = handTracking.fingers

    /** Where the drawing adds its share to the log. */
    val report: TrackingReport get() = handTracking.report

    init {
        handTracking.prepare()
        loadCast()
    }

    /** Gets the characters that are still missing. */
    fun loadCast() {
        loading?.cancel()
        loading = viewModelScope.launch {
            if (characterRepository.library.value == null) characterRepository.refresh()
            val library = characterRepository.library.value
            if (library == null) {
                _uiState.update { it.copy(hasFailed = true) }
                return@launch
            }
            library.characters.filter { it.id in chosen.values }.forEach { launch { load(it) } }
        }
    }

    private suspend fun load(character: FingerCharacter) {
        characterRepository.loadAnimation(character)
            .onSuccess { file ->
                val places = chosen.filterValues { it == character.id }.mapValues { CastMember(character, file) }
                _uiState.update { it.copy(cast = it.cast + places) }
            }
            .onFailure { _uiState.update { it.copy(hasFailed = true) } }
    }

    fun onFailureShown() = _uiState.update { it.copy(hasFailed = false) }

    override fun updateCapture(change: (CaptureState) -> CaptureState) =
        _uiState.update { it.copy(capture = change(it.capture)) }

    /** Called on the camera's frame thread. */
    fun onCameraFrame(frame: CameraFrame, viewAspect: Float) = handTracking.onFrame(frame, viewAspect)

    override fun onCleared() {
        handTracking.close()
        super.onCleared()
    }

    companion object {
        /** The id of a character for each of [FingerSlot.all]. */
        const val KEY_CAST = "cast"
        private const val NOBODY = ""

        /** What to pass as [KEY_CAST]. */
        fun idsOf(cast: Map<FingerSlot, FingerCharacter>): Array<String> =
            FingerSlot.all.map { cast[it]?.id ?: NOBODY }.toTypedArray()
    }
}
