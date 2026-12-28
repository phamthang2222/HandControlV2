package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture

/** What it takes to show an effect. */
class EffectDesign(
    /** How many times [newForms] asks for a model. 0 for effects that bend the camera image instead. */
    val modelCount: Int,
    /** Creates the forms for one hand. */
    val newForms: (NewModel) -> Map<HandGesture, EffectForm>
) {
    /** True if the effect needs its Blender file, which comes from the server. */
    val hasModel: Boolean get() = modelCount > 0
}

val Effect.design: EffectDesign
    get() = when (this) {
        Effect.LIGHTNING -> EffectDesign(LIGHTNING_MODELS) { lightningForms(newModel = it) }
        Effect.ENERGY -> EffectDesign(ENERGY_MODELS) { energyForms(newModel = it) }
        Effect.STARS -> EffectDesign(STAR_MODELS) { starForms(newModel = it) }
        Effect.MAGIC_CIRCLE -> EffectDesign(CIRCLE_MODELS) { magicCircleForms(newModel = it) }
        Effect.FIRE -> EffectDesign(FIRE_MODELS) { fireForms(newModel = it) }
        Effect.ICE -> EffectDesign(ICE_MODELS) { iceForms(newModel = it) }
        Effect.MUSIC -> EffectDesign(MUSIC_MODELS) { musicForms(newModel = it) }
        Effect.SWORDS -> EffectDesign(SWORD_MODELS) { swordForms(newModel = it) }
        Effect.WATER -> EffectDesign(WATER_MODELS) { waterForms(newModel = it) }
        Effect.DRAGON -> EffectDesign(DRAGON_MODELS) { dragonForms(newModel = it) }
        Effect.HEARTS -> EffectDesign(HEART_MODELS) { heartForms(newModel = it) }
        Effect.BUTTERFLIES -> EffectDesign(BUTTERFLY_MODELS) { butterflyForms(newModel = it) }
        Effect.GEMS -> EffectDesign(GEM_MODELS) { gemForms(newModel = it) }
        Effect.PHOENIX -> EffectDesign(PHOENIX_MODELS) { phoenixForms(newModel = it) }
        Effect.SPACE -> EffectDesign(SPACE_MODELS) { spaceForms(newModel = it) }
        Effect.FOREST -> EffectDesign(FOREST_MODELS) { forestForms(newModel = it) }
        Effect.CYBER -> EffectDesign(CYBER_MODELS) { cyberForms(newModel = it) }
        Effect.FIREWORKS -> EffectDesign(FIREWORK_MODELS) { fireworkForms(newModel = it) }
        Effect.HALLOWEEN -> EffectDesign(HALLOWEEN_MODELS) { halloweenForms(newModel = it) }
        Effect.ARCADE -> EffectDesign(ARCADE_MODELS) { arcadeForms(newModel = it) }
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
private fun drawnDesign(newForms: () -> Map<HandGesture, EffectForm>) = EffectDesign(modelCount = 0) { newForms() }
