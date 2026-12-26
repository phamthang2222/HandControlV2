package com.phamthang.base.data.collection

import android.content.Context
import android.os.Environment
import com.phamthang.base.domain.collection.CollectionRepository
import com.phamthang.base.domain.collection.MediaKind
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

class CollectionRepositoryImpl @Inject constructor(
    @param:ApplicationContext private val context: Context
) : CollectionRepository {

    override suspend fun loadFiles(kind: MediaKind): Result<List<File>> = onDisk {
        folder(kind).listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0 && MediaKind.of(it) == kind }
            .sortedByDescending(File::lastModified)
    }

    override suspend fun save(capture: File): Result<File> = onDisk {
        // A copy, because the cache and the collection can be on different storage.
        capture.copyTo(File(folder(MediaKind.of(capture)), capture.name), overwrite = true)
            .also { capture.delete() }
    }

    override suspend fun delete(files: Collection<File>): Result<Unit> = onDisk {
        val left = files.filterNot { it.delete() || !it.exists() }
        check(left.isEmpty()) { "Cannot delete $left" }
    }

    private fun folder(kind: MediaKind): File {
        val type = when (kind) {
            MediaKind.PHOTO -> Environment.DIRECTORY_PICTURES
            MediaKind.VIDEO -> Environment.DIRECTORY_MOVIES
        }
        return context.getExternalFilesDir(type)
            ?: File(context.filesDir, type).apply { mkdirs() }
    }

    private suspend fun <T> onDisk(block: () -> T): Result<T> =
        withContext(Dispatchers.IO) { runCatching(block) }
}
