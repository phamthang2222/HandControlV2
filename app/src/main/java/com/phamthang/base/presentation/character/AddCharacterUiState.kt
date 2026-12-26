package com.phamthang.base.presentation.character

import com.phamthang.base.domain.character.FingerCharacter
import com.phamthang.base.domain.character.FingerSlot

data class AddCharacterUiState(
    val characters: List<FingerCharacter> = emptyList(),
    /** The category to show, or null for all of them. */
    val category: String? = null,
    val placed: Map<FingerSlot, FingerCharacter> = emptyMap(),
    /** The finger that gets the next character, or null when every finger has one. */
    val target: FingerSlot? = FingerSlot.all.first(),
    val hasFailed: Boolean = false
) {
    val categories: List<String> get() = characters.map { it.category }.distinct()

    val shownCharacters: List<FingerCharacter>
        get() = characters.filter { category == null || it.category == category }

    val canContinue: Boolean get() = placed.isNotEmpty()
}
