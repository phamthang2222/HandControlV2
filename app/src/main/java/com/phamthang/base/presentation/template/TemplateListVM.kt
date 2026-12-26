package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.template.Template
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.template.TemplateRepository
import com.phamthang.base.presentation.feature.ListUiState
import com.phamthang.base.presentation.feature.toListUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

@HiltViewModel
class TemplateListVM @Inject constructor(
    savedState: SavedStateHandle,
    templateRepository: TemplateRepository
) : ViewModel() {

    val kind: TemplateKind = TemplateKind.valueOf(checkNotNull(savedState[KEY_KIND]))

    private val _uiState = MutableStateFlow<ListUiState<Template>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<Template>> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            _uiState.value = templateRepository.loadTemplates(kind).toListUiState()
        }
    }

    companion object {
        /** The name of a [TemplateKind]. */
        const val KEY_KIND = "kind"
    }
}
