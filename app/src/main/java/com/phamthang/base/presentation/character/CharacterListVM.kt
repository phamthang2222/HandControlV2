package com.phamthang.base.presentation.character

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.toListUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class CharacterListVM @Inject constructor(
    private val characterRepository: CharacterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ListUiState<CharacterSet>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<CharacterSet>> = _uiState.asStateFlow()

    init {
        load()
    }

    fun load() {
        _uiState.value = ListUiState.Loading
        viewModelScope.launch { _uiState.value = characterRepository.loadSets().toListUiState() }
    }

    /** Both hands show the same characters. */
    fun castOf(setId: String): Map<FingerSlot, FingerCharacter> {
        val set = (uiState.value as? ListUiState.Ready)?.items?.find { it.id == setId } ?: return emptyMap()
        return FingerSlot.all.mapNotNull { slot -> set.fingers[slot.finger]?.let { slot to it } }.toMap()
    }
}
