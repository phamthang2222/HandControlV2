package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.template.Template
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.domain.template.TemplateRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@HiltViewModel
class TemplatePreviewVM @Inject constructor(
    private val savedState: SavedStateHandle,
    templateRepository: TemplateRepository
) : ViewModel() {

    private val _uiState = MutableStateFlow(TemplatePreviewUiState())
    val uiState: StateFlow<TemplatePreviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val kind = TemplateKind.valueOf(checkNotNull(savedState[KEY_KIND]))
            templateRepository.loadTemplates(kind)
                .onSuccess { templates ->
                    val id = savedState.get<String>(KEY_TEMPLATE)
                    val chosen = templates.find { it.id == id } ?: templates.firstOrNull()
                    _uiState.update { it.copy(templates = templates, chosen = chosen) }
                }
                .onFailure { _uiState.update { it.copy(hasFailed = true) } }
        }
    }

    fun onTemplateClick(template: Template) {
        savedState[KEY_TEMPLATE] = template.id
        _uiState.update { it.copy(chosen = template) }
    }

    companion object {
        /** The name of a [TemplateKind]. */
        const val KEY_KIND = "kind"

        /** The id of the template to show first. */
        const val KEY_TEMPLATE = "template"
    }
}
