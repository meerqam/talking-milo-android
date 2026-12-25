package com.talkingmilo.app.audio

import com.talkingmilo.app.domain.VoiceFilter
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

/** 16-bit mono PCM effects. Pure functions that never modify their input. */
object VoiceProcessor {

    fun process(input: ShortArray, sampleRate: Int, filter: VoiceFilter, pitch: Float): ShortArray {
        val shifted = resample(input, filter.basePitch * pitch.coerceIn(0.8f, 1.2f))
        val voiced =
            if (filter == VoiceFilter.ROBOT) bitCrush(ringModulate(shifted, sampleRate, 55f, 0.6f), 7)
            else shifted
        return normalize(voiced)
    }

    /** Linear-interpolation resampling. factor > 1 is higher and shorter. */
    fun resample(input: ShortArray, factor: Float): ShortArray {
        require(factor > 0f) { "factor must be positive" }
        if (input.isEmpty()) return ShortArray(0)
        val length = (input.size / factor).toInt()
        return ShortArray(length) { i ->
            val position = i * factor.toDouble()
            val index = position.toInt().coerceAtMost(input.lastIndex)
            val next = (index + 1).coerceAtMost(input.lastIndex)
            val fraction = position - index
            clip(input[index] + (input[next] - input[index]) * fraction)
        }
    }

    fun ringModulate(input: ShortArray, sampleRate: Int, carrierHz: Float, mix: Float): ShortArray =
        ShortArray(input.size) { i ->
            val carrier = sin(2.0 * PI * carrierHz * i / sampleRate)
            clip(input[i] * ((1.0 - mix) + mix * carrier))
        }

    fun bitCrush(input: ShortArray, bits: Int): ShortArray {
        require(bits in 1..16)
        val step = 1 shl (16 - bits)
        return ShortArray(input.size) { i ->
            clip(((input[i].toDouble() / step).roundToInt() * step).toDouble())
        }
    }

    /** Lifts quiet recordings, with a gain cap so room noise is not blown up. */
    fun normalize(input: ShortArray, targetPeak: Int = 29000, maxGain: Float = 4f): ShortArray {
        var peak = 0
        for (sample in input) peak = maxOf(peak, abs(sample.toInt()))
        if (peak == 0) return input.copyOf()
        val gain = minOf(targetPeak.toFloat() / peak, maxGain)
        return ShortArray(input.size) { i -> clip((input[i] * gain).toDouble()) }
    }

    /** RMS of a window, scaled to 0..1. */
    fun rms(samples: ShortArray, offset: Int = 0, length: Int = samples.size): Float {
        val start = offset.coerceIn(0, samples.size)
        val end = (start.toLong() + length).coerceIn(start.toLong(), samples.size.toLong()).toInt()
        if (end == start) return 0f
        var sum = 0.0
        for (i in start until end) {
            val v = samples[i] / 32768.0
            sum += v * v
        }
        return sqrt(sum / (end - start)).toFloat()
    }

    private fun clip(value: Double): Short =
        value.coerceIn(Short.MIN_VALUE.toDouble(), Short.MAX_VALUE.toDouble()).roundToInt().toShort()
}
