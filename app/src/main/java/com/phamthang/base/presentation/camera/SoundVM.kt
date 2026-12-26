package com.phamthang.base.presentation.camera

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.sound.SoundRepository
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.toListUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class SoundVM @Inject constructor(soundRepository: SoundRepository) : ViewModel() {

    private val _uiState = MutableStateFlow<ListUiState<Sound>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<Sound>> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { _uiState.value = soundRepository.loadSounds().toListUiState() }
    }
}
