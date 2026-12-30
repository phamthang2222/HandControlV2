package com.phamthang.base.data.sound

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.SystemClock
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.phamthang.base.domain.sound.Mix
import com.phamthang.base.domain.sound.Sound
import com.phamthang.base.domain.sound.SoundMixer
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.ProducerScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext

/** [SoundMixer] on top of Media3. The pictures are copied as they are, only the sound is encoded. */
@OptIn(UnstableApi::class)
class Media3SoundMixer @Inject constructor(
    @param:ApplicationContext private val context: Context
) : SoundMixer {

    override fun mix(video: File, sound: Sound): Flow<Mix> = channelFlow {
        val output = File(video.parentFile, "${video.nameWithoutExtension}_music.${video.extension}")
        val start = SystemClock.elapsedRealtime()
        try {
            val hasVoice = withContext(Dispatchers.IO) { hasAudio(video) }
            // Transformer reports to the thread that it was started on, and works on its own.
            withContext(Dispatchers.Main) {
                val transformer = Transformer.Builder(context).setAudioMimeType(MimeTypes.AUDIO_AAC).build()
                val progress = launch { reportProgress(transformer) }
                try {
                    transformer.export(composition(video, sound, hasVoice), output)
                } finally {
                    progress.cancel()
                }
            }
            Log.d(TAG, "Added the music in ${SystemClock.elapsedRealtime() - start} ms")
            video.delete()
            send(Mix.Ready(output))
        } catch (e: CancellationException) {
            output.delete()
            throw e
        } catch (e: Exception) {
            output.delete()
            send(Mix.Failed(e))
        }
    }

    private suspend fun ProducerScope<Mix>.reportProgress(transformer: Transformer) {
        val holder = ProgressHolder()
        while (true) {
            if (transformer.getProgress(holder) == Transformer.PROGRESS_STATE_AVAILABLE) {
                send(Mix.Running(holder.progress))
            }
            delay(PROGRESS_INTERVAL)
        }
    }

    private fun hasAudio(video: File): Boolean {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(video.path)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) != null
        } finally {
            retriever.release()
        }
    }

    private fun composition(video: File, sound: Sound, hasVoice: Boolean): Composition {
        val pictures = EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(video)))
            .setRemoveAudio(!hasVoice)
            .setEffects(volume(FULL_VOLUME))
            .build()
        val music = EditedMediaItem.Builder(MediaItem.fromUri(sound.uri))
            .setEffects(volume(if (hasVoice) VOLUME_UNDER_VOICE else FULL_VOLUME))
            .build()
        return Composition.Builder(
            EditedMediaItemSequence.Builder(pictures).build(),
            // Starts over until the video ends.
            EditedMediaItemSequence.Builder(music).setIsLooping(true).build()
        ).setTransmuxVideo(true).build()
    }

    /** Also turns the microphone's single channel into two, or the music would lose its stereo. */
    private fun volume(volume: Float): Effects {
        val mixing = ChannelMixingAudioProcessor()
        for (channels in 1..STEREO) {
            mixing.putChannelMixingMatrix(
                ChannelMixingMatrix.createForConstantGain(channels, STEREO).scaleBy(volume)
            )
        }
        return Effects(listOf<AudioProcessor>(mixing), emptyList())
    }

    private suspend fun Transformer.export(composition: Composition, output: File) =
        suspendCancellableCoroutine { continuation ->
            addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    if (continuation.isActive) continuation.resume(Unit)
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    if (continuation.isActive) continuation.resumeWithException(exportException)
                }
            })
            // The screen's scope is cancelled on the main thread, where cancel() has to be called.
            continuation.invokeOnCancellation { cancel() }
            start(composition, output.path)
        }

    private companion object {
        const val TAG = "SoundMixer"
        const val PROGRESS_INTERVAL = 100L
        const val STEREO = 2
        const val FULL_VOLUME = 1f
        const val VOLUME_UNDER_VOICE = 0.4f
    }
}
