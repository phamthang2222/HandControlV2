package com.phamthang.base.presentation.template

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.presentation.feature.ListUiState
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
class TemplateListVM @Inject constructor(
    savedState: SavedStateHandle,
    private val catalog: EffectCatalog
) : ViewModel() {

    val kind: TemplateKind = TemplateKind.valueOf(checkNotNull(savedState[KEY_KIND]))

    private val _uiState = MutableStateFlow<ListUiState<CatalogEffect>>(ListUiState.Loading)
    val uiState: StateFlow<ListUiState<CatalogEffect>> = _uiState.asStateFlow()

    init {
        catalog.effects.filterNotNull()
            .onEach { effects -> _uiState.value = ListUiState.Ready(effects.filter { it.feature == kind.feature }) }
            .launchIn(viewModelScope)
        load()
    }

    fun load() {
        _uiState.update { if (it == ListUiState.Failed) ListUiState.Loading else it }
        viewModelScope.launch {
            catalog.refresh().onFailure {
                // Without a connection, the list from last time stays.
                _uiState.update { if (it is ListUiState.Ready) it else ListUiState.Failed }
            }
        }
    }

    companion object {
        /** The name of a [TemplateKind]. */
        const val KEY_KIND = "kind"
    }
}
