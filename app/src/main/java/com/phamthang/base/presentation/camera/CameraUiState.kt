package com.phamthang.base.presentation.camera

import com.phamthang.base.domain.effect.Effect

data class CameraUiState(
    override val capture: CaptureState = CaptureState(),
    val effects: List<Effect> = Effect.entries,
    val chosenEffect: Effect = effects.first()
) : CaptureUiState
