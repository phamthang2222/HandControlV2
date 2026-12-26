package com.phamthang.base.data.placeholder

import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.domain.character.FingerCharacter
import javax.inject.Inject

/**
 * Stands in until Finger Character has data of its own.
 *
 * To replace it, write another [CharacterRepository] and bind that one in RepositoryModule.
 */
class PlaceholderCharacterRepository @Inject constructor() : CharacterRepository {

    override suspend fun loadSets(): Result<List<CharacterSet>> = Result.success(
        List(SETS) { index ->
            CharacterSet(
                id = "set_$index",
                name = "Name set ${index + 1}",
                image = placeholderAsset("character_set")
            )
        }
    )

    override suspend fun loadCharacters(): Result<List<FingerCharacter>> = Result.success(
        List(CHARACTERS) { index ->
            FingerCharacter(
                id = "character_$index",
                category = "Filter ${index % CATEGORIES + 1}",
                image = placeholderAsset("character_${index + 1}")
            )
        }
    )

    private companion object {
        const val SETS = 7
        const val CATEGORIES = 3

        /** The number of character pictures in assets/placeholder. */
        const val CHARACTERS = 10
    }
}
