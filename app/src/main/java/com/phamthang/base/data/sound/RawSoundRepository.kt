package com.phamthang.base.data.sound

import android.content.ContentResolver
import android.content.Context
import com.phamthang.base.R
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.sound.SoundRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

/** The music that comes with the app, in res/raw. Every piece can be repeated without a gap. */
class RawSoundRepository @Inject constructor(
    @param:ApplicationContext private val context: Context
) : SoundRepository {

    override suspend fun loadSounds(): Result<List<Sound>> = Result.success(
        listOf(
            sound("magic_spark", "Magic Spark", R.raw.magic_spark),
            sound("thunder_drop", "Thunder Drop", R.raw.thunder_drop),
            sound("fire_phonk", "Fire Phonk", R.raw.fire_phonk),
            sound("ice_crystal", "Ice Crystal", R.raw.ice_crystal),
            sound("purple_void", "Purple Void", R.raw.purple_void),
            sound("dragon_drums", "Dragon Drums", R.raw.dragon_drums),
            sound("neon_wave", "Neon Wave", R.raw.neon_wave),
            sound("ocean_dream", "Ocean Dream", R.raw.ocean_dream),
            sound("cartoon_bounce", "Cartoon Bounce", R.raw.cartoon_bounce),
            sound("golden_goat", "Golden Goat", R.raw.golden_goat)
        )
    )

    private fun sound(id: String, name: String, resource: Int) = Sound(
        id = id,
        name = name,
        uri = "${ContentResolver.SCHEME_ANDROID_RESOURCE}://${context.packageName}/$resource"
    )
}
