package com.phamthang.base.domain.character

import java.io.File
import kotlinx.coroutines.flow.StateFlow

/** Everything that Finger Character can show. */
data class CharacterLibrary(val characters: List<FingerCharacter>, val sets: List<CharacterSet>)

/** The characters on the server. What was loaded once stays on the phone and works offline. */
interface CharacterRepository {

    /** Null until it is loaded for the first time. */
    val library: StateFlow<CharacterLibrary?>

    /** Shows the list that is on the phone at once, if there is one, and then gets the newest from the server. */
    suspend fun refresh(): Result<Unit>

    /**
     * Returns the GIF of [character], which is downloaded if it is not on the phone yet. Whoever asks for one
     * that is on its way already waits for the same download.
     */
    suspend fun loadAnimation(character: FingerCharacter): Result<File>
}
