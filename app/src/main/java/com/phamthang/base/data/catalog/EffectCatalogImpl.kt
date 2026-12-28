package com.phamthang.base.data.catalog

import com.google.gson.Gson
import com.phamthang.base.BuildConfig
import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.CatalogFile
import com.phamthang.base.domain.catalog.Download
import com.phamthang.base.domain.catalog.EffectCatalog
import com.phamthang.base.domain.catalog.FileType
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where the list and the files of the effects are kept. */
class CatalogFolder(val file: File)

/**
 * Keeps every file under its SHA-256. A file that changes on the server gets a new name that way, and
 * a file that is there is known to be whole.
 */
@Singleton
class EffectCatalogImpl @Inject constructor(
    private val api: CatalogApi,
    folder: CatalogFolder
) : EffectCatalog {

    private val savedList = File(folder.file, "effects.json")
    private val files = File(folder.file, "files")
    private val gson = Gson()
    private val listLock = Mutex()
    private val filesLock = Mutex()

    private val _effects = MutableStateFlow<List<CatalogEffect>?>(null)
    override val effects: StateFlow<List<CatalogEffect>?> = _effects.asStateFlow()

    override suspend fun refresh(): Result<Unit> = withContext(Dispatchers.IO) {
        listLock.withLock {
            try {
                if (_effects.value == null) readSaved()
                val answer = api.loadEffects()
                _effects.value = answer.toEffects(BuildConfig.VERSION_CODE)
                    ?: throw IOException("The server answered without a list")
                save(answer)
                Result.success(Unit)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }
    }

    /** Runs before any effect is open, so this is the time to delete the files that no effect needs any more. */
    private fun readSaved() {
        val saved = runCatching { gson.fromJson(savedList.readText(), CatalogDto::class.java) }
            .getOrNull()?.toEffects(BuildConfig.VERSION_CODE) ?: return
        val needed = saved.flatMap { it.files }.map { it.sha256 }.toSet()
        files.listFiles { file -> file.name !in needed }?.forEach(File::delete)
        _effects.value = saved
    }

    private fun save(answer: CatalogDto) {
        savedList.parentFile?.mkdirs()
        val part = File(savedList.path + PART)
        part.writeText(gson.toJson(answer))
        if (!part.renameTo(savedList)) throw IOException("Cannot write $savedList")
    }

    override fun download(effect: CatalogEffect): Flow<Download> = flow {
        val total = effect.files.sumOf { it.sizeBytes }.coerceAtLeast(1)
        val ready = mutableMapOf<FileType, File>()
        filesLock.withLock {
            var done = 0L
            var shown = -1
            for (file in effect.files) {
                val target = File(files, file.sha256)
                if (!target.isFile) {
                    fetch(file, target) { read ->
                        val percent = ((done + read) * 100 / total).toInt().coerceAtMost(100)
                        if (percent != shown) emit(Download.Running(percent))
                        shown = percent
                    }
                }
                done += file.sizeBytes
                ready[file.type] = target
            }
        }
        emit(Download.Ready(ready))
    }.catch { emit(Download.Failed(it)) }.flowOn(Dispatchers.IO)

    private suspend fun fetch(file: CatalogFile, target: File, onRead: suspend (Long) -> Unit) {
        onRead(0)
        files.mkdirs()
        val part = File(target.path + PART)
        try {
            val digest = MessageDigest.getInstance("SHA-256")
            api.download(file.url).use { body ->
                val input = body.byteStream()
                part.outputStream().use { output ->
                    val buffer = ByteArray(BUFFER_BYTES)
                    var read = 0L
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val count = input.read(buffer)
                        if (count < 0) break
                        read += count
                        if (read > file.sizeBytes) throw IOException("${file.url} is larger than the list says")
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        onRead(read)
                    }
                }
            }
            val sha256 = digest.digest().joinToString("") { "%02x".format(it) }
            if (sha256 != file.sha256) throw IOException("${file.url} is not the file in the list")
            if (!part.renameTo(target)) throw IOException("Cannot write $target")
        } finally {
            part.delete()
        }
    }

    private companion object {
        const val PART = ".part"
        const val BUFFER_BYTES = 64 * 1024
    }
}
