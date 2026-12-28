package com.phamthang.base.presentation.camera

import com.phamthang.base.domain.catalog.ControlEffect
import com.phamthang.base.presentation.feature.DownloadState
import java.io.File

data class CameraUiState(
    override val capture: CaptureState = CaptureState(),
    val effects: List<ControlEffect> = emptyList(),
    val shown: ShownEffect? = null,
    /** How far the next effect is, while the last one is still shown. */
    val download: DownloadState = DownloadState.Idle
) : CaptureUiState

/** The effect in the hands. [model] is its file from Blender, if it has one. */
data class ShownEffect(val effect: ControlEffect, val model: File?)
