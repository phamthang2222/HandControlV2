package com.phamthang.base.engine.sound

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import com.phamthang.base.domain.sound.Sound

/** Plays the music of a camera screen. Use it on the main thread only, and [release] it at the end. */
class SoundPlayer(private val context: Context) {

    private var player: ExoPlayer? = null
    private var current: Sound? = null

    /** Gets [sound] ready, so that it starts without a delay. Null takes the music away. */
    fun load(sound: Sound?) {
        if (sound == current) return
        current = sound
        if (sound == null) {
            player?.stop()
            player?.clearMediaItems()
            return
        }
        val player = this.player ?: newPlayer().also { this.player = it }
        player.playWhenReady = false
        player.setMediaItem(MediaItem.fromUri(sound.uri))
        player.prepare()
    }

    /** Plays the music once, to hear what it is like. */
    fun playOnce() = play(Player.REPEAT_MODE_OFF)

    /** Plays the music from its start, over and over until [pause]. */
    fun playForRecording() = play(Player.REPEAT_MODE_ONE)

    private fun play(repeatMode: Int) {
        val player = player ?: return
        if (current == null) return
        player.repeatMode = repeatMode
        player.seekTo(0)
        player.play()
    }

    fun pause() {
        player?.pause()
    }

    fun release() {
        player?.release()
        player = null
        current = null
    }

    /** True when the music goes to headphones, so the microphone does not record it a second time. */
    fun isOnHeadphones(): Boolean {
        val audio = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        return audio.getDevices(AudioManager.GET_DEVICES_OUTPUTS).any { it.type in HEADPHONES }
    }

    @OptIn(UnstableApi::class)
    private fun newPlayer(): ExoPlayer = ExoPlayer.Builder(context)
        .setAudioAttributes(
            AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                .build(),
            /* handleAudioFocus= */ true
        )
        .setHandleAudioBecomingNoisy(true)
        .build()

    private companion object {
        val HEADPHONES = setOf(
            AudioDeviceInfo.TYPE_WIRED_HEADSET,
            AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
            AudioDeviceInfo.TYPE_USB_HEADSET,
            AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
            AudioDeviceInfo.TYPE_BLE_HEADSET
        )
    }
}
