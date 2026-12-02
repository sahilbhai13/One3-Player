package com.one3.player.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import com.one3.player.audio.One3AudioDspProcessor

/**
 * Shared singleton holding the single ExoPlayer & 64-bit Float DSP Engine
 * so both MainActivity UI and One3PlaybackService (background playback) share one clean audio path.
 */
object One3EngineHolder {
    val dspProcessor: One3AudioDspProcessor = One3AudioDspProcessor()

    @Volatile
    private var exoPlayer: ExoPlayer? = null

    @OptIn(UnstableApi::class)
    fun getOrCreatePlayer(context: Context): ExoPlayer {
        return exoPlayer ?: synchronized(this) {
            exoPlayer ?: run {
                val appContext = context.applicationContext
                val audioAttributes = AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build()

                // Generous buffer prevents underrun clicks/pops on 96/192 kHz Hi-Res & MKV streams
                val loadControl = DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        /* minBufferMs = */ 15_000,
                        /* maxBufferMs = */ 50_000,
                        /* bufferForPlaybackMs = */ 1_500,
                        /* bufferForPlaybackAfterRebufferMs = */ 3_000
                    )
                    .build()

                ExoPlayer.Builder(appContext, One3RenderersFactory(appContext, dspProcessor))
                    .setAudioAttributes(audioAttributes, true)
                    .setHandleAudioBecomingNoisy(true)
                    .setLoadControl(loadControl)
                    .build()
                    .also { exoPlayer = it }
            }
        }
    }
}
