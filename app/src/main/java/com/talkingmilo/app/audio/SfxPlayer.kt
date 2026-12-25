package com.talkingmilo.app.audio

import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioTrack
import android.os.Handler
import android.os.Looper

/** Plays the synthesized effects. Main thread only. */
class SfxPlayer {
    private val cache = HashMap<Sfx, ShortArray>()
    private val active = HashMap<Sfx, AudioTrack>()
    private val handler = Handler(Looper.getMainLooper())

    /** Returns how long the effect lasts, or 0 if nothing played. */
    fun play(sfx: Sfx): Long {
        if (sfx in active) return 0
        val pcm = cache.getOrPut(sfx) { SfxSynth.generate(sfx) }
        var track: AudioTrack? = null
        return try {
            track = AudioTrack.Builder()
                .setAudioAttributes(
                    AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_GAME)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                        .build(),
                )
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setSampleRate(SfxSynth.SAMPLE_RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STATIC)
                .setBufferSizeInBytes(pcm.size * 2)
                .build()
            track.write(pcm, 0, pcm.size)
            track.play()
            active[sfx] = track
            val millis = pcm.size * 1000L / SfxSynth.SAMPLE_RATE
            handler.postDelayed({ active.remove(sfx)?.release() }, millis + 150)
            millis
        } catch (_: IllegalStateException) {
            track?.release()
            0
        } catch (_: UnsupportedOperationException) {
            track?.release()
            0
        }
    }

    fun releaseAll() {
        handler.removeCallbacksAndMessages(null)
        active.values.forEach { it.release() }
        active.clear()
    }
}
