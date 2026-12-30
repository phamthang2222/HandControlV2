package com.phamthang.base.engine.render.character

import com.phamthang.base.domain.character.Finger
import com.phamthang.base.domain.character.Hand
import com.phamthang.base.domain.hand.Fingertip
import com.phamthang.base.domain.hand.HandFingers
import com.phamthang.base.domain.hand.SeenFingers
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.character.CharacterPicture.Kind
import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HandEffectsTest {

    private val layout = SheetLayout(columns = 1, cell = 1f, frameMillis = listOf(100), feet = 1f, middle = 0.5f)
    private val looks = Finger.entries.associateWith { CharacterLook(1 + it.ordinal, layout, floatArrayOf(1f, 0.5f, 0f)) }
    private val fist = emptySet<Finger>()
    private val open = Finger.entries.toSet()

    private fun hand(raised: Set<Finger>) = SeenFingers(
        listOf(
            HandFingers(1, Hand.LEFT, 0.2f, ViewPoint(0.5f, 0.6f), Finger.entries.map {
                Fingertip(it, ViewPoint(0.3f + 0.1f * it.ordinal, 0.4f), it in raised)
            })
        ), 0
    )

    private fun CharacterStage.play(seconds: Float, seen: SeenFingers): CharacterPicture? {
        var picture: CharacterPicture? = null
        repeat((seconds * 30).toInt()) { picture = draw(seen, 0.5f, 0, 1 / 30f) { looks[it.finger] } }
        return picture
    }

    private fun CharacterPicture?.kinds() = this?.parts.orEmpty().map { it.kind }.toSet()

    @Test
    fun `every effect gives the characters back when the hand opens`() {
        for (effect in HAND_EFFECTS) {
            val name = effect.javaClass.simpleName
            val before = CharacterStage(listOf(effect)).play(3f, hand(open))
            val stage = CharacterStage(listOf(effect))
            stage.play(1f, hand(open))
            assertTrue(name, (stage.play(1.5f, hand(fist)).kinds() - Kind.CHARACTER - Kind.GLOW).isNotEmpty())
            val after = stage.play(effect.openSeconds + 0.5f, hand(open))
            assertEquals(name, checkNotNull(before).parts.map { it.kind }, checkNotNull(after).parts.map { it.kind })
            before.vertices.zip(after.vertices.toList()).forEach { (one, other) -> assertEquals(name, one, other, 1e-3f) }
        }
    }

    @Test
    fun `characters are on their fingers when an effect ends`() {
        val performers = List(5) { Performer(WHITE).apply { tipX = 0.1f * it; tipY = 0.8f; start = Pose(0.3f, 0.1f, 0.6f) } }
        for (effect in HAND_EFFECTS) {
            val scene = HandScene(0.2f, 0.4f, 0.2f, effect.openSeconds, 2f, performers)
            performers.forEachIndexed { index, performer ->
                val pose = effect.openPose(scene, performer, index)
                val name = "${effect.javaClass.simpleName} $index"
                assertEquals(name, performer.tipX, pose.x, 1e-3f)
                assertEquals(name, performer.tipY, pose.y, 1e-3f)
                assertEquals(name, 1f, pose.scale, 1e-3f)
                assertEquals(name, 1f, pose.opacity, 1e-3f)
                assertEquals(name, 0f, pose.turn, 1e-3f)
            }
        }
    }

    @Test
    fun `characters do not leap when the hand closes`() {
        val performers = List(5) { Performer(WHITE).apply { start = Pose(0.1f * it, 0.3f) } }
        for (effect in HAND_EFFECTS) {
            val scene = HandScene(0.2f, 0.4f, 0.2f, 0f, 0f, performers)
            performers.forEachIndexed { index, performer ->
                val pose = effect.closedPose(scene, performer, index)
                val name = "${effect.javaClass.simpleName} $index"
                assertEquals(name, 0.2f + performer.start.x, pose.x, 1e-3f)
                assertEquals(name, 0.4f + performer.start.y, pose.y, 1e-3f)
                assertEquals(name, 1f, pose.scale, 1e-3f)
            }
        }
    }

    @Test
    fun `draws lots, but never the same twice in a row`() {
        val played = mutableListOf<HandEffect>()
        val effects = HAND_EFFECTS.map { effect ->
            object : HandEffect by effect {
                override fun drawInFront(scene: HandScene, isClosed: Boolean, out: PictureBuilder) {
                    if (isClosed && played.lastOrNull() !== effect) played += effect
                }
            }
        }
        val stage = CharacterStage(effects, Random(3))
        repeat(40) {
            stage.play(0.2f, hand(fist))
            stage.play(2f, hand(open))
        }
        assertEquals("a repeated one would be missing", 40, played.size)
        assertEquals(HAND_EFFECTS.toSet(), played.toSet())
    }

    private fun show() = HandShow { EnergyBall }

    private fun HandShow.run(raised: Int?, seconds: Float) = repeat((seconds * 30).toInt()) {
        update(
            raised?.let { HandState(0.5f, 0.5f, 0.2f, it) }, 1 / 30f,
            cast = { mapOf(Finger.INDEX to (WHITE to Pose(0.5f, 0.8f))) }, tipOf = { Pose(0.5f, 0.8f) }
        )
    }

    @Test
    fun `one finger that shows for a moment does not open the hand`() {
        val show = show()
        show.run(raised = 0, seconds = 1f)
        show.run(raised = 1, seconds = 0.3f)
        assertTrue(show.isClosed)
        show.run(raised = 0, seconds = 0.3f)
        show.run(raised = 1, seconds = 0.6f)
        assertFalse(show.isClosed)
        show.run(raised = 1, seconds = 1.5f)
        assertNull(show.effect)
    }

    @Test
    fun `ends when the hand is gone`() {
        val show = show()
        show.run(raised = 0, seconds = 1f)
        show.run(raised = null, seconds = 0.1f)
        assertNotNull(show.effect)
        assertNotEquals(1f, show.opacity)
        show.run(raised = null, seconds = 0.3f)
        assertTrue(show.isOver)
    }

    @Test
    fun `strips of one kind are drawn at once`() {
        val out = PictureBuilder()
        out.start(1f)
        repeat(3) { out.shape(Kind.SPARK, 0.5f, 0.5f, 0.1f, 0.1f, WHITE, 1f) }
        out.shape(Kind.BALL, 0.5f, 0.5f, 0.1f, 0.1f, WHITE, 1f)
        val picture = checkNotNull(out.build(0f))
        assertEquals(listOf(Kind.SPARK, Kind.BALL), picture.parts.map { it.kind })
        // Every strip after the first needs two more points to get there.
        assertEquals(listOf(4 + 6 + 6, 4), picture.parts.map { it.count })
    }
}
