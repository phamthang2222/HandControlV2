package com.phamthang.base.engine.render.effect

import com.phamthang.base.domain.effect.Effect
import com.phamthang.base.domain.hand.HandGesture

/** What it takes to show an effect. */
class EffectDesign(
    /** Name of the Blender file, without its extension. */
    val file: String,
    /** How many times [newForms] asks for a model. */
    val modelCount: Int,
    /** How much darker the camera image gets while a fist is held, from 0 to 1. */
    val fistDarkness: Float = 0f,
    /** Creates the forms for one hand. */
    val newForms: (NewModel) -> Map<HandGesture, EffectForm>
)

val Effect.design: EffectDesign
    get() = when (this) {
        Effect.LIGHTNING -> EffectDesign("lightning", LIGHTNING_MODELS, fistDarkness = 0.45f) {
            lightningForms(newModel = it)
        }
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
        Effect.SPACE -> EffectDesign("space", SPACE_MODELS, fistDarkness = 0.6f) {
            spaceForms(newModel = it)
        }
        Effect.FOREST -> EffectDesign("forest", FOREST_MODELS) { forestForms(newModel = it) }
        Effect.CYBER -> EffectDesign("cyber", CYBER_MODELS) { cyberForms(newModel = it) }
        Effect.FIREWORKS -> EffectDesign("fireworks", FIREWORK_MODELS) { fireworkForms(newModel = it) }
        Effect.HALLOWEEN -> EffectDesign("halloween", HALLOWEEN_MODELS) { halloweenForms(newModel = it) }
        Effect.ARCADE -> EffectDesign("arcade", ARCADE_MODELS) { arcadeForms(newModel = it) }
    }
