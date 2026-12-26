package com.phamthang.base.core.di

import android.os.SystemClock
import android.util.Log
import com.phamthang.base.BuildConfig
import com.phamthang.base.domain.hand.DiagnosticLogger
import com.phamthang.base.domain.hand.MonotonicClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideMonotonicClock(): MonotonicClock = MonotonicClock(SystemClock::uptimeMillis)

    @Provides
    @Singleton
    fun provideDiagnosticLogger(): DiagnosticLogger = object : DiagnosticLogger {
        override fun info(tag: String, message: String) {
            if (BuildConfig.DEBUG) Log.i(tag, message)
        }

        override fun error(tag: String, message: String, cause: Throwable) {
            Log.e(tag, message, cause)
        }
    }
}
