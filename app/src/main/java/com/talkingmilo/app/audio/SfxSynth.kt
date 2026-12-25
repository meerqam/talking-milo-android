package com.talkingmilo.app.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlin.random.Random

enum class Sfx { PURR, GIGGLE, SQUEAK, SNEEZE, GRUMBLE, CRUNCH, SLURP, BUBBLES, SNORE, YAWN, COIN }

/** Procedural sound effects, so the project ships without audio files. */
object SfxSynth {
    const val SAMPLE_RATE = 22_050

    fun generate(sfx: Sfx): ShortArray {
        val random = Random(sfx.ordinal + 7)
        return when (sfx) {
            Sfx.PURR -> render(1.2f) { t, p ->
                val flutter = abs(sin(PI * 26 * t))
                (wave(70.0 * t) * 0.6 + noise(random) * 0.15) * flutter * swell(p)
            }
            Sfx.GIGGLE -> render(0.8f) { t, p ->
                val syllable = (p * 5) % 1f
                wave(650.0 * t + 90.0 * syllable * syllable) * sin(PI * syllable) * 0.5
            }
            Sfx.SQUEAK -> render(0.25f) { t, p -> wave((700.0 + 900.0 * p) * t) * swell(p) * 0.6 }
            Sfx.SNEEZE -> render(0.6f) { t, p ->
                if (p < 0.5f) wave((400.0 + 500.0 * p) * t) * p * 0.8
                else noise(random) * (1.0 - p) * 1.4
            }
            Sfx.GRUMBLE -> render(0.5f) { t, p ->
                (wave((260.0 - 90.0 * p) * t) + wave((520.0 - 180.0 * p) * t) * 0.4) * swell(p) * 0.45
            }
            Sfx.CRUNCH -> render(1.0f) { _, p ->
                val bite = (p * 4) % 1f
                noise(random) * (if (bite < 0.35f) 1.0 - bite / 0.35 else 0.0) * 0.6
            }
            Sfx.SLURP -> render(1.0f) { t, p ->
                val lap = (p * 3) % 1f
                (wave((250.0 + 500.0 * lap) * t) * 0.35 + noise(random) * 0.2) * sin(PI * lap)
            }
            Sfx.BUBBLES -> render(1.4f) { t, p ->
                val pop = (p * 12) % 1f
                val base = 500.0 + ((p * 12).toInt() * 137) % 600
                wave((base + 500.0 * pop) * t) * sin(PI * pop) * 0.35
            }
            Sfx.SNORE -> render(2.0f) { t, p ->
                (wave(90.0 * t) * 0.3 + noise(random) * 0.25 * abs(sin(PI * 18 * t))) * swell(p)
            }
            Sfx.YAWN -> render(1.3f) { t, p ->
                wave((300.0 + 200.0 * sin(PI * p)) * t) * swell(p) * 0.4
            }
            Sfx.COIN -> render(0.3f) { t, p ->
                wave((if (p < 0.35f) 988.0 else 1319.0) * t) * (1.0 - p) * 0.4
            }
        }
    }

    /** [sample] gets the time in seconds and progress 0..1 and returns -1..1. */
    private fun render(seconds: Float, sample: (Double, Float) -> Double): ShortArray {
        val count = (seconds * SAMPLE_RATE).toInt()
        val fade = SAMPLE_RATE / 200
        return ShortArray(count) { i ->
            val edge = minOf(1.0, i.toDouble() / fade, (count - 1 - i).toDouble() / fade)
            val value = sample(i.toDouble() / SAMPLE_RATE, i.toFloat() / count) * edge
            (value.coerceIn(-1.0, 1.0) * 30000).toInt().toShort()
        }
    }

    private fun wave(cycles: Double) = sin(2 * PI * cycles)
    private fun swell(progress: Float) = sin(PI * progress)
    private fun noise(random: Random) = random.nextDouble() * 2 - 1
}
