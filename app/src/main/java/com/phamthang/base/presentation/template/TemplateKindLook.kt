package com.phamthang.base.presentation.template

import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.base.domain.template.TemplateKind

@get:StringRes
val TemplateKind.title: Int
    get() = when (this) {
        TemplateKind.HAND_TRACKING -> R.string.hand_tracking
        TemplateKind.REVERSE_EFFECTS -> R.string.reverse_effects
    }
