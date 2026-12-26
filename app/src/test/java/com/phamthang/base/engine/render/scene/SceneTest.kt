package com.phamthang.base.engine.render.scene

import android.content.Context
import com.phamthang.base.data.template.TemplateRepositoryImpl
import com.phamthang.base.domain.template.TemplateKind
import io.mockk.every
import io.mockk.mockk
import java.io.File
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SceneTest {

    private val context = mockk<Context> { every { getString(any()) } returns "Name" }

    @Test
    fun `every template has a scene of its kind, and all its files`() = runTest {
        for (kind in TemplateKind.entries) {
            val templates = TemplateRepositoryImpl(context).loadTemplates(kind).getOrThrow()
            assertEquals(Scene.entries.filter { it.kind == kind }.map { it.id }, templates.map { it.id })
            assertEquals(10, templates.size)
            for (template in templates) {
                assertHasAsset("scenes/${template.id}.glsl")
                Scene.of(template.id)?.sprites?.let { assertHasAsset("scenes/$it") }
                for (picture in listOf(template.thumbnail, template.preview)) {
                    assertHasAsset(picture.removePrefix("file:///android_asset/"))
                }
            }
        }
    }

    private fun assertHasAsset(path: String) =
        assertTrue("$path is missing", File("src/main/assets/$path").isFile)
}
