package com.talkingmilo.app.audio

import android.annotation.SuppressLint
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioRecord
import android.media.AudioTrack
import android.media.MediaRecorder
import android.os.SystemClock
import com.talkingmilo.app.domain.Settings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.atomic.AtomicBoolean

enum class VoicePhase { OFF, LISTENING, HEARING, PLAYING, ERROR }

/**
 * Record, transform and replay, all in RAM. Each session runs on its own thread, which
 * owns and releases its AudioRecord and AudioTrack. Call the public methods on the main thread.
 * The mic is not read while Milo is talking, so he cannot echo himself.
 */
class VoiceEngine(
    context: Context,
    private val settings: () -> Settings,
    private val onClipPlayed: () -> Unit,
) {
    private class Session(val pushToTalk: Boolean) {
        @Volatile var cancelled = false
        @Volatile var released = false
        lateinit var thread: Thread
    }

    private val audioManager = context.getSystemService(AudioManager::class.java)
    private var session: Session? = null

    @Volatile private var deafUntil = 0L

    private val _phase = MutableStateFlow(VoicePhase.OFF)
    val phase: StateFlow<VoicePhase> = _phase.asStateFlow()

    /** Lip-sync level 0..1. */
    private val _mouth = MutableStateFlow(0f)
    val mouth: StateFlow<Float> = _mouth.asStateFlow()

    /** Ignore the mic while a sound effect plays. */
    fun deafen(millis: Long) {
        deafUntil = maxOf(deafUntil, SystemClock.elapsedRealtime() + millis)
    }

    fun startListening() {
        val current = session
        // A live listening session, or one that failed, is left alone until stop().
        if (current != null && !current.pushToTalk) return
        if (current != null && current.thread.isAlive) return
        start(pushToTalk = false)
    }

    fun startPushToTalk() {
        stop()
        start(pushToTalk = true)
    }

    fun releasePushToTalk() {
        session?.takeIf { it.pushToTalk }?.released = true
    }

    fun stopListening() {
        if (session?.pushToTalk == false) stop()
    }

    fun stop() {
        val current = session ?: return
        session = null
        current.cancelled = true
        current.thread.join(500)
        _mouth.value = 0f
        _phase.value = VoicePhase.OFF
    }

    private fun start(pushToTalk: Boolean) {
        val next = Session(pushToTalk)
        session = next
        next.thread = Thread({ run(next) }, "milo-voice").also { it.start() }
    }

    private fun publish(s: Session, phase: VoicePhase) {
        if (!s.cancelled) _phase.value = phase
    }

    @SuppressLint("MissingPermission") // The caller starts sessions only once granted.
    private fun createRecord(): AudioRecord? = try {
        val min = AudioRecord.getMinBufferSize(RATE, AudioFormat.CHANNEL_IN_MONO, ENCODING)
        val record = AudioRecord(
            MediaRecorder.AudioSource.VOICE_RECOGNITION,
            RATE,
            AudioFormat.CHANNEL_IN_MONO,
            ENCODING,
            maxOf(min, FRAME * 2 * 8),
        )
        if (record.state == AudioRecord.STATE_INITIALIZED) record
        else {
            record.release()
            null
        }
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }

    private fun run(s: Session) {
        val record = createRecord() ?: return publish(s, VoicePhase.ERROR)
        try {
            record.startRecording()
            if (record.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                return publish(s, VoicePhase.ERROR)
            }
            if (s.pushToTalk) recordWhileHeld(s, record) else listen(s, record)
        } catch (_: IllegalStateException) {
            publish(s, VoicePhase.ERROR)
        } finally {
            record.release()
        }
    }

    private fun listen(s: Session, record: AudioRecord) {
        val capture = VoiceCapture(VadConfig(sampleRate = RATE))
        val frame = ShortArray(FRAME)
        publish(s, VoicePhase.LISTENING)
        while (!s.cancelled) {
            val read = record.read(frame, 0, frame.size)
            if (read < 0) return publish(s, VoicePhase.ERROR)
            if (read == 0) continue
            if (SystemClock.elapsedRealtime() < deafUntil) {
                capture.reset()
                publish(s, VoicePhase.LISTENING)
                continue
            }
            val clip = capture.accept(frame.copyOf(read))
            if (clip == null) {
                val hearing = capture.state != VadState.IDLE
                publish(s, if (hearing) VoicePhase.HEARING else VoicePhase.LISTENING)
                continue
            }
            record.stop()
            play(s, clip)
            if (s.cancelled) return
            record.startRecording()
            deafen(300) // Let the speaker tail die away.
            capture.onPlaybackFinished()
            publish(s, VoicePhase.LISTENING)
        }
    }

    private fun recordWhileHeld(s: Session, record: AudioRecord) {
        val clip = ShortArray(RATE * 10)
        var size = 0
        publish(s, VoicePhase.HEARING)
        while (!s.cancelled && !s.released && size < clip.size) {
            val read = record.read(clip, size, minOf(FRAME, clip.size - size))
            if (read < 0) return publish(s, VoicePhase.ERROR)
            size += read
        }
        record.stop()
        if (!s.cancelled && size > RATE / 5) play(s, clip.copyOf(size))
        publish(s, VoicePhase.OFF)
    }

    private fun play(s: Session, clip: ShortArray) {
        val current = settings()
        val pcm = VoiceProcessor.process(clip, RATE, current.filter, current.pitch)
        if (pcm.isEmpty()) return

        val focusLost = AtomicBoolean(false)

        val attributes = AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
            .build()
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK)
            .setAudioAttributes(attributes)
            .setOnAudioFocusChangeListener { if (it < 0) focusLost.set(true) }
            .build()
        // Another app (a phone call, say) has priority: stay quiet.
        if (audioManager.requestAudioFocus(request) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) return

        var track: AudioTrack? = null
        try {
            val bufferBytes = maxOf(
                AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, ENCODING),
                RATE / 5 * 2,
            )
            track = AudioTrack.Builder()
                .setAudioAttributes(attributes)
                .setAudioFormat(
                    AudioFormat.Builder()
                        .setEncoding(ENCODING)
                        .setSampleRate(RATE)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build(),
                )
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(bufferBytes)
                .build()
            // Trailing silence makes sure short clips fill the buffer and start.
            val padded = pcm.copyOf(pcm.size + track.bufferSizeInFrames)
            publish(s, VoicePhase.PLAYING)
            track.play()

            var written = 0
            var head = 0
            var lastProgress = SystemClock.elapsedRealtime()
            while (!s.cancelled && !focusLost.get() && head < pcm.size) {
                if (written < padded.size) {
                    val count = track.write(
                        padded, written, padded.size - written, AudioTrack.WRITE_NON_BLOCKING,
                    )
                    if (count < 0) break
                    written += count
                }
                // The playback head, not the write position, drives the mouth.
                val position = track.playbackHeadPosition
                if (position > head) {
                    head = position
                    lastProgress = SystemClock.elapsedRealtime()
                } else if (SystemClock.elapsedRealtime() - lastProgress > 1000) {
                    break
                }
                if (!s.cancelled) {
                    _mouth.value = (VoiceProcessor.rms(pcm, head, RATE / 40) * 4f).coerceAtMost(1f)
                }
                Thread.sleep(16)
            }
            if (!s.cancelled && !focusLost.get()) onClipPlayed()
        } catch (_: IllegalStateException) {
        } catch (_: IllegalArgumentException) {
        } catch (_: UnsupportedOperationException) {
        } finally {
            _mouth.value = 0f
            track?.release()
            audioManager.abandonAudioFocusRequest(request)
        }
    }

    private companion object {
        const val RATE = 16_000
        const val FRAME = RATE / 50
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
