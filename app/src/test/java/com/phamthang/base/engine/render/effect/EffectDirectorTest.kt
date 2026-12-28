package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.HandPose
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.domain.hand.ViewPoint
import com.phamthang.base.engine.render.effect.camera.CameraLook
import com.phamthang.base.engine.render.effect.camera.CameraMesh
import com.phamthang.base.engine.render.effect.shared.Joint
import com.phamthang.base.engine.render.effect.shared.LightBatch
import com.phamthang.base.engine.render.effect.shared.LightColor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EffectDirectorTest {

    private class FakeModel(val part: String) : EffectModel {
        var isShown = false
        var head = Vec3(0f, 0f, 0f)
            private set

        override fun show(
            center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
        ) {
            isShown = true
            assertTrue(listOf(center.x, center.y, right.x, up.y, normal.z, radius, brightness).all(Float::isFinite))
        }

        override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) {
            isShown = true
            head = spine(0f).position
            for (bone in 0..20) {
                val joint = spine(bone * 0.08f * size)
                assertTrue(listOf(joint.position.x, joint.position.z, joint.scale).all(Float::isFinite))
                assertEquals(1f, joint.forward.length, 0.01f)
                assertEquals(1f, joint.back.length, 0.01f)
                assertEquals(0f, joint.forward dot joint.back, 0.01f)
            }
        }

        var colors = emptyMap<String, LightColor>()
        override fun paint(colors: Map<String, LightColor>) {
            this.colors = colors
        }

        override fun hide() {
            isShown = false
        }
    }

    private val models = Effect.entries.associateWith { mutableListOf<FakeModel>() }
    private val circles = models.getValue(Effect.MAGIC_CIRCLE)
    /** The effects made in Blender. The others draw with light and the camera image only. */
    private val modelled = Effect.entries.filter { it.design.hasModel }
    private val lights = LightBatch()
    private val camera = CameraMesh()
    private val space = ViewSpace(2f, 4f)
    private var frame = 0

    private val director = EffectDirector { effect -> effect.design.newForms { newModel(effect, it) } }

    private fun newModel(effect: Effect, part: String) = FakeModel(part).also(models.getValue(effect)::add)

    /** [apart] is the way from the tip of the index finger to that of the middle finger. */
    private fun pose(gesture: HandGesture, x: Float, apart: Float = 0.1f) = HandPose(
        gesture, ViewPoint(x, 0.5f), ViewPoint(x, 0.4f), ViewPoint(x + apart, 0.4f), ViewPoint(x, 0.47f), 0.15f,
        up = Vec3(0f, 1f, 0f), normal = Vec3(0f, 0f, 1f)
    )

    private fun run(frames: Int, effect: Effect, gesture: HandGesture?, apart: Float = 0.1f, x: (Int) -> Float = { 0.5f }) =
        repeat(frames) {
            lights.clear()
            camera.clear(space)
            val hand = gesture?.let { g -> pose(g, x(it), apart) }
            director.update(frame++ * STEP, STEP, hand, other = null, effect, space, lights, camera)
            val used = lights.vertices.take(lights.shapeCount * LightBatch.FLOATS_PER_SHAPE)
            assertTrue("Broken vertex in frame $frame", used.all(Float::isFinite))
            assertTrue("Too many shapes in frame $frame", lights.shapeCount < lights.capacity)
            assertTrue("Broken corner in frame $frame", camera.pieces.take(camera.pieceFloats).all(Float::isFinite))
        }

    private fun isAnythingShown() = lights.shapeCount > 0 || !camera.isPlain || models.values.flatten().any { it.isShown }

    @Test
    fun `draws nothing without a hand`() {
        for (effect in Effect.entries) run(5, effect, gesture = null)
        assertFalse(isAnythingShown())
    }

    @Test
    fun `every effect has a form for every gesture, which fades away with the hand`() {
        for (effect in Effect.entries) {
            for (gesture in HandGesture.entries) {
                run(20, effect, gesture)
                assertTrue("$effect $gesture", isAnythingShown())
                run(90, effect, gesture = null)
                assertFalse("$effect $gesture", isAnythingShown())
            }
        }
    }

    @Test
    fun `choosing another effect lets the last one fade out`() {
        run(20, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(circles.any { it.isShown })
        run(20, Effect.LIGHTNING, HandGesture.OPEN_PALM)
        assertFalse(circles.any { it.isShown })
        assertTrue(lights.shapeCount > 0)
    }

    @Test
    fun `opening a charged fist holds the palm back for the release`() {
        run(45, Effect.MAGIC_CIRCLE, HandGesture.FIST)
        val palmCircle = circles.single { it.part == Part.OPEN_PALM }
        run(10, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(lights.shapeCount > 0)
        assertFalse(palmCircle.isShown)
        run(20, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(palmCircle.isShown)
    }

    @Test
    fun `a fist that was barely closed opens without a release`() {
        run(5, Effect.MAGIC_CIRCLE, HandGesture.FIST)
        run(2, Effect.MAGIC_CIRCLE, HandGesture.OPEN_PALM)
        assertTrue(circles.single { it.part == Part.OPEN_PALM }.isShown)
    }

    @Test
    fun `every effect asks for as many models as it says`() {
        for (effect in Effect.entries) run(1, effect, gesture = null)
        assertEquals(Effect.entries.associateWith { it.design.modelCount }, models.mapValues { it.value.size })
    }

    @Test
    fun `every gesture shows shapes of its own`() {
        for (effect in modelled) {
            for (gesture in HandGesture.entries) {
                run(20, effect, gesture)
                val parts = models.getValue(effect).filter { it.isShown }.map { it.part }
                val own = gesture.name.lowercase()
                assertTrue("$effect $gesture $parts", parts.any { it.startsWith(own) })
                // A fist also gathers small shapes, which other gestures may show too.
                if (gesture != HandGesture.FIST) {
                    assertTrue("$effect $gesture $parts", parts.all { it.startsWith(own) || it == "spin_$own" || it == "finger" })
                }
                run(90, effect, gesture = null)
            }
        }
    }

    @Test
    fun `ten effects turn a ring around every raised fingertip`() {
        for (effect in modelled.drop(10)) {
            for ((gesture, fingers) in listOf(HandGesture.ONE_FINGER to 1, HandGesture.TWO_FINGERS to 2)) {
                run(20, effect, gesture)
                val parts = models.getValue(effect).filter { it.isShown }.map { it.part }
                assertEquals("$effect", fingers, parts.count { it == "spin_${gesture.name.lowercase()}" })
                assertEquals("$effect", fingers, parts.count { it == "finger" })
                run(90, effect, gesture = null)
            }
        }
    }

    @Test
    fun `loose shapes float on for seconds after a release and then leave`() {
        for (effect in modelled) {
            fun loose() = models.getValue(effect).filter { it.isShown && !it.part.startsWith(Part.OPEN_PALM) }
            run(60, effect, HandGesture.FIST)
            run(160, effect, HandGesture.OPEN_PALM)
            assertTrue("$effect ${loose().size}", loose().size >= 6)
            run(100, effect, HandGesture.OPEN_PALM)
            assertEquals("$effect", emptyList<String>(), loose().map { it.part })
            run(90, effect, gesture = null)
        }
    }

    @Test
    fun `shapes that still float leave with their effect`() {
        run(60, Effect.HEARTS, HandGesture.FIST)
        run(60, Effect.HEARTS, HandGesture.OPEN_PALM)
        run(20, Effect.ICE, HandGesture.OPEN_PALM)
        assertFalse(models.getValue(Effect.HEARTS).any { it.isShown })
    }

    @Test
    fun `there is room for two hands that go off at once`() {
        for (effect in Effect.entries) {
            run(45, effect, HandGesture.FIST)
            var most = 0
            var mostFloats = 0
            repeat(40) {
                run(1, effect, HandGesture.OPEN_PALM)
                most = maxOf(most, lights.shapeCount)
                mostFloats = maxOf(mostFloats, camera.pieceFloats)
            }
            assertTrue("$effect $most", most * 2 < lights.capacity)
            assertTrue("$effect $mostFloats", mostFloats * 2 < camera.pieces.size)
            run(90, effect, gesture = null)
        }
    }

    @Test
    fun `the star brush leaves a longer trail the further it goes`() {
        run(30, Effect.STARS, HandGesture.ONE_FINGER)
        val resting = lights.shapeCount
        run(30, Effect.STARS, HandGesture.ONE_FINGER, x = { 0.1f + it * 0.025f })
        assertTrue("$resting, ${lights.shapeCount}", lights.shapeCount > resting + 40)
    }

    @Test
    fun `effects without models bend the camera image with every gesture`() {
        for (effect in Effect.entries - modelled.toSet()) {
            for (gesture in HandGesture.entries) {
                run(20, effect, gesture)
                assertFalse("$effect $gesture", camera.isPlain)
                run(90, effect, gesture = null)
                assertTrue("$effect $gesture", camera.isPlain)
            }
        }
    }

    @Test
    fun `what floats after a release stays for seconds and then leaves, without models too`() {
        for (effect in Effect.entries - modelled.toSet()) {
            run(60, effect, HandGesture.OPEN_PALM)
            val palm = (1..30).maxOf { run(1, effect, HandGesture.OPEN_PALM); lights.shapeCount }
            run(90, effect, gesture = null)
            run(60, effect, HandGesture.FIST)
            run(150, effect, HandGesture.OPEN_PALM)
            // A hand that goes away takes its palm along, but what floats is still there for a moment.
            assertTrue("$effect $palm ${lights.shapeCount}", isAnythingShown())
            run(150, effect, gesture = null)
            assertFalse("$effect", isAnythingShown())
        }
    }

    @Test
    fun `fingers that touch join the orbs, and an open palm throws them`() {
        run(40, Effect.TWIN_ORBS, HandGesture.TWO_FINGERS)
        val apart = lights.shapeCount
        run(40, Effect.TWIN_ORBS, HandGesture.TWO_FINGERS, apart = 0.02f)
        assertTrue("$apart ${lights.shapeCount}", lights.shapeCount != apart)
        // The styles are only made ready so far.
        assertEquals(0f, camera.look?.amount)
        fun styles() = (1..100).mapNotNull {
            run(1, Effect.TWIN_ORBS, HandGesture.OPEN_PALM)
            camera.look?.takeIf { it.amount > 0f }?.style
        }.distinct()
        assertEquals(listOf(CameraLook.Style.INK, CameraLook.Style.BLAST), styles())
        // An open palm throws nothing by itself.
        run(90, Effect.TWIN_ORBS, gesture = null)
        assertEquals(emptyList<CameraLook.Style>(), styles())
    }

    @Test
    fun `another effect ends the style of a thrown orb at once`() {
        run(80, Effect.TWIN_ORBS, HandGesture.TWO_FINGERS, apart = 0.02f)
        run(15, Effect.TWIN_ORBS, HandGesture.OPEN_PALM)
        assertEquals(CameraLook.Style.INK, camera.look?.style)
        run(2, Effect.TIME_TWIST, HandGesture.OPEN_PALM)
        assertEquals(null, camera.look)
    }

    @Test
    fun `a dragon of fire and one of ice fly around the whole screen`() {
        val dragons = models.getValue(Effect.DRAGON)
        run(50, Effect.DRAGON, HandGesture.TWO_FINGERS)
        val fliers = dragons.filter { it.isShown }
        assertEquals(listOf("two_fingers_red", "two_fingers_jade"), fliers.map { it.part })
        assertTrue(fliers.first().colors.isEmpty() && fliers.last().colors.isNotEmpty())
        val ways = (1..180).map { run(1, Effect.DRAGON, HandGesture.TWO_FINGERS); fliers.map { it.head } }
        for (index in fliers.indices) {
            val way = ways.map { it[index].onScreen() }
            assertTrue(way.maxOf { it.x } - way.minOf { it.x } > space.width * 0.55f)
            assertTrue(way.maxOf { it.y } - way.minOf { it.y } > space.height * 0.55f)
            assertTrue(way.all { it.x in -space.width / 2..space.width / 2 && it.y in -space.height / 2..space.height / 2 })
        }
    }

    @Test
    fun `an egg hatches a dragon of either kind`() {
        val hatched = List(24) {
            run(30, Effect.DRAGON, HandGesture.FIST)
            run(20, Effect.DRAGON, HandGesture.OPEN_PALM)
            val dragon = models.getValue(Effect.DRAGON).single { it.isShown && it.part == "fist_dragon" }
            run(260, Effect.DRAGON, gesture = null)
            dragon.colors.isEmpty()
        }
        assertEquals(setOf(true, false), hatched.toSet())
    }

    @Test
    fun `a full batch ignores more shapes`() {
        val small = LightBatch(capacity = 5)
        repeat(9) { small.spot(0f, 0f, 1f, LightColor(1f, 1f, 1f), 1f) }
        assertEquals(5, small.shapeCount)
    }

    private companion object {
        const val STEP = 1 / 30f
    }
}
