package com.phamthang.base.data.character

import com.google.gson.annotations.SerializedName
import com.phamthang.base.domain.character.CharacterSet
import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerCharacter

/** What the server answers. Gson fills in null for whatever is missing. */
data class CharacterAnswerDto(@SerializedName("data") val library: LibraryDto? = null)

data class LibraryDto(
    @SerializedName("characters") val characters: List<CharacterDto?>? = null,
    @SerializedName("sets") val sets: List<SetDto?>? = null
)

data class CharacterDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    @SerializedName("gif_url") val gifUrl: String? = null,
    /** Such as "#FF8000". */
    @SerializedName("color") val color: String? = null
)

data class SetDto(
    @SerializedName("id") val id: Int? = null,
    @SerializedName("category") val category: String? = null,
    @SerializedName("thumbnail_url") val thumbnailUrl: String? = null,
    /** The id of a character for each finger. */
    @SerializedName("fingers") val fingers: Map<String, Int?>? = null
)

class CharacterLibrary(val characters: List<FingerCharacter>, val sets: List<CharacterSet>)

/** Leaves out what is broken, so that it does not take the rest with it. Null without a list. */
fun CharacterAnswerDto.toLibrary(): CharacterLibrary? {
    val characters = library?.characters?.mapNotNull { it?.toCharacter() } ?: return null
    val byId = characters.associateBy { it.id }
    val sets = library.sets.orEmpty().filterNotNull()
        .groupBy { it.category }
        // Each category counts its sets from 1.
        .flatMap { (_, sets) -> sets.mapNotNull { it.toSet(byId) }.mapIndexed { index, set -> set.copy(name = "${set.name} ${index + 1}") } }
    return CharacterLibrary(characters, sets)
}

private fun CharacterDto.toCharacter(): FingerCharacter? {
    return FingerCharacter(
        id = id?.toString() ?: return null,
        category = category ?: return null,
        image = thumbnailUrl ?: gifUrl ?: return null,
        animation = gifUrl ?: return null,
        color = color?.takeIf(COLOR::matches)?.drop(1)?.toInt(radix = 16) ?: WHITE
    )
}

private fun SetDto.toSet(characters: Map<String, FingerCharacter>): CharacterSet? {
    val onFingers = Finger.entries.mapNotNull { finger ->
        characters[fingers?.get(finger.name.lowercase())?.toString()]?.let { finger to it }
    }.toMap()
    return CharacterSet(
        id = id?.toString() ?: return null,
        name = category ?: return null,
        image = thumbnailUrl ?: return null,
        fingers = onFingers.takeIf { it.isNotEmpty() } ?: return null
    )
}

private val COLOR = Regex("#[0-9a-fA-F]{6}")
private const val WHITE = 0xFFFFFF
