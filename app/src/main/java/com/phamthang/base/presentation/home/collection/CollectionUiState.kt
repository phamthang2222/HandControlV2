package com.phamthang.base.presentation.home.collection

import com.phamthang.base.domain.collection.MediaKind
import java.io.File

data class CollectionUiState(
    val kind: MediaKind = MediaKind.PHOTO,
    /** Null until the files are loaded. */
    val files: List<File>? = null,
    val isSelecting: Boolean = false,
    val selected: Set<File> = emptySet(),
    val hasDeleteFailed: Boolean = false
) {
    val isAllSelected: Boolean get() = !files.isNullOrEmpty() && selected.size == files.size
}
