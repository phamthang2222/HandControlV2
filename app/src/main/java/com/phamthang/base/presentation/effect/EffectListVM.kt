package com.phamthang.base.presentation.effect

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phamthang.base.domain.catalog.ControlEffect
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.catalog.controlEffects
import com.phamthang.base.presentation.feature.DownloadState
import com.phamthang.base.presentation.feature.EffectDownloader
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

data class EffectListUiState(
    val list: ListUiState<ControlEffect> = ListUiState.Loading,
    val download: DownloadState = DownloadState.Idle
)

@HiltViewModel
class EffectListVM @Inject constructor(private val catalog: EffectCatalog) : ViewModel() {

    private val downloader = EffectDownloader(viewModelScope, catalog)
    private val _uiState = MutableStateFlow(EffectListUiState())
    val uiState: StateFlow<EffectListUiState> = _uiState.asStateFlow()

    init {
        catalog.effects.filterNotNull()
            .onEach { effects -> _uiState.update { it.copy(list = ListUiState.Ready(effects.controlEffects())) } }
            .launchIn(viewModelScope)
        downloader.state
            .onEach { download -> _uiState.update { it.copy(download = download) } }
            .launchIn(viewModelScope)
        load()
    }

    fun load() {
        _uiState.update { if (it.list == ListUiState.Failed) it.copy(list = ListUiState.Loading) else it }
        viewModelScope.launch {
            catalog.refresh().onFailure {
                // Without a connection, the list from last time stays.
                _uiState.update { if (it.list is ListUiState.Ready) it else it.copy(list = ListUiState.Failed) }
            }
        }
    }

    /** Gets [effect] ready. The state tells when the camera can open with it. */
    fun onEffectClick(effect: ControlEffect) = downloader.start(effect.details)

    fun onDownloadShown() = downloader.clear()
}
