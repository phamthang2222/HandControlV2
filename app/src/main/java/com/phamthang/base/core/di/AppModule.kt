package com.phamthang.base.core.di

import android.os.Build
import android.os.Process
import android.util.Log
import com.phamthang.base.BuildConfig
import com.phamthang.base.domain.hand.BackgroundThread
import com.phamthang.base.domain.hand.DeviceName
import com.phamthang.base.domain.hand.DiagnosticLogger
import com.phamthang.base.domain.hand.MonotonicClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import java.util.concurrent.Executors
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideMonotonicClock(): MonotonicClock = MonotonicClock(System::nanoTime)

    /** Not a singleton: every camera screen has its own and closes it. */
    @Provides
    fun provideBackgroundThread(): BackgroundThread = object : BackgroundThread {
        private val executor = Executors.newSingleThreadExecutor { Thread(it, "hand-detection") }

        override fun run(task: () -> Unit) = executor.execute(task)

        override fun close() = executor.shutdown()
    }

    @Provides
    @Singleton
    fun provideDeviceName(): DeviceName = DeviceName(
        "${Build.MANUFACTURER} ${Build.MODEL}, chip ${Build.HARDWARE}, " +
            "${Runtime.getRuntime().availableProcessors()} cores, ${if (Process.is64Bit()) 64 else 32}-bit, Android ${Build.VERSION.RELEASE}"
    )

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
