package com.phamthang.base.presentation.home

import androidx.annotation.IdRes
import androidx.lifecycle.ViewModel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

@HiltViewModel
class HomeVM @Inject constructor() : ViewModel() {

    private val _uiState = MutableStateFlow(HomeUiState())
    val uiState: StateFlow<HomeUiState> = _uiState.asStateFlow()

    fun setNavigation(@IdRes destinationId: Int) {
        _uiState.update { state ->
            if (state.selectedDestinationId == destinationId) state
            else state.copy(selectedDestinationId = destinationId)
        }
    }

    fun setNavigationVisible(isVisible: Boolean) =
        _uiState.update { it.copy(isNavigationVisible = isVisible) }
}
