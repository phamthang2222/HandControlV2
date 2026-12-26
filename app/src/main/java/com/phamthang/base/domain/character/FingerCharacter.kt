package com.phamthang.base.domain.character

/** A character that sits on a fingertip. [image] is the address of its picture. */
data class FingerCharacter(val id: String, val category: String, val image: String)

/** A ready-made choice of characters. [image] is the address of its picture. */
data class CharacterSet(val id: String, val name: String, val image: String)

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
