package com.phamthang.base.presentation.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.collection.CollectionRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [isDeleted] is null until the file is deleted or could not be deleted. */
data class PlayerUiState(val isDeleted: Boolean? = null)

@HiltViewModel
class PlayerVM @Inject constructor(
    private val collectionRepository: CollectionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    fun onDeleteConfirmed(file: File) {
        _uiState.value = PlayerUiState()
        viewModelScope.launch {
            val result = collectionRepository.delete(listOf(file))
            _uiState.value = PlayerUiState(isDeleted = result.isSuccess)
        }
    }
}
