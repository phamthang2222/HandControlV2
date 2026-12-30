package com.phamthang.base.engine.render.character

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.SeenFingers
import kotlin.math.cos
import kotlin.math.sin

/** @property color of its trail: red, green and blue, from 0 to 1 */
internal class CharacterLook(val texture: Int, val layout: SheetLayout, val color: FloatArray)

/** Everything to draw over one camera frame. It does not change once it is made, so any thread can read it. */
internal class CharacterPicture(val vertices: FloatArray, val parts: List<Part>) {

    enum class Kind { TRAIL, GLOW, CHARACTER }

    /** A strip of triangles. [texture] is 0 for those without a picture. */
    class Part(val kind: Kind, val texture: Int, val first: Int, val count: Int)

    companion object {
        /** Place on the screen from -1 to 1, place in the shape, and color with opacity. */
        const val FLOATS_PER_VERTEX = 8
    }
}

/** Puts the characters on the fingers: they pop up on a stretched finger, lean when it moves, and leave a trail. */
internal class CharacterStage {

    /** What is on one finger. All lengths are relative to the height of the view, and y points up. */
    private class Actor(var slot: FingerSlot) {
        val trail = FingerTrail()
        var x = 0f
        var y = 0f
        var size = 0f

        /** 0 while it is hidden, and 1 when it has come out. */
        var growth = 0f
        var lean = 0f

        fun update(target: Target?, step: Float) {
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
            trail.update(x, y + size * TRAIL_HEIGHT, size, isLeft = isOut, step)
        }

        val isGone: Boolean get() = growth == 0f && trail.isEmpty

        /** Goes a little too far and comes back, as if it jumped out. */
        val scale: Float get() = (growth - 1).let { 1 + it * it * ((OVERSHOOT + 1) * it + OVERSHOOT) }.coerceAtLeast(0f)
    }

    private class Target(val x: Float, val y: Float, val size: Float, val isRaised: Boolean)

    /** By the number of the hand. */
    private val hands = linkedMapOf<Int, List<Actor>>()

    /** Reused, as only a part of it is needed most of the time. */
    private var vertices = FloatArray(0)
    private var used = 0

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
        val actors = hands.values.flatten().mapNotNull { actor -> look(actor.slot)?.let { actor to it } }
        if (actors.isEmpty()) return null
        val most = actors.size * MAX_VERTICES_PER_ACTOR * CharacterPicture.FLOATS_PER_VERTEX
        if (vertices.size < most) vertices = FloatArray(most)
        used = 0
        val parts = mutableListOf<CharacterPicture.Part>()
        // The trails of all fingers are behind all characters.
        for ((actor, look) in actors) parts.addPart(CharacterPicture.Kind.TRAIL, 0) { addTrail(actor, look, aspect) }
        for ((actor, look) in actors) parts.addPart(CharacterPicture.Kind.GLOW, 0) { addGlow(actor, look, aspect) }
        for ((actor, look) in actors) {
            parts.addPart(CharacterPicture.Kind.CHARACTER, look.texture) { addCharacter(actor, look, aspect, millis) }
        }
        return if (parts.isEmpty()) null else CharacterPicture(vertices.copyOf(used), parts)
    }

    private fun move(seen: SeenFingers, aspect: Float, step: Float, look: (FingerSlot) -> CharacterLook?) {
        for (hand in seen.hands) {
            val actors = hands.getOrPut(hand.number) { Finger.entries.map { Actor(FingerSlot(hand.hand, it)) } }
            for ((actor, tip) in actors.zip(hand.tips)) {
                actor.slot = FingerSlot(hand.hand, tip.finger)
                // Without a character yet, it waits to pop up.
                val isRaised = tip.isRaised && look(actor.slot) != null
                actor.update(Target(tip.place.x * aspect, 1 - tip.place.y, hand.size, isRaised), step)
            }
        }
        val shown = seen.hands.map { it.number }
        for ((number, actors) in hands) if (number !in shown) actors.forEach { it.update(null, step) }
        hands.entries.removeAll { (number, actors) -> number !in shown && actors.all { it.isGone } }
    }

    private inline fun MutableList<CharacterPicture.Part>.addPart(
        kind: CharacterPicture.Kind,
        texture: Int,
        add: () -> Unit
    ) {
        val first = used / CharacterPicture.FLOATS_PER_VERTEX
        add()
        val count = used / CharacterPicture.FLOATS_PER_VERTEX - first
        if (count > 0) add(CharacterPicture.Part(kind, texture, first, count))
    }

    private fun addTrail(actor: Actor, look: CharacterLook, aspect: Float) {
        if (actor.trail.isEmpty) return
        actor.trail.ribbon(actor.size * TRAIL_WIDTH) { x, y, acrossX, acrossY, opacity ->
            add(x + acrossX, y + acrossY, 0f, 1f, look.color, opacity, aspect)
            add(x - acrossX, y - acrossY, 0f, -1f, look.color, opacity, aspect)
        }
    }

    /** The light where the character stands on the finger. */
    private fun addGlow(actor: Actor, look: CharacterLook, aspect: Float) {
        if (actor.growth == 0f) return
        val halfWidth = actor.size * GLOW_WIDTH / 2 * actor.scale
        val halfHeight = halfWidth * GLOW_FLATNESS
        for (corner in 0 until 4) {
            val u = corner % 2 * 2f - 1
            val v = corner / 2 * 2f - 1
            add(actor.x + u * halfWidth, actor.y + v * halfHeight, u, v, look.color, actor.growth * GLOW_OPACITY, aspect)
        }
    }

    private fun addCharacter(actor: Actor, look: CharacterLook, aspect: Float, millis: Long) {
        if (actor.growth == 0f) return
        val layout = look.layout
        val side = actor.size * CHARACTER_SIZE * actor.scale
        // Otherwise all of them would move in step.
        val offset = actor.slot.finger.ordinal * OFFSET_MILLIS + if (actor.slot.hand == Hand.LEFT) 0 else OFFSET_MILLIS / 2
        val frame = layout.frameAt(millis + offset)
        val cos = cos(actor.lean)
        val sin = sin(actor.lean)
        for (corner in 0 until 4) {
            val u = (corner % 2).toFloat()
            val v = (corner / 2).toFloat()
            // It turns around its feet.
            val x = (u - layout.middle) * side
            val y = (layout.feet - v) * side
            add(
                x = actor.x + x * cos - y * sin,
                y = actor.y + x * sin + y * cos,
                u = layout.left(frame) + u * layout.cell,
                v = layout.top(frame) + v * layout.cell,
                color = look.color,
                opacity = 1f,
                aspect = aspect
            )
        }
    }

    private fun add(x: Float, y: Float, u: Float, v: Float, color: FloatArray, opacity: Float, aspect: Float) {
        vertices[used++] = x / aspect * 2 - 1
        vertices[used++] = y * 2 - 1
        vertices[used++] = u
        vertices[used++] = v
        for (part in color) vertices[used++] = part
        vertices[used++] = opacity
    }

    fun clear() = hands.clear()

    private companion object {
        /** Side of a picture of a character, in palm lengths. */
        const val CHARACTER_SIZE = 0.8f
        const val OFFSET_MILLIS = 170

        const val GROW_SECONDS = 0.25f
        const val OVERSHOOT = 1.7f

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

        const val MAX_VERTICES_PER_ACTOR = 2 * FingerTrail.MAX_EDGES + 8
    }
}
