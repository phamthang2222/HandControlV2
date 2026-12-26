package com.phamthang.base.data.placeholder

import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.sound.SoundRepository
import javax.inject.Inject

/**
 * Stands in until there is music to choose from.
 *
 * To replace it, write another [SoundRepository] and bind that one in RepositoryModule.
 */
class PlaceholderSoundRepository @Inject constructor() : SoundRepository {

    override suspend fun loadSounds(): Result<List<Sound>> = Result.success(
        List(COUNT) { index -> Sound(id = "sound_$index", name = "Audio name ${index + 1}.mp3") }
    )

    private companion object {
        const val COUNT = 8
    }
}
