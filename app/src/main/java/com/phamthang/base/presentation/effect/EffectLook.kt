package com.phamthang.base.presentation.effect

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.phamthang.base.R
import com.phamthang.base.domain.effect.Effect

@get:StringRes
val Effect.title: Int
    get() = when (this) {
        Effect.LIGHTNING -> R.string.effect_lightning
        Effect.ENERGY -> R.string.effect_energy
        Effect.STARS -> R.string.effect_stars
        Effect.MAGIC_CIRCLE -> R.string.effect_magic_circle
        Effect.FIRE -> R.string.effect_fire
        Effect.ICE -> R.string.effect_ice
        Effect.MUSIC -> R.string.effect_music
        Effect.SWORDS -> R.string.effect_swords
        Effect.WATER -> R.string.effect_water
        Effect.DRAGON -> R.string.effect_dragon
    }

@get:DrawableRes
val Effect.image: Int
    get() = when (this) {
        Effect.LIGHTNING -> R.drawable.img_effect_lightning
        Effect.ENERGY -> R.drawable.img_effect_energy
        Effect.STARS -> R.drawable.img_effect_stars
        Effect.MAGIC_CIRCLE -> R.drawable.img_effect_magic_circle
        Effect.FIRE -> R.drawable.img_effect_fire
        Effect.ICE -> R.drawable.img_effect_ice
        Effect.MUSIC -> R.drawable.img_effect_music
        Effect.SWORDS -> R.drawable.img_effect_swords
        Effect.WATER -> R.drawable.img_effect_water
        Effect.DRAGON -> R.drawable.img_effect_dragon
    }
