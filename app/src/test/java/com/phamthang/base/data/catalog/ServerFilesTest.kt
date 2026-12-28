package com.phamthang.base.data.catalog

import com.google.gson.Gson
import com.phamthang.base.domain.catalog.FileType
import com.phamthang.base.domain.catalog.controlEffects
import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.template.TemplateKind
import com.phamthang.base.engine.render.effect.design
import com.phamthang.base.engine.render.scene.Scene
import java.io.File
import java.security.MessageDigest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Checks the folder "server", which has a copy of the server's list and files, against the app. */
class ServerFilesTest {

    private val folder = File("../server")
    private val effects = checkNotNull(
        Gson().fromJson(File(folder, "effects.json").readText(), CatalogDto::class.java).toEffects(appVersion = 100)
    )

    private fun local(url: String) = File(folder, url.removePrefix("https://example.com/"))

    @Test
    fun `every file in the list is there and unchanged`() {
        for (effect in effects) {
            assertTrue(effect.thumbnail, local(effect.thumbnail).isFile)
            effect.preview?.let { assertTrue(it, local(it).isFile) }
            for (file in effect.files) {
                val bytes = local(file.url).readBytes()
                assertEquals(file.url, file.sizeBytes, bytes.size.toLong())
                val sha256 = MessageDigest.getInstance("SHA-256").digest(bytes).joinToString("") { "%02x".format(it) }
                assertEquals(file.url, file.sha256, sha256)
            }
        }
    }

    @Test
    fun `every effect of the app is in the list, with a model if it needs one`() {
        val control = effects.controlEffects()
        assertEquals(Effect.entries, control.map { it.motion })
        for ((motion, details) in control) {
            assertEquals("$motion", motion.design.hasModel, details.files.any { it.type == FileType.MODEL })
        }
    }

    @Test
    fun `every template can be drawn`() {
        val templates = effects.filter { effect -> TemplateKind.entries.any { it.feature == effect.feature } }
        assertEquals(40, templates.size)
        for (template in templates) {
            val scene = Scene.of(template, template.files.associate { it.type to local(it.url) })
            assertNotNull(template.code, scene)
            assertNotNull(template.code, template.preview)
            // The app gives a scene its picture only if the shader asks for it.
            assertEquals(template.code, "uSprites" in scene?.shader?.readText().orEmpty(), scene?.sprites != null)
        }
    }
}
