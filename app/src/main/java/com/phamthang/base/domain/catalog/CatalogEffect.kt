package com.phamthang.base.domain.catalog

import com.phamthang.base.domain.effect.Effect

/** The features that get their effects from the server. */
enum class Feature { EFFECT_CONTROL, HAND_TRACKING, REVERSE_EFFECTS }

/**
 * An effect as the server lists it.
 *
 * @property code tells the effects of one feature apart. Two features may use the same code.
 * @property names by language, such as "en"
 * @property thumbnail address of the picture in the lists
 * @property preview address of the picture on the preview screen, if the feature has one
 * @property files what has to be downloaded before the effect can be shown
 */
data class CatalogEffect(
    val feature: Feature,
    val code: String,
    val names: Map<String, String>,
    val thumbnail: String,
    val preview: String?,
    val look: SceneLook,
    val files: List<CatalogFile>
) {
    /** The name in [language], or else in English. */
    fun name(language: String): String = names[language] ?: names["en"] ?: code
}

/**
 * How a scene of Hand Tracking or Reverse Effects is drawn. Null leaves it to the app.
 *
 * @property rim red, green and blue of the glowing edge of the frame between the hands
 * @property usesCamera true if the shader reads the camera image, which has to be copied for it
 */
data class SceneLook(val rim: List<Float>?, val usesCamera: Boolean?)

enum class FileType { MODEL, SHADER, TEXTURE }

data class CatalogFile(val type: FileType, val url: String, val sizeBytes: Long, val sha256: String)

/** An effect of Effect Control. The server has its name, picture and model, the app has its [motion]. */
data class ControlEffect(val motion: Effect, val details: CatalogEffect)

/** The effects of Effect Control. Those that this version of the app cannot move are left out. */
fun List<CatalogEffect>.controlEffects(): List<ControlEffect> =
    filter { it.feature == Feature.EFFECT_CONTROL }.mapNotNull { details ->
        Effect.entries.find { it.name.lowercase() == details.code }?.let { ControlEffect(it, details) }
    }
