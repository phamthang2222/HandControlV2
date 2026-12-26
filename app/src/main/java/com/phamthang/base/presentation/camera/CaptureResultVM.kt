package com.phamthang.base.presentation.camera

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

data class CaptureResultUiState(
    val isSaving: Boolean = false,
    /** True, false when saving failed, or null when it was not tried yet. */
    val isSaved: Boolean? = null
)

@HiltViewModel
class CaptureResultVM @Inject constructor(
    private val collectionRepository: CollectionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CaptureResultUiState())
    val uiState: StateFlow<CaptureResultUiState> = _uiState.asStateFlow()

    fun onSaveClick(capture: File) {
        if (_uiState.value.isSaving || _uiState.value.isSaved == true) return
        _uiState.value = CaptureResultUiState(isSaving = true)
        viewModelScope.launch {
            val result = collectionRepository.save(capture)
            _uiState.value = CaptureResultUiState(isSaved = result.isSuccess)
        }
    }
}
