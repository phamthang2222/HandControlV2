package com.phamthang.base.core.di

import com.phamthang.base.data.collection.CollectionRepositoryImpl
import com.phamthang.base.data.effect.EffectRepositoryImpl
import com.phamthang.base.data.hand.MediaPipeHandDetector
import com.phamthang.base.data.local.AppPreferencesImpl
import com.phamthang.base.data.placeholder.PlaceholderCharacterRepository
import com.phamthang.base.data.placeholder.PlaceholderSoundRepository
import com.phamthang.base.data.placeholder.PlaceholderTemplateRepository
import com.phamthang.base.data.video.VideoStoreImpl
import com.phamthang.base.domain.character.CharacterRepository
import com.phamthang.base.domain.collection.CollectionRepository
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.HandDetector
import com.phamthang.base.domain.preferences.AppPreferences
import com.phamthang.base.domain.sound.SoundRepository
import com.phamthang.base.domain.template.TemplateRepository
import com.phamthang.base.domain.video.VideoStore
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class RepositoryModule {

    @Binds
    @Singleton
    abstract fun bindVideoStore(videoStoreImpl: VideoStoreImpl): VideoStore

    @Binds
    @Singleton
    abstract fun bindEffectRepository(
        effectRepositoryImpl: EffectRepositoryImpl
    ): EffectRepository

    @Binds
    @Singleton
    abstract fun bindAppPreferences(
        appPreferencesImpl: AppPreferencesImpl
    ): AppPreferences

    @Binds
    @Singleton
    abstract fun bindCollectionRepository(
        collectionRepositoryImpl: CollectionRepositoryImpl
    ): CollectionRepository

    @Binds
    @Singleton
    abstract fun bindTemplateRepository(
        placeholderTemplateRepository: PlaceholderTemplateRepository
    ): TemplateRepository

    @Binds
    @Singleton
    abstract fun bindCharacterRepository(
        placeholderCharacterRepository: PlaceholderCharacterRepository
    ): CharacterRepository

    @Binds
    @Singleton
    abstract fun bindSoundRepository(
        placeholderSoundRepository: PlaceholderSoundRepository
    ): SoundRepository

    // Not a singleton: every camera screen loads and closes its own model.
    @Binds
    abstract fun bindHandDetector(mediaPipeHandDetector: MediaPipeHandDetector): HandDetector
}
