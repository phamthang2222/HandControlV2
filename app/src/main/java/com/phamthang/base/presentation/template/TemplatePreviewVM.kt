package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.feature.EffectDownloader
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
class TemplatePreviewVM @Inject constructor(
    private val savedState: SavedStateHandle,
    catalog: EffectCatalog
) : ViewModel() {

    private val kind = TemplateKind.valueOf(checkNotNull(savedState[KEY_KIND]))
    private val downloader = EffectDownloader(viewModelScope, catalog)
    private val _uiState = MutableStateFlow(TemplatePreviewUiState())
    val uiState: StateFlow<TemplatePreviewUiState> = _uiState.asStateFlow()

    init {
        catalog.effects.filterNotNull().onEach(::show).launchIn(viewModelScope)
        downloader.state
            .onEach { download -> _uiState.update { it.copy(download = download) } }
            .launchIn(viewModelScope)
        // The list screen has loaded them, unless Android has restarted the app since.
        if (catalog.effects.value == null) {
            viewModelScope.launch {
                catalog.refresh().onFailure {
                    _uiState.update { it.copy(hasFailed = it.templates.isEmpty()) }
                }
            }
        }
    }

    private fun show(effects: List<CatalogEffect>) {
        val templates = effects.filter { it.feature == kind.feature }
        val code = savedState.get<String>(KEY_TEMPLATE)
        val chosen = templates.find { it.code == code } ?: templates.firstOrNull()
        _uiState.update { it.copy(templates = templates, chosen = chosen) }
    }

    fun onTemplateClick(template: CatalogEffect) {
        savedState[KEY_TEMPLATE] = template.code
        downloader.clear()
        _uiState.update { it.copy(chosen = template) }
    }

    /** Gets the chosen template ready. The state tells when the camera can open with it. */
    fun onTryClick() {
        _uiState.value.chosen?.let(downloader::start)
    }

    fun onDownloadShown() = downloader.clear()

    companion object {
        /** The name of a [TemplateKind]. */
        const val KEY_KIND = "kind"

        /** The code of the template to show first. */
        const val KEY_TEMPLATE = "template"
    }
}
