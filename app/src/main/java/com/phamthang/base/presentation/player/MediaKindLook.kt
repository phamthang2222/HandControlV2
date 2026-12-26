package com.phamthang.base.presentation.player

import com.phamthang.base.domain.collection.MediaKind

val MediaKind.mimeType: String
    get() = when (this) {
        MediaKind.PHOTO -> "image/*"
        MediaKind.VIDEO -> "video/*"
    }
