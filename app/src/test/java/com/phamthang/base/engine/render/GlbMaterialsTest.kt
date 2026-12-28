package com.phamthang.base.engine.render

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.domain.hand.Vec3
import com.phamthang.base.engine.render.effect.EffectModel
import com.phamthang.base.engine.render.effect.design
import com.phamthang.base.engine.render.effect.shared.Joint
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the real files, so an export that the app cannot use fails here and not on a phone. */
class GlbMaterialsTest {

    private val folder = File("../server/effects/effect_control")

    private val files = folder.walk().filter { it.extension == "glb" }.toList()

    private fun model(code: String) = File(folder, "$code/v1/model.glb")

    @Test
    fun `reads the emission that was set in Blender`() {
        val emission = GlbMaterials.readEmission(model("magic_circle").readBytes())
        assertEquals(setOf("gold", "amber", "paint"), emission.keys)
        assertEquals(2.2f, emission.getValue("gold"), 0.001f)
    }

    @Test
    fun `every material in every model glows`() {
        assertEquals(Effect.entries.count { it.design.hasModel }, files.size)
        for (file in files) {
            val emission = GlbMaterials.readEmission(file.readBytes())
            assertTrue(file.path, emission.isNotEmpty() && emission.values.all { it > 0f })
        }
    }

    @Test
    fun `every model has a shape for every gesture`() {
        for (file in files) {
            // The names of the objects are in the JSON at the start of the file.
            val text = file.readText(Charsets.ISO_8859_1)
            for (gesture in HandGesture.entries) {
                assertTrue("$file $gesture", "\"name\":\"${gesture.name.lowercase()}" in text)
            }
        }
    }

    @Test
    fun `every model has the parts that its effect asks for`() {
        val nothing = object : EffectModel {
            override fun show(
                center: Vec3, right: Vec3, up: Vec3, normal: Vec3, radius: Float, brightness: Float, phase: Float
            ) = Unit

            override fun showAlong(size: Float, brightness: Float, spine: (behindHead: Float) -> Joint) = Unit
            override fun hide() = Unit
        }
        for (effect in Effect.entries) {
            if (!effect.design.hasModel) continue
            val text = model(effect.name.lowercase()).readText(Charsets.ISO_8859_1)
            val parts = mutableSetOf<String>()
            effect.design.newForms { part -> nothing.also { parts += part } }
            for (part in parts) assertTrue("$effect $part", "\"name\":\"$part" in text)
        }
    }
}
