package com.phamthang.base.data.character

import com.google.gson.Gson
import com.phamthang.base.domain.character.CharacterLibrary
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.FingerCharacter
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where the list and the animations of the characters are kept. */
class CharacterFolder(val file: File)

/**
 * An animation is kept under the hash of its address. So a GIF that changes needs a new address.
 */
@Singleton
class CharacterRepositoryImpl @Inject constructor(
    private val api: CharacterApi,
    folder: CharacterFolder
) : CharacterRepository {

    private val savedList = File(folder.file, "characters.json")
    private val animations = File(folder.file, "animations")
    private val gson = Gson()
    private val listLock = Mutex()

    /** By the name of the file. */
    private val fileLocks = ConcurrentHashMap<String, Mutex>()

    private val _library = MutableStateFlow<CharacterLibrary?>(null)
    override val library: StateFlow<CharacterLibrary?> = _library.asStateFlow()

    override suspend fun refresh(): Result<Unit> = attempt {
        listLock.withLock {
            if (_library.value == null) readSaved()
            val answer = api.loadLibrary()
            _library.value = answer.toLibrary() ?: throw IOException("The server answered without a list")
            savedList.replaceWith { it.writeText(gson.toJson(answer)) }
        }
    }

    /** Runs before any animation is open, so this is the time to delete those that are no longer needed. */
    private fun readSaved() {
        val saved = runCatching { gson.fromJson(savedList.readText(), CharacterAnswerDto::class.java).toLibrary() }
            .getOrNull() ?: return
        val needed = saved.characters.map { fileOf(it).name }.toSet()
        animations.listFiles { file -> file.name !in needed }?.forEach(File::delete)
        _library.value = saved
    }

    override suspend fun loadAnimation(character: FingerCharacter): Result<File> = attempt {
        val file = fileOf(character)
        fileLocks.getOrPut(file.name) { Mutex() }.withLock {
            if (!file.isFile) download(character.animation, file)
        }
        file
    }

    private suspend fun download(address: String, file: File) = file.replaceWith { part ->
        api.download(address).use { body ->
            part.outputStream().use { body.byteStream().copyTo(it) }
        }
        // Some networks answer everything with a page to sign in.
        val start = part.inputStream().use { input -> ByteArray(GIF.length).also { input.read(it) } }
        if (String(start, Charsets.US_ASCII) != GIF) throw IOException("$address is not a GIF")
    }

    private fun fileOf(character: FingerCharacter): File {
        val hash = MessageDigest.getInstance("SHA-256").digest(character.animation.toByteArray())
        return File(animations, hash.joinToString("") { "%02x".format(it) })
    }

    /** Leaves the old file as it was if [write] fails. */
    private inline fun File.replaceWith(write: (File) -> Unit) {
        parentFile?.mkdirs()
        val part = File.createTempFile("part", null, parentFile)
        try {
            write(part)
            if (!part.renameTo(this)) throw IOException("Cannot write $this")
        } finally {
            part.delete()
        }
    }

    private suspend fun <T> attempt(block: suspend () -> T): Result<T> = withContext(Dispatchers.IO) {
        try {
            Result.success(block())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private companion object {
        /** What every GIF starts with. */
        const val GIF = "GIF8"
    }
}
