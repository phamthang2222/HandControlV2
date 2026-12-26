package com.phamthang.base.engine.render.scene

import com.phamthang.base.domain.template.TemplateKind

/**
 * The scenes of Hand Tracking and Reverse Effects. [id] is the id of the template, and the name of
 * the shader in assets/scenes.
 *
 * @property rim color of the glowing edge of the frame between the hands
 * @property usesCamera true if the shader reads the camera image, which has to be copied for it
 * @property sprites name of a picture in assets/scenes that the shader reads
 */
enum class Scene(
    val id: String,
    val kind: TemplateKind,
    val rim: List<Float>,
    val usesCamera: Boolean = kind == TemplateKind.REVERSE_EFFECTS,
    val sprites: String? = null
) {
    GALAXY("galaxy", TemplateKind.HAND_TRACKING, listOf(0.50f, 0.62f, 1.00f)),
    MEADOW("meadow", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.70f, 0.38f)),
    AURORA("aurora", TemplateKind.HAND_TRACKING, listOf(0.25f, 1.00f, 0.75f)),
    OCEAN("ocean", TemplateKind.HAND_TRACKING, listOf(0.30f, 0.90f, 1.00f), sprites = "ocean.webp"),
    SAKURA("sakura", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.62f, 0.80f)),
    NEON_CITY("neon_city", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.32f, 0.78f)),
    CLOUD_SEA("cloud_sea", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.75f, 0.60f)),
    LANTERNS("lanterns", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.62f, 0.28f)),
    BLACK_HOLE("black_hole", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.58f, 0.28f), usesCamera = true),
    CRYSTAL_CAVE("crystal_cave", TemplateKind.HAND_TRACKING, listOf(0.62f, 0.52f, 1.00f), sprites = "crystal_cave.webp"),
    VOLCANO("volcano", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.42f, 0.16f)),
    AUTUMN_LAKE("autumn_lake", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.66f, 0.26f)),
    DUNES("dunes", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.72f, 0.45f)),
    FIREWORKS("fireworks", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.70f, 0.85f)),
    WINTER_VILLAGE("winter_village", TemplateKind.HAND_TRACKING, listOf(0.70f, 0.84f, 1.00f)),
    FIREFLY_FOREST("firefly_forest", TemplateKind.HAND_TRACKING, listOf(0.55f, 1.00f, 0.60f)),
    JELLYFISH("jellyfish", TemplateKind.HAND_TRACKING, listOf(0.72f, 0.55f, 1.00f)),
    KOI_POND("koi_pond", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.60f, 0.42f)),
    RINGED_PLANET("ringed_planet", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.66f, 0.72f)),
    LIGHTHOUSE("lighthouse", TemplateKind.HAND_TRACKING, listOf(1.00f, 0.88f, 0.55f)),

    FROST("frost", TemplateKind.REVERSE_EFFECTS, listOf(0.62f, 0.88f, 1.00f), sprites = "frost.webp"),
    RAIN("rain", TemplateKind.REVERSE_EFFECTS, listOf(0.50f, 0.75f, 1.00f)),
    INK("ink", TemplateKind.REVERSE_EFFECTS, listOf(0.80f, 0.30f, 0.20f)),
    KALEIDOSCOPE("kaleidoscope", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.82f, 0.55f)),
    STAINED_GLASS("stained_glass", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.76f, 0.36f)),
    STARRY_OIL("starry_oil", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.82f, 0.36f)),
    MANDALA("mandala", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.80f, 0.45f)),
    PETAL_STORM("petal_storm", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.58f, 0.70f)),
    UNDERWATER("underwater", TemplateKind.REVERSE_EFFECTS, listOf(0.40f, 1.00f, 0.95f)),
    PEARL_SILK("pearl_silk", TemplateKind.REVERSE_EFFECTS, listOf(0.95f, 0.85f, 1.00f)),
    FIRE_RING("fire_ring", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.55f, 0.18f)),
    HOLOGRAM("hologram", TemplateKind.REVERSE_EFFECTS, listOf(0.30f, 0.90f, 1.00f)),
    ORIGAMI("origami", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.78f, 0.70f)),
    JUNGLE("jungle", TemplateKind.REVERSE_EFFECTS, listOf(0.70f, 1.00f, 0.50f)),
    AGATE("agate", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.80f, 0.45f)),
    DIGITAL_RAIN("digital_rain", TemplateKind.REVERSE_EFFECTS, listOf(0.35f, 1.00f, 0.55f)),
    THUNDER("thunder", TemplateKind.REVERSE_EFFECTS, listOf(0.65f, 0.65f, 1.00f)),
    BUBBLES("bubbles", TemplateKind.REVERSE_EFFECTS, listOf(0.85f, 0.90f, 1.00f)),
    PEACOCK("peacock", TemplateKind.REVERSE_EFFECTS, listOf(0.30f, 1.00f, 0.80f)),
    BUTTERFLIES("butterflies", TemplateKind.REVERSE_EFFECTS, listOf(1.00f, 0.72f, 0.95f));

    companion object {
        fun of(id: String): Scene? = entries.find { it.id == id }
    }
}
