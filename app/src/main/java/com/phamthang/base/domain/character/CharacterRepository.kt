package com.phamthang.base.domain.character

import java.io.File

interface CharacterRepository {

    suspend fun loadSets(): Result<List<CharacterSet>>

    suspend fun loadCharacters(): Result<List<FingerCharacter>>

    suspend fun loadAnimation(character: FingerCharacter): Result<File>
}
