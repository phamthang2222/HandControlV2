package com.phamthang.base.presentation.character

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.presentation.feature.ListUiState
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
class CharacterListVM @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ListUiState<CharacterSet>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<CharacterSet>> = _uiState.asStateFlow()

    init {
        characterRepository.library.filterNotNull()
            .onEach { _uiState.value = ListUiState.Ready(it.sets) }
            .launchIn(viewModelScope)
        load()
    }

    fun load() {
        _uiState.update { if (it == ListUiState.Failed) ListUiState.Loading else it }
        viewModelScope.launch {
            characterRepository.refresh().onFailure {
                // Without a connection, the list from last time stays.
                _uiState.update { if (it is ListUiState.Ready) it else ListUiState.Failed }
            }
        }
    }

    /** Both hands show the same characters. */
    fun castOf(setId: String): Map<FingerSlot, FingerCharacter> {
        val set = (uiState.value as? ListUiState.Ready)?.items?.find { it.id == setId } ?: return emptyMap()
        return FingerSlot.all.mapNotNull { slot -> set.fingers[slot.finger]?.let { slot to it } }.toMap()
    }
}
