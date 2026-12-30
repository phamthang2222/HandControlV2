package com.phamthang.base.domain.character

import java.io.File

/** The characters on the server. What was loaded once stays on the phone and works offline. */
interface CharacterRepository {

    suspend fun loadSets(): Result<List<CharacterSet>>

    suspend fun loadCharacters(): Result<List<FingerCharacter>>

    /** Returns the GIF of [character], which is downloaded if it is not on the phone yet. */
    suspend fun loadAnimation(character: FingerCharacter): Result<File>
}
