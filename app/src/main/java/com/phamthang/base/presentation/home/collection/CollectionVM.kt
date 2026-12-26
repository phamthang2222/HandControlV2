package com.phamthang.base.presentation.home.collection

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.collection.CollectionRepository
import com.phamthang.base.domain.collection.MediaKind
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class CollectionVM @Inject constructor(
    private val collectionRepository: CollectionRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(CollectionUiState())
    val uiState: StateFlow<CollectionUiState> = _uiState.asStateFlow()

    private var loading: Job? = null

    /** Files are added and deleted on other screens, so load them each time the list is shown. */
    fun refresh() {
        loading?.cancel()
        loading = viewModelScope.launch {
            val kind = _uiState.value.kind
            val files = collectionRepository.loadFiles(kind).getOrDefault(emptyList())
            _uiState.update { state ->
                state.copy(
                    files = files,
                    selected = state.selected intersect files.toSet(),
                    isSelecting = state.isSelecting && files.isNotEmpty()
                )
            }
        }
    }

    fun onKindClick(kind: MediaKind) {
        if (kind == _uiState.value.kind) return
        _uiState.value = CollectionUiState(kind = kind)
        refresh()
    }

    fun onSelectClick() = _uiState.update { state ->
        when {
            state.files.isNullOrEmpty() -> state
            !state.isSelecting -> state.copy(isSelecting = true)
            state.isAllSelected -> state.copy(selected = emptySet())
            else -> state.copy(selected = state.files.toSet())
        }
    }

    fun onSelectionClosed() = _uiState.update { it.copy(isSelecting = false, selected = emptySet()) }

    fun onFileToggled(file: File) = _uiState.update { state ->
        state.copy(selected = if (file in state.selected) state.selected - file else state.selected + file)
    }

    fun onDeleteConfirmed() {
        viewModelScope.launch {
            val result = collectionRepository.delete(_uiState.value.selected)
            _uiState.update {
                it.copy(
                    isSelecting = false,
                    selected = emptySet(),
                    hasDeleteFailed = result.isFailure
                )
            }
            refresh()
        }
    }

    fun onDeleteFailureShown() = _uiState.update { it.copy(hasDeleteFailed = false) }
}
