package com.phamthang.base.domain.catalog

import java.io.File
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/** The effects on the server. What was loaded once stays on the phone and works offline. */
interface EffectCatalog {

    /** The effects of all features in the order of the lists, or null until they are loaded for the first time. */
    val effects: StateFlow<List<CatalogEffect>?>

    /** Shows the list that is on the phone at once, if there is one, and then gets the newest from the server. */
    suspend fun refresh(): Result<Unit>

    /** Downloads the files of [effect] that are not on the phone yet. Ends with [Download.Ready] or [Download.Failed]. */
    fun download(effect: CatalogEffect): Flow<Download>
}

sealed interface Download {
    /** @property percent from 0 to 100 */
    data class Running(val percent: Int) : Download
    data class Ready(val files: Map<FileType, File>) : Download
    data class Failed(val cause: Throwable) : Download
}
