package com.talkingmilo.app.audio

import com.talkingmilo.app.domain.VoiceFilter
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class VoiceProcessorTest {
    private val extreme = ShortArray(1600) { if (it % 2 == 0) Short.MAX_VALUE else Short.MIN_VALUE }

    @Test fun resampleChangesLength() {
        val input = ShortArray(1500)
        assertEquals(1000, VoiceProcessor.resample(input, 1.5f).size)
        assertEquals(2000, VoiceProcessor.resample(input, 0.75f).size)
    }

    @Test fun resampleInterpolatesWithoutOverflow() {
        val out = VoiceProcessor.resample(shortArrayOf(Short.MIN_VALUE, Short.MAX_VALUE), 0.5f)
        assertEquals(4, out.size)
        assertTrue(abs(out[1].toInt()) <= 1)
        assertEquals(Short.MAX_VALUE, out[3])
    }

    @Test fun ringModulationNeverGrowsTheSignal() {
        val out = VoiceProcessor.ringModulate(extreme, 16_000, 55f, 0.6f)
        assertEquals(extreme.size, out.size)
        for (i in out.indices) assertTrue(abs(out[i].toInt()) <= abs(extreme[i].toInt()))
    }

    @Test fun bitCrushClipsInsteadOfWrapping() {
        val out = VoiceProcessor.bitCrush(extreme, 7)
        assertEquals(Short.MAX_VALUE, out[0])
        assertEquals(Short.MIN_VALUE, out[1])
    }

    @Test fun normalizeRespectsGainCap() {
        val out = VoiceProcessor.normalize(shortArrayOf(100, -100))
        assertArrayEquals(shortArrayOf(400, -400), out)
    }

    @Test fun everyFilterHandlesEmptyAndFullScale() {
        for (filter in VoiceFilter.entries) {
            assertEquals(0, VoiceProcessor.process(ShortArray(0), 16_000, filter, 1f).size)
            val out = VoiceProcessor.process(extreme, 16_000, filter, 1f)
            assertEquals((extreme.size / filter.basePitch).toInt(), out.size)
        }
    }

    @Test fun rmsIsBoundsSafe() {
        assertEquals(0f, VoiceProcessor.rms(ShortArray(0)), 0f)
        assertEquals(0f, VoiceProcessor.rms(extreme, 5000, 100), 0f)
        assertEquals(1f, VoiceProcessor.rms(extreme, 0, Int.MAX_VALUE), 0.001f)
    }

    @Test fun everySoundEffectIsAudibleAndFadesOut() {
        for (sfx in Sfx.entries) {
            val pcm = SfxSynth.generate(sfx)
            assertTrue(sfx.name, pcm.any { abs(it.toInt()) > 1000 })
            assertEquals(sfx.name, 0.toShort(), pcm.first())
            assertEquals(sfx.name, 0.toShort(), pcm.last())
        }
    }
}
