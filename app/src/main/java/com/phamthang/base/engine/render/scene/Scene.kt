package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.catalog.CatalogEffect
import com.phamthang.base.domain.catalog.FileType
import com.phamthang.base.domain.template.TemplateKind
import java.io.File

/**
 * A scene of Hand Tracking or Reverse Effects.
 *
 * @property rim color of the glowing edge of the frame between the hands
 * @property usesCamera true if the shader reads the camera image, which has to be copied for it
 * @property shader file with the shader, which common.glsl in assets/scenes explains
 * @property sprites file with a picture that the shader reads
 */
data class Scene(
    val id: String,
    val kind: TemplateKind,
    val rim: List<Float>,
    val usesCamera: Boolean,
    val shader: File,
    val sprites: File?
) {
    companion object {
        private val WHITE = listOf(1f, 1f, 1f)

        /** Null if [effect] is not a scene, or if it came without a shader. */
        fun of(effect: CatalogEffect, files: Map<FileType, File>): Scene? {
            val kind = TemplateKind.entries.find { it.feature == effect.feature } ?: return null
            return Scene(
                id = effect.code,
                kind = kind,
                rim = effect.look.rim ?: WHITE,
                usesCamera = effect.look.usesCamera ?: (kind == TemplateKind.REVERSE_EFFECTS),
                shader = files[FileType.SHADER] ?: return null,
                sprites = files[FileType.TEXTURE]
            )
        }
    }
}
