package com.phamthang.base.domain.template

import com.phamthang.base.domain.catalog.Feature

/** The two features that frame an effect with both hands. */
enum class TemplateKind(val feature: Feature) {
    HAND_TRACKING(Feature.HAND_TRACKING),
    REVERSE_EFFECTS(Feature.REVERSE_EFFECTS)
}
