package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture

/** What it takes to show an effect. */
class EffectDesign(
    /** Name of the Blender file without its extension, or null for effects that bend the camera image instead. */
    val file: String?,
    /** How many times [newForms] asks for a model. */
    val modelCount: Int,
    /** Creates the forms for one hand. */
    val newForms: (NewModel) -> Map<HandGesture, EffectForm>
)

val Effect.design: EffectDesign
    get() = when (this) {
        Effect.LIGHTNING -> EffectDesign("lightning", LIGHTNING_MODELS) { lightningForms(newModel = it) }
        Effect.ENERGY -> EffectDesign("energy", ENERGY_MODELS) { energyForms(newModel = it) }
        Effect.STARS -> EffectDesign("stars", STAR_MODELS) { starForms(newModel = it) }
        Effect.MAGIC_CIRCLE -> EffectDesign("magic_circle", CIRCLE_MODELS) { magicCircleForms(newModel = it) }
        Effect.FIRE -> EffectDesign("fire", FIRE_MODELS) { fireForms(newModel = it) }
        Effect.ICE -> EffectDesign("ice", ICE_MODELS) { iceForms(newModel = it) }
        Effect.MUSIC -> EffectDesign("music", MUSIC_MODELS) { musicForms(newModel = it) }
        Effect.SWORDS -> EffectDesign("swords", SWORD_MODELS) { swordForms(newModel = it) }
        Effect.WATER -> EffectDesign("water", WATER_MODELS) { waterForms(newModel = it) }
        Effect.DRAGON -> EffectDesign("dragon", DRAGON_MODELS) { dragonForms(newModel = it) }
        Effect.HEARTS -> EffectDesign("hearts", HEART_MODELS) { heartForms(newModel = it) }
        Effect.BUTTERFLIES -> EffectDesign("butterflies", BUTTERFLY_MODELS) { butterflyForms(newModel = it) }
        Effect.GEMS -> EffectDesign("gems", GEM_MODELS) { gemForms(newModel = it) }
        Effect.PHOENIX -> EffectDesign("phoenix", PHOENIX_MODELS) { phoenixForms(newModel = it) }
        Effect.SPACE -> EffectDesign("space", SPACE_MODELS) { spaceForms(newModel = it) }
        Effect.FOREST -> EffectDesign("forest", FOREST_MODELS) { forestForms(newModel = it) }
        Effect.CYBER -> EffectDesign("cyber", CYBER_MODELS) { cyberForms(newModel = it) }
        Effect.FIREWORKS -> EffectDesign("fireworks", FIREWORK_MODELS) { fireworkForms(newModel = it) }
        Effect.HALLOWEEN -> EffectDesign("halloween", HALLOWEEN_MODELS) { halloweenForms(newModel = it) }
        Effect.ARCADE -> EffectDesign("arcade", ARCADE_MODELS) { arcadeForms(newModel = it) }
        Effect.TWIN_ORBS -> drawnDesign { twinOrbForms() }
        Effect.TIME_TWIST -> drawnDesign { timeTwistForms() }
        Effect.BROKEN_GLASS -> drawnDesign { brokenGlassForms() }
        Effect.PUZZLE -> drawnDesign { puzzleForms() }
        Effect.FREEZE_FRAME -> drawnDesign { freezeFrameForms() }
        Effect.STAR_GATE -> drawnDesign { starGateForms() }
        Effect.TYPHOON -> drawnDesign { typhoonForms() }
        Effect.PRISM_BEAM -> drawnDesign { prismBeamForms() }
        Effect.DANDELION -> drawnDesign { dandelionForms() }
        Effect.NEON_CUT -> drawnDesign { neonCutForms() }
        Effect.MOON_WAVE -> drawnDesign { moonWaveForms() }
        Effect.INK_BLOOM -> drawnDesign { inkBloomForms() }
        Effect.SILK_DANCE -> drawnDesign { silkDanceForms() }
    }

/** An effect without a Blender file: it bends, cuts or darkens the camera image and draws with light. */
private fun drawnDesign(newForms: () -> Map<HandGesture, EffectForm>) = EffectDesign(file = null, modelCount = 0) { newForms() }
