package com.phamthang.base.data.character

import com.google.gson.Gson
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.domain.character.FingerCharacter
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/** Where the list and the animations of the characters are kept. */
class CharacterFolder(val file: File)

/**
 * Asks the server for the list once per start of the app, and goes back to the one from last time while
 * there is no connection.
 *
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
    private val lock = Mutex()
    private var library: CharacterLibrary? = null

    override suspend fun loadSets(): Result<List<CharacterSet>> = attempt { library().sets }

    override suspend fun loadCharacters(): Result<List<FingerCharacter>> = attempt { library().characters }

    private suspend fun library(): CharacterLibrary = lock.withLock {
        library ?: try {
            val answer = api.loadLibrary()
            val loaded = answer.toLibrary() ?: throw IOException("The server answered without a list")
            savedList.replaceWith { it.writeText(gson.toJson(answer)) }
            deleteUnused(loaded)
            loaded.also { library = it }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Not remembered, so the next screen asks the server again.
            readSaved() ?: throw e
        }
    }

    private fun readSaved(): CharacterLibrary? =
        runCatching { gson.fromJson(savedList.readText(), CharacterAnswerDto::class.java).toLibrary() }.getOrNull()

    private fun deleteUnused(library: CharacterLibrary) {
        val used = library.characters.map { fileOf(it).name }.toSet()
        animations.listFiles { file -> file.name !in used }?.forEach(File::delete)
    }

    override suspend fun loadAnimation(character: FingerCharacter): Result<File> = attempt {
        val file = fileOf(character)
        if (!file.isFile) {
            file.replaceWith { part ->
                api.download(character.animation).use { body ->
                    part.outputStream().use { body.byteStream().copyTo(it) }
                }
                // Some networks answer everything with a page to sign in.
                val start = part.inputStream().use { input -> ByteArray(GIF.length).also { input.read(it) } }
                if (String(start, Charsets.US_ASCII) != GIF) throw IOException("${character.animation} is not a GIF")
            }
        }
        file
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
