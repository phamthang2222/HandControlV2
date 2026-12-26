package com.phamthang.base.presentation.character

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.CharacterSet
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
    characterRepository: CharacterRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow<ListUiState<CharacterSet>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<CharacterSet>> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { _uiState.value = characterRepository.loadSets().toListUiState() }
    }
}
