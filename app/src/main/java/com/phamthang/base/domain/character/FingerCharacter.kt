package com.phamthang.base.domain.character

import java.io.File


data class FingerCharacter(
    val id: String,
    val category: String,
    val image: String,
    val animation: String,
    val color: Int
)

data class CharacterSet(
    val id: String,
    val name: String,
    val image: String,
    val fingers: Map<Finger, FingerCharacter>
)

data class CastMember(val character: FingerCharacter, val animation: File)

enum class Hand { LEFT, RIGHT }

enum class Finger { THUMB, INDEX, MIDDLE, RING, LITTLE }

/** One of the ten fingers that can carry a character. */
data class FingerSlot(val hand: Hand, val finger: Finger) {

    companion object {
        /** From the little finger of the left hand to the little finger of the right hand. */
        val all: List<FingerSlot> =
            Finger.entries.reversed().map { FingerSlot(Hand.LEFT, it) } +
                Finger.entries.map { FingerSlot(Hand.RIGHT, it) }
    }
}
