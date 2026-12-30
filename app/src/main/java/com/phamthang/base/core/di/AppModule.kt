package com.phamthang.base.core.di

import android.content.Context
import android.os.Build
import android.os.Process
import android.util.Log
import com.phamthang.base.BuildConfig
import com.phamthang.base.data.catalog.CatalogApi
import com.phamthang.base.data.catalog.CatalogFolder
import com.phamthang.base.data.character.CharacterApi
import com.phamthang.base.data.character.CharacterFolder
import com.phamthang.base.data.network.RetryInterceptor
import com.phamthang.base.domain.hand.BackgroundThread
import com.phamthang.base.domain.hand.DeviceName
import com.phamthang.base.domain.hand.DiagnosticLogger
import com.phamthang.base.domain.hand.MonotonicClock
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import java.io.File
import java.util.concurrent.Executors
import javax.inject.Singleton
import okhttp3.Dispatcher
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory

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

    @Provides
    @Singleton
    fun provideHttpClient(logger: DiagnosticLogger): OkHttpClient = OkHttpClient.Builder()
        .addInterceptor(RetryInterceptor(logger))
        // All requests go to one server. Two hands can need ten characters at once.
        .dispatcher(Dispatcher().apply { maxRequestsPerHost = 10 })
        .build()

    @Provides
    @Singleton
    fun provideRetrofit(client: OkHttpClient): Retrofit = Retrofit.Builder()
        .client(client)
        .baseUrl(BuildConfig.EFFECT_SERVER)
        .addConverterFactory(GsonConverterFactory.create())
        .build()

    @Provides
    @Singleton
    fun provideCatalogApi(retrofit: Retrofit): CatalogApi = retrofit.create(CatalogApi::class.java)

    @Provides
    @Singleton
    fun provideCharacterApi(retrofit: Retrofit): CharacterApi = retrofit.create(CharacterApi::class.java)

    /** Not backed up, as everything in it can be downloaded again. */
    @Provides
    fun provideCatalogFolder(@ApplicationContext context: Context): CatalogFolder =
        CatalogFolder(File(context.noBackupFilesDir, "effects"))

    @Provides
    fun provideCharacterFolder(@ApplicationContext context: Context): CharacterFolder =
        CharacterFolder(File(context.noBackupFilesDir, "characters"))
}
