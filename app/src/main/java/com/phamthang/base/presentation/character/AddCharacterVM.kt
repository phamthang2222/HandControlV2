package com.phamthang.base.presentation.character

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class AddCharacterVM @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddCharacterUiState())
    val uiState: StateFlow<AddCharacterUiState> = _uiState.asStateFlow()

    init {
        characterRepository.library.filterNotNull()
            .onEach { library -> _uiState.update { it.copy(characters = library.characters) } }
            .launchIn(viewModelScope)
        if (characterRepository.library.value == null) {
            viewModelScope.launch {
                characterRepository.refresh()
                if (characterRepository.library.value == null) _uiState.update { it.copy(hasFailed = true) }
            }
        }
    }

    fun onCategoryClick(category: String?) = _uiState.update { it.copy(category = category) }

    /** Puts the character on the target finger and moves on to the next empty one. */
    fun onCharacterClick(character: FingerCharacter) {
        // The camera needs it soon. If this fails, the camera asks again and tells about it.
        if (uiState.value.target != null) viewModelScope.launch { characterRepository.loadAnimation(character) }
        _uiState.update { state ->
            val target = state.target ?: return@update state
            val placed = state.placed + (target to character)
            state.copy(placed = placed, target = nextEmptyFinger(target, placed.keys))
        }
    }

    /** Makes this finger the target and takes its character off, if it has one. */
    fun onFingerClick(slot: FingerSlot) = _uiState.update { state ->
        state.copy(placed = state.placed - slot, target = slot)
    }

    private fun nextEmptyFinger(from: FingerSlot, taken: Set<FingerSlot>): FingerSlot? {
        val fingers = FingerSlot.all
        val start = fingers.indexOf(from) + 1
        return (fingers.drop(start) + fingers.take(start)).firstOrNull { it !in taken }
    }
}
