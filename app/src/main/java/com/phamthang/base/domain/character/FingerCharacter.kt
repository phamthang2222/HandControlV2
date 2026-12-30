package com.phamthang.base.domain.character

import java.io.File

/**
 * A character that sits on a fingertip.
 *
 * @property image address of a small still picture
 * @property animation address of the GIF that moves on the finger
 * @property color of the trail that it leaves behind: red, green and blue, as in 0xFF8000
 */
data class FingerCharacter(
    val id: String,
    val category: String,
    val image: String,
    val animation: String,
    val color: Int
)

/**
 * A ready-made choice of characters, which is the same for both hands.
 *
 * @property image address of its picture
 */
data class CharacterSet(
    val id: String,
    val name: String,
    val image: String,
    val fingers: Map<Finger, FingerCharacter>
)

/** A character that is ready to show, with the file of its GIF. */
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
