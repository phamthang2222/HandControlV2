package com.phamthang.base.domain.sound

/** A piece of music to record with. [uri] tells where the music is. */
data class Sound(val id: String, val name: String, val uri: String)

interface SoundRepository {

    suspend fun loadSounds(): Result<List<Sound>>
}
