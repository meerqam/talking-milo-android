package com.talkingmilo.app.audio

enum class VadState { IDLE, RECORDING, SILENCE_HOLD, PLAYBACK }

data class VadConfig(
    val sampleRate: Int = 16_000,
    val preRollMillis: Int = 300,
    val silenceMillis: Int = 1_200,
    val maxClipMillis: Int = 10_000,
    val minSpeechMillis: Int = 200,
    val minThreshold: Float = 0.02f,
    val maxThreshold: Float = 0.3f,
    val noiseMultiplier: Float = 3f,
    /** Consecutive loud frames needed to start, so a single click is ignored. */
    val startFrames: Int = 2,
)

/**
 * Voice activity detector that also collects the clip, entirely in memory.
 * Feed it frames with [accept]; it returns a clip when an utterance ends.
 */
class VoiceCapture(private val config: VadConfig = VadConfig()) {
    var state = VadState.IDLE
        private set

    private var noiseFloor = config.minThreshold / config.noiseMultiplier
    val threshold: Float
        get() = (noiseFloor * config.noiseMultiplier)
            .coerceIn(config.minThreshold, config.maxThreshold)

    private val preRoll = ArrayDeque<ShortArray>()
    private var preRollSize = 0
    private val clip = ArrayList<ShortArray>()
    private var clipSize = 0
    private var speechSize = 0
    private var silenceSize = 0
    private var loudRun = 0
    private var quietest = 1f

    private fun samples(millis: Int) = (config.sampleRate.toLong() * millis / 1000).toInt()

    fun accept(frame: ShortArray): ShortArray? {
        if (frame.isEmpty() || state == VadState.PLAYBACK) return null
        val level = VoiceProcessor.rms(frame)
        val loud = level > threshold

        if (state == VadState.IDLE) {
            addPreRoll(frame)
            if (!loud) {
                loudRun = 0
                noiseFloor = noiseFloor * 0.95f + level * 0.05f
                return null
            }
            if (++loudRun < config.startFrames) return null
            clip.addAll(preRoll)
            clipSize = preRollSize
            speechSize = loudRun * frame.size
            silenceSize = 0
            quietest = level
            clearPreRoll()
            state = VadState.RECORDING
        } else {
            clip.add(frame.copyOf())
            clipSize += frame.size
            quietest = minOf(quietest, level)
            if (loud) {
                speechSize += frame.size
                silenceSize = 0
                state = VadState.RECORDING
            } else {
                silenceSize += frame.size
                state = VadState.SILENCE_HOLD
            }
        }

        return when {
            clipSize >= samples(config.maxClipMillis) -> {
                // A clip that never paused is probably steady noise: adapt to it.
                noiseFloor = maxOf(noiseFloor, quietest)
                finish()
            }
            silenceSize >= samples(config.silenceMillis) -> finish()
            else -> null
        }
    }

    private fun finish(): ShortArray? {
        if (speechSize < samples(config.minSpeechMillis)) {
            reset()
            return null
        }
        // Keep a short tail of the trailing silence.
        val trim = (silenceSize - samples(200)).coerceAtLeast(0)
        val length = minOf(clipSize - trim, samples(config.maxClipMillis))
        val out = ShortArray(length)
        var position = 0
        for (frame in clip) {
            if (position >= length) break
            val count = minOf(frame.size, length - position)
            frame.copyInto(out, position, 0, count)
            position += count
        }
        reset()
        state = VadState.PLAYBACK
        return out
    }

    fun onPlaybackFinished() = reset()

    /** Drops any buffered audio. The learned noise floor is kept. */
    fun reset() {
        clip.clear()
        clipSize = 0
        speechSize = 0
        silenceSize = 0
        loudRun = 0
        clearPreRoll()
        state = VadState.IDLE
    }

    private fun addPreRoll(frame: ShortArray) {
        preRoll.addLast(frame.copyOf())
        preRollSize += frame.size
        while (preRollSize > samples(config.preRollMillis) && preRoll.size > 1) {
            preRollSize -= preRoll.removeFirst().size
        }
    }

    private fun clearPreRoll() {
        preRoll.clear()
        preRollSize = 0
    }
}
