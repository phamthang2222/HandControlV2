package com.phamthang.base.engine.render.character

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.FingerSlot
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.Fingertip
import com.phamthang.base.domain.hand.HandFingers
import com.phamthang.base.domain.hand.SeenFingers
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.character.CharacterPicture.Kind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterStageTest {

    private val stage = CharacterStage()
    private val layout = SheetLayout(columns = 2, cell = 0.4f, frameMillis = listOf(100, 200, 100, 200), feet = 0.9f, middle = 0.5f)
    private var looks = FingerSlot.all.associateWith { slot ->
        CharacterLook(texture = 1 + slot.finger.ordinal, layout, floatArrayOf(1f, 0.5f, 0f))
    }

    private fun seen(x: Float = 0.5f, raised: Set<Finger> = Finger.entries.toSet(), number: Int = 1) = SeenFingers(
        listOf(HandFingers(number, Hand.LEFT, SIZE, ViewPoint(x, 0.7f), Finger.entries.map { Fingertip(it, ViewPoint(x, 0.5f), it in raised) })), 0
    )

    private fun draw(seen: SeenFingers, step: Float = 1 / 30f) = stage.draw(seen, ASPECT, 0, step) { looks[it] }

    private fun CharacterPicture.of(kind: Kind) = parts.filter { it.kind == kind }

    private fun CharacterPicture.xs(part: CharacterPicture.Part) =
        List(part.count) { vertices[(part.first + it) * CharacterPicture.FLOATS_PER_VERTEX] }

    private fun CharacterPicture.ys(part: CharacterPicture.Part) =
        List(part.count) { vertices[(part.first + it) * CharacterPicture.FLOATS_PER_VERTEX + 1] }

    @Test
    fun `an open hand shows a character on every finger`() {
        repeat(20) { draw(seen()) }
        val picture = checkNotNull(draw(seen()))
        assertEquals(listOf(1, 2, 3, 4, 5), picture.of(Kind.CHARACTER).map { it.texture })
        val part = picture.of(Kind.CHARACTER).first()
        assertEquals("in the middle", 0f, picture.xs(part).average().toFloat(), 1e-3f)
        // The feet are on the fingertip, in the middle of the screen, and the head is above.
        val height = 0.8f * SIZE * 2
        assertEquals(0.9f * height, picture.ys(part).max(), 1e-3f)
        assertEquals(-0.1f * height, picture.ys(part).min(), 1e-3f)
        assertTrue("nothing moves, so there is no trail", picture.of(Kind.TRAIL).isEmpty())
    }

    @Test
    fun `a finger that is folded in loses its character`() {
        repeat(20) { draw(seen()) }
        repeat(20) { draw(seen(raised = setOf(Finger.INDEX))) }
        assertEquals(listOf(2), checkNotNull(draw(seen(raised = setOf(Finger.INDEX)))).of(Kind.CHARACTER).map { it.texture })
    }

    @Test
    fun `only a fast finger leaves a trail, which fades`() {
        repeat(20) { draw(seen(x = 0.3f + it * 0.002f)) }
        assertTrue(checkNotNull(draw(seen(x = 0.34f))).of(Kind.TRAIL).isEmpty())
        var x = 0.34f
        repeat(8) {
            x += 0.05f
            draw(seen(x))
        }
        val picture = checkNotNull(draw(seen(x)))
        assertEquals("one part for all of them", 1, picture.of(Kind.TRAIL).size)
        assertTrue("trails are behind the characters", picture.parts.first().kind == Kind.TRAIL)
        val trail = picture.xs(picture.of(Kind.TRAIL).first())
        assertTrue("it reaches back", trail.min() < trail.first() - 0.3f)
        repeat(20) { draw(seen(x)) }
        assertTrue(checkNotNull(draw(seen(x))).of(Kind.TRAIL).isEmpty())
    }

    @Test
    fun `characters go away with the hand`() {
        repeat(20) { draw(seen()) }
        val nobody = SeenFingers(emptyList(), 0)
        assertEquals("they shrink first", 5, checkNotNull(draw(nobody)).of(Kind.CHARACTER).size)
        repeat(20) { draw(nobody) }
        assertNull(draw(nobody))
    }

    @Test
    fun `fingers without a character stay empty`() {
        looks = looks.filterKeys { it.finger == Finger.RING }
        repeat(20) { draw(seen()) }
        assertEquals(listOf(4), checkNotNull(draw(seen())).of(Kind.CHARACTER).map { it.texture })
    }

    @Test
    fun `shows each picture for its time, over and over`() {
        assertEquals(listOf(0, 1, 1, 2, 3, 3, 0), listOf(0L, 100, 299, 300, 400, 599, 600).map(layout::frameAt))
        assertEquals(0.5f, layout.left(3), 0f)
        assertEquals(0.5f, layout.top(3), 0f)
    }

    private companion object {
        const val SIZE = 0.2f
        const val ASPECT = 0.5f
    }
}
