package com.phamthang.base.domain.collection

import java.io.File

enum class MediaKind {
    PHOTO,
    VIDEO;

    companion object {
        fun of(file: File): MediaKind =
            if (file.extension.equals("mp4", ignoreCase = true)) VIDEO else PHOTO
    }
}

/** The photos and videos that were saved in the app. */
interface CollectionRepository {

    /** Newest first. */
    suspend fun loadFiles(kind: MediaKind): Result<List<File>>

    /** Moves a new capture into the collection and returns its new place. */
    suspend fun save(capture: File): Result<File>

    suspend fun delete(files: Collection<File>): Result<Unit>
}
