package com.phamthang.base.presentation.template

import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.presentation.feature.DownloadState

data class TemplatePreviewUiState(
    val templates: List<CatalogEffect> = emptyList(),
    val chosen: CatalogEffect? = null,
    val hasFailed: Boolean = false,
    val download: DownloadState = DownloadState.Idle
)
