package com.phamthang.base.presentation.feature

import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.catalog.FileType
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** What became of the effect that was asked for last. */
sealed interface DownloadState {
    data object Idle : DownloadState
    data class Running(val effect: CatalogEffect, val percent: Int) : DownloadState
    data class Ready(val effect: CatalogEffect, val files: Map<FileType, File>) : DownloadState
    data class Failed(val effect: CatalogEffect) : DownloadState
}

/** Gets the files of one effect at a time for a screen. */
class EffectDownloader(private val scope: CoroutineScope, private val catalog: EffectCatalog) {

    private val _state = MutableStateFlow<DownloadState>(DownloadState.Idle)
    val state: StateFlow<DownloadState> = _state.asStateFlow()

    private var job: Job? = null

    /** Takes the place of a download that is still running. */
    fun start(effect: CatalogEffect) {
        job?.cancel()
        _state.value = DownloadState.Idle
        job = scope.launch {
            catalog.download(effect).collect { download ->
                _state.value = when (download) {
                    is Download.Running -> DownloadState.Running(effect, download.percent)
                    is Download.Ready -> DownloadState.Ready(effect, download.files)
                    is Download.Failed -> DownloadState.Failed(effect)
                }
            }
        }
    }

    /** Stops the download, or forgets how the last one ended, so that it is not shown again. */
    fun clear() {
        job?.cancel()
        _state.value = DownloadState.Idle
    }
}

/** The percentage to show on [effect], or null if it is not being downloaded. */
fun DownloadState.percentOf(effect: CatalogEffect): Int? =
    (this as? DownloadState.Running)?.takeIf { it.effect.code == effect.code }?.percent
