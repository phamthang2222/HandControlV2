package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture
import com.phamthang.base.engine.render.effect.art.MUSIC_MODELS
import com.phamthang.base.engine.render.effect.art.inkBloomForms
import com.phamthang.base.engine.render.effect.art.musicForms
import com.phamthang.base.engine.render.effect.art.silkDanceForms
import com.phamthang.base.engine.render.effect.cosmos.SPACE_MODELS
import com.phamthang.base.engine.render.effect.cosmos.STAR_MODELS
import com.phamthang.base.engine.render.effect.cosmos.moonWaveForms
import com.phamthang.base.engine.render.effect.cosmos.spaceForms
import com.phamthang.base.engine.render.effect.cosmos.starForms
import com.phamthang.base.engine.render.effect.cosmos.starGateForms
import com.phamthang.base.engine.render.effect.creature.BUTTERFLY_MODELS
import com.phamthang.base.engine.render.effect.creature.DRAGON_MODELS
import com.phamthang.base.engine.render.effect.creature.PHOENIX_MODELS
import com.phamthang.base.engine.render.effect.creature.butterflyForms
import com.phamthang.base.engine.render.effect.creature.dragonForms
import com.phamthang.base.engine.render.effect.creature.phoenixForms
import com.phamthang.base.engine.render.effect.element.FIRE_MODELS
import com.phamthang.base.engine.render.effect.element.ICE_MODELS
import com.phamthang.base.engine.render.effect.element.LIGHTNING_MODELS
import com.phamthang.base.engine.render.effect.element.WATER_MODELS
import com.phamthang.base.engine.render.effect.element.fireForms
import com.phamthang.base.engine.render.effect.element.iceForms
import com.phamthang.base.engine.render.effect.element.lightningForms
import com.phamthang.base.engine.render.effect.element.typhoonForms
import com.phamthang.base.engine.render.effect.element.waterForms
import com.phamthang.base.engine.render.effect.illusion.brokenGlassForms
import com.phamthang.base.engine.render.effect.illusion.freezeFrameForms
import com.phamthang.base.engine.render.effect.illusion.puzzleForms
import com.phamthang.base.engine.render.effect.illusion.timeTwistForms
import com.phamthang.base.engine.render.effect.magic.CIRCLE_MODELS
import com.phamthang.base.engine.render.effect.magic.ENERGY_MODELS
import com.phamthang.base.engine.render.effect.magic.SWORD_MODELS
import com.phamthang.base.engine.render.effect.magic.energyForms
import com.phamthang.base.engine.render.effect.magic.magicCircleForms
import com.phamthang.base.engine.render.effect.magic.swordForms
import com.phamthang.base.engine.render.effect.magic.twinOrbForms
import com.phamthang.base.engine.render.effect.nature.FOREST_MODELS
import com.phamthang.base.engine.render.effect.nature.GEM_MODELS
import com.phamthang.base.engine.render.effect.nature.dandelionForms
import com.phamthang.base.engine.render.effect.nature.forestForms
import com.phamthang.base.engine.render.effect.nature.gemForms
import com.phamthang.base.engine.render.effect.party.FIREWORK_MODELS
import com.phamthang.base.engine.render.effect.party.GOLDEN_GOAT_MODELS
import com.phamthang.base.engine.render.effect.party.HALLOWEEN_MODELS
import com.phamthang.base.engine.render.effect.party.HEART_MODELS
import com.phamthang.base.engine.render.effect.party.fireworkForms
import com.phamthang.base.engine.render.effect.party.goldenGoatForms
import com.phamthang.base.engine.render.effect.party.halloweenForms
import com.phamthang.base.engine.render.effect.party.heartForms
import com.phamthang.base.engine.render.effect.tech.ARCADE_MODELS
import com.phamthang.base.engine.render.effect.tech.CYBER_MODELS
import com.phamthang.base.engine.render.effect.tech.arcadeForms
import com.phamthang.base.engine.render.effect.tech.cyberForms
import com.phamthang.base.engine.render.effect.tech.neonCutForms
import com.phamthang.base.engine.render.effect.tech.prismBeamForms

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
        Effect.GOLDEN_GOAT -> EffectDesign(GOLDEN_GOAT_MODELS) { goldenGoatForms(newModel = it) }
    }

/** An effect without a Blender file: it bends, cuts or darkens the camera image and draws with light. */
private fun drawnDesign(newForms: () -> Map<HandGesture, EffectForm>) = EffectDesign(modelCount = 0) { newForms() }
