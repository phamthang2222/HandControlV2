package com.phamthang.base.domain.template

/** The two features that frame an effect with both hands. */
enum class TemplateKind { HAND_TRACKING, REVERSE_EFFECTS }

/**
 * An effect of Hand Tracking or Reverse Effects, as the lists show it.
 *
 * @property thumbnail address of the picture in the lists
 * @property preview address of the picture on the preview screen
 */
data class Template(
    val id: String,
    val name: String,
    val thumbnail: String,
    val preview: String
)
