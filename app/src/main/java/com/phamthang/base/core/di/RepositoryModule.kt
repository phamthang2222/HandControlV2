package com.phamthang.base.core.di

import com.phamthang.base.data.effect.EffectRepositoryImpl
import com.phamthang.base.data.hand.MediaPipeHandDetector
import com.phamthang.base.data.local.AppPreferencesImpl
import com.phamthang.base.data.video.VideoStoreImpl
import com.phamthang.base.domain.effect.EffectRepository
import com.phamthang.base.domain.hand.HandDetector
import com.phamthang.base.domain.preferences.AppPreferences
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

    // Not a singleton: every camera screen loads and closes its own model.
    @Binds
    abstract fun bindHandDetector(mediaPipeHandDetector: MediaPipeHandDetector): HandDetector
}
