package com.phamthang.base.domain.character

interface CharacterRepository {

    suspend fun loadSets(): Result<List<CharacterSet>>

    suspend fun loadCharacters(): Result<List<FingerCharacter>>
}
