package com.phamthang.base.domain.sound

/** A piece of music to record with. */
data class Sound(val id: String, val name: String)

interface SoundRepository {

    suspend fun loadSounds(): Result<List<Sound>>
}
