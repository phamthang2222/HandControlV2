package com.phamthang.base.engine.render.character

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.SeenFingers
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** @property color of its trail: red, green and blue, from 0 to 1 */
internal class CharacterLook(val texture: Int, val layout: SheetLayout, val color: FloatArray)

/**
 * Everything to draw over one camera frame. It does not change once it is made, so any thread can read it.
 *
 * @property seconds moves the patterns. It starts again after [PERIOD].
 */
internal class CharacterPicture(val vertices: FloatArray, val parts: List<Part>, val seconds: Float) {

    enum class Kind { TRAIL, GLOW, CHARACTER, BALL, RING, SPARK, BUBBLE, PORTAL, PAPER, BOX, LID, CLOUD }

    /** A strip of triangles. [texture] is 0 for those without a picture. */
    class Part(val kind: Kind, val texture: Int, val first: Int, val count: Int)

    companion object {
        /** Place on the screen from -1 to 1, place in the shape, and color with opacity. */
        const val FLOATS_PER_VERTEX = 8

        /** All patterns look the same again after this. */
        const val PERIOD = TURN
    }
}

/**
 * Puts the characters on the fingers: they pop up on a stretched finger, lean when it moves, and leave a trail.
 * When the hand closes, they take part in an effect until it is open again.
 *
 * @param random draws the effects by lot
 */
internal class CharacterStage(
    private val effects: List<HandEffect> = HAND_EFFECTS,
    private val random: Random = Random.Default
) {

    /** What is on one finger. All lengths are relative to the height of the view, and y points up. */
    private class Actor(var slot: FingerSlot) {
        val trail = FingerTrail()
        var x = 0f
        var y = 0f
        var size = 0f

        /** 0 while it is hidden, and 1 when it has come out. */
        var growth = 0f
        var lean = 0f

        /** @param isBusy true while an effect moves the character. When that ends, it stands on the finger. */
        fun update(target: Target?, step: Float, isBusy: Boolean) {
            if (target != null) {
                val speedX = if (size > 0f && step > 0f) (target.x - x) / step / target.size else 0f
                val wanted = (speedX * LEAN_PER_SPEED).coerceIn(-MAX_LEAN, MAX_LEAN)
                lean += (wanted - lean) * (step / LEAN_SECONDS).coerceAtMost(1f)
                x = target.x
                y = target.y
                size = target.size
            }
            val isOut = target != null && target.isRaised
            growth = (growth + if (isOut) step / GROW_SECONDS else -step / GROW_SECONDS).coerceIn(0f, 1f)
            trail.update(x, y + size * TRAIL_HEIGHT, size, isLeft = isOut && !isBusy, step)
        }

        fun standUp() {
            growth = 1f
        }

        val isGone: Boolean get() = growth == 0f && trail.isEmpty

        /** Goes a little too far and comes back, as if it jumped out. */
        val scale: Float get() = jump(growth).coerceAtLeast(0f)

        val pose: Pose get() = Pose(x, y, scale, 1f, lean)
    }

    private class Target(val x: Float, val y: Float, val size: Float, val isRaised: Boolean)

    private inner class HandActors(hand: Hand) {
        val actors = Finger.entries.map { Actor(FingerSlot(hand, it)) }
        val show = HandShow(::nextEffect)
        val isGone: Boolean get() = show.isOver && actors.all { it.isGone }
    }

    /** By the number of the hand. */
    private val hands = linkedMapOf<Int, HandActors>()
    private val out = PictureBuilder()
    private var lastEffect: HandEffect? = null

    /**
     * @param aspect width divided by height of the view
     * @param step seconds since the last call
     * @param look null for a finger without a character, or whose character is not loaded yet
     */
    fun draw(
        seen: SeenFingers,
        aspect: Float,
        millis: Long,
        step: Float,
        look: (FingerSlot) -> CharacterLook?
    ): CharacterPicture? {
        move(seen, aspect, step, look)
        out.start(aspect)
        // The trails of all fingers are behind all characters.
        for (hand in hands.values) hand.forEachShown(look) { actor, look -> addTrail(actor, look) }
        for (hand in hands.values) hand.show.drawBehind(out)
        for (hand in hands.values) {
            hand.forEachShown(look) { actor, look -> if (hand.show.performer(actor.slot.finger) == null) addGlow(actor, look) }
        }
        for (hand in hands.values) hand.forEachShown(look) { actor, look ->
            val performer = hand.show.performer(actor.slot.finger)
            // A finger that stays folded when the hand opens does not keep its character.
            val scale = if (hand.show.isClosed) 1f else actor.growth
            val pose = performer?.pose?.let { Pose(it.x, it.y, it.scale * scale, it.opacity * hand.show.opacity, it.turn) }
            addCharacter(actor, look, pose ?: actor.pose, millis)
        }
        for (hand in hands.values) hand.show.drawInFront(out)
        return out.build(millis % PERIOD_MILLIS / 1000f)
    }

    private inline fun HandActors.forEachShown(
        look: (FingerSlot) -> CharacterLook?,
        draw: (Actor, CharacterLook) -> Unit
    ) {
        for (actor in actors) look(actor.slot)?.let { draw(actor, it) }
    }

    /** Not the same one twice in a row. */
    private fun nextEffect(): HandEffect {
        val others = effects.filter { it != lastEffect }.ifEmpty { effects }
        return others.random(random).also { lastEffect = it }
    }

    private fun move(seen: SeenFingers, aspect: Float, step: Float, look: (FingerSlot) -> CharacterLook?) {
        for (hand in seen.hands) {
            val actors = hands.getOrPut(hand.number) { HandActors(hand.hand) }
            for ((actor, tip) in actors.actors.zip(hand.tips)) {
                actor.slot = FingerSlot(hand.hand, tip.finger)
                // Without a character yet, it waits to pop up.
                val isRaised = tip.isRaised && look(actor.slot) != null
                val target = Target(tip.place.x * aspect, 1 - tip.place.y, hand.size, isRaised)
                actor.update(target, step, isBusy = !actors.show.isOver)
            }
            val state = HandState(hand.palm.x * aspect, 1 - hand.palm.y, hand.size, hand.tips.count { it.isRaised })
            actors.perform(state, step, look)
        }
        val shown = seen.hands.map { it.number }
        for ((number, actors) in hands) {
            if (number in shown) continue
            actors.actors.forEach { it.update(null, step, isBusy = !actors.show.isOver) }
            actors.perform(null, step, look)
        }
        hands.entries.removeAll { (number, actors) -> number !in shown && actors.isGone }
    }

    private fun HandActors.perform(state: HandState?, step: Float, look: (FingerSlot) -> CharacterLook?) {
        val wasClosed = show.isClosed
        show.update(
            hand = state,
            step = step,
            cast = {
                actors.mapNotNull { actor -> look(actor.slot)?.let { actor.slot.finger to (it.color to actor.pose) } }.toMap()
            },
            tipOf = { actors[it.ordinal].pose }
        )
        if (wasClosed && !show.isClosed && !show.isOver) actors.forEach { it.standUp() }
    }

    private fun addTrail(actor: Actor, look: CharacterLook) {
        if (actor.trail.isEmpty) return
        out.beginStrip(CharacterPicture.Kind.TRAIL, texture = 0)
        actor.trail.ribbon(actor.size * TRAIL_WIDTH) { x, y, acrossX, acrossY, opacity ->
            out.stripPoint(x + acrossX, y + acrossY, 0f, 1f, look.color, opacity)
            out.stripPoint(x - acrossX, y - acrossY, 0f, -1f, look.color, opacity)
        }
        out.endStrip()
    }

    /** The light where the character stands on the finger. */
    private fun addGlow(actor: Actor, look: CharacterLook) {
        val halfWidth = actor.size * GLOW_WIDTH / 2 * actor.scale
        out.shape(
            CharacterPicture.Kind.GLOW, actor.x, actor.y, halfWidth, halfWidth * GLOW_FLATNESS, look.color,
            actor.growth * GLOW_OPACITY
        )
    }

    private fun addCharacter(actor: Actor, look: CharacterLook, pose: Pose, millis: Long) {
        if (pose.scale <= 0f || pose.opacity <= 0f) return
        val layout = look.layout
        val side = actor.size * CHARACTER_SIZE * pose.scale
        // Otherwise all of them would move in step.
        val offset = actor.slot.finger.ordinal * OFFSET_MILLIS + if (actor.slot.hand == Hand.LEFT) 0 else OFFSET_MILLIS / 2
        val frame = layout.frameAt(millis + offset)
        val cos = cos(pose.turn)
        val sin = sin(pose.turn)
        out.beginStrip(CharacterPicture.Kind.CHARACTER, look.texture)
        for (corner in 0 until 4) {
            val u = (corner % 2).toFloat()
            val v = (corner / 2).toFloat()
            // It turns around its feet.
            val x = (u - layout.middle) * side
            val y = (layout.feet - v) * side
            out.stripPoint(
                x = pose.x + x * cos - y * sin,
                y = pose.y + x * sin + y * cos,
                u = layout.left(frame) + u * layout.cell,
                v = layout.top(frame) + v * layout.cell,
                color = look.color,
                opacity = pose.opacity
            )
        }
        out.endStrip()
    }

    fun clear() = hands.clear()

    private companion object {
        const val PERIOD_MILLIS = (CharacterPicture.PERIOD * 1000).toLong()
        const val OFFSET_MILLIS = 170

        const val GROW_SECONDS = 0.25f

        /** Radians for each palm length per second. The feet go ahead and the head follows. */
        const val LEAN_PER_SPEED = 0.06f
        const val MAX_LEAN = 0.35f
        const val LEAN_SECONDS = 0.12f

        /** In palm lengths. The trail starts behind the body, not under the feet. */
        const val TRAIL_HEIGHT = 0.25f
        const val TRAIL_WIDTH = 0.34f

        const val GLOW_WIDTH = 0.8f
        const val GLOW_FLATNESS = 0.45f
        const val GLOW_OPACITY = 0.9f
    }
}
