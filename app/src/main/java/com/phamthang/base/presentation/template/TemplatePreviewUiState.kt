package com.phamthang.base.presentation.template

import com.phamthang.base.domain.template.Template

data class TemplatePreviewUiState(
    val templates: List<Template> = emptyList(),
    val chosen: Template? = null,
    val hasFailed: Boolean = false
)
