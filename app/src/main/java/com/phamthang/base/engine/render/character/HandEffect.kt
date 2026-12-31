package com.phamthang.base.engine.render.character

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin

/**
 * Where a character stands. All lengths are relative to the height of the view, and y points up.
 *
 * @property x of its feet, like [y]
 * @property scale 1 is as big as on a finger
 * @property turn around its feet, in radians
 */
internal class Pose(
    val x: Float,
    val y: Float,
    val scale: Float = 1f,
    val opacity: Float = 1f,
    val turn: Float = 0f
)

/** A character that takes part in a [HandEffect]. */
internal class Performer(val color: FloatArray) {
    /** Where its finger is now. */
    var tipX = 0f
    var tipY = 0f

    /** Where it was when the hand closed or opened, seen from the palm. */
    var start = Pose(0f, 0f)

    /** Where it is now. */
    var pose = Pose(0f, 0f)
}

/**
 * What an effect knows about its hand.
 *
 * @property size length of the palm
 * @property seconds since the hand closed, or since it opened
 * @property heldSeconds how long the hand was closed. While it is closed, the same as [seconds].
 */
internal class HandScene(
    val x: Float,
    val y: Float,
    val size: Float,
    val seconds: Float,
    val heldSeconds: Float,
    val performers: List<Performer>
) {
    /** Colors of the characters, over and over. */
    fun color(index: Int): FloatArray = performers[index % performers.size].color

    /** Goes from 0 to 1 between two times. */
    fun progress(from: Float, to: Float): Float = ((seconds - from) / (to - from)).coerceIn(0f, 1f)

    /** From where the character was to [x] and [y]. */
    fun fromStart(performer: Performer, x: Float, y: Float, part: Float): Pose = with(performer.start) {
        Pose(
            mix(this@HandScene.x + this.x, x, part),
            mix(this@HandScene.y + this.y, y, part),
            scale,
            opacity,
            turn * (1 - part)
        )
    }
}

/** What happens while a hand is closed, and what comes out when it opens. It has no state of its own. */
internal interface HandEffect {

    /** How long it goes on after the hand has opened. Every character is back on its finger by then. */
    val openSeconds: Float

    fun closedPose(scene: HandScene, performer: Performer, index: Int): Pose

    fun openPose(scene: HandScene, performer: Performer, index: Int): Pose

    fun drawBehind(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = Unit

    fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) = Unit
}

internal val WHITE = floatArrayOf(1f, 1f, 1f)
internal val GOLD = floatArrayOf(1f, 0.82f, 0.35f)
internal const val TURN = 2 * PI.toFloat()

/** Side of a picture of a character, in palm lengths. */
internal const val CHARACTER_SIZE = 0.8f

internal fun mix(from: Float, to: Float, part: Float): Float = from + (to - from) * part

internal fun easeIn(part: Float): Float = part * part

internal fun easeOut(part: Float): Float = 1 - (1 - part) * (1 - part) * (1 - part)

/** Goes a little too far and comes back. */
internal fun jump(part: Float): Float = (part - 1).let { 1 + it * it * (2.7f * it + 1.7f) }

/** Rises to 1 in the middle and goes back to 0. */
internal fun arc(part: Float): Float = 4 * part * (1 - part)

/** Always the same number from 0 to 1 for the same [index]. */
internal fun scatter(index: Int, salt: Int = 0): Float = fraction(sin(index * 12.9898f + salt * 78.233f) * 43758.547f)

internal fun fraction(value: Float): Float = value - floor(value)

internal fun cosTurn(turns: Float): Float = cos(turns * TURN)

internal fun sinTurn(turns: Float): Float = sin(turns * TURN)
