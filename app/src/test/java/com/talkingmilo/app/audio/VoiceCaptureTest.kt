package com.talkingmilo.app.audio

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCaptureTest {
    // 20 ms frames at 16 kHz.
    private val loud = ShortArray(320) { if (it % 2 == 0) 8000 else -8000 }
    private val quiet = ShortArray(320)

    private fun VoiceCapture.feed(frame: ShortArray, count: Int): ShortArray? {
        repeat(count) { accept(frame)?.let { return it } }
        return null
    }

    @Test fun walksThroughAllStates() {
        val capture = VoiceCapture()
        assertNull(capture.feed(quiet, 20))
        assertEquals(VadState.IDLE, capture.state)
        capture.feed(loud, 20)
        assertEquals(VadState.RECORDING, capture.state)
        capture.feed(quiet, 10)
        assertEquals(VadState.SILENCE_HOLD, capture.state)
        capture.feed(loud, 1)
        assertEquals(VadState.RECORDING, capture.state)
        val clip = capture.feed(quiet, 100)
        assertNotNull(clip)
        assertEquals(VadState.PLAYBACK, capture.state)
        assertNull(capture.accept(loud))
        capture.onPlaybackFinished()
        assertEquals(VadState.IDLE, capture.state)
    }

    @Test fun endsAfterSilenceAndKeepsPreRoll() {
        val capture = VoiceCapture()
        capture.feed(quiet, 50)
        capture.feed(loud, 25)
        assertNull(capture.feed(quiet, 59))
        val clip = capture.feed(quiet, 1)!!
        // More than the 500 ms of speech (pre-roll and tail) but not the whole silence.
        assertTrue(clip.size > 25 * 320)
        assertTrue(clip.size < 55 * 320)
    }

    @Test fun cutsOffAtMaximumLength() {
        val capture = VoiceCapture()
        val clip = capture.feed(loud, 600)!!
        assertEquals(160_000, clip.size)
        assertEquals(VadState.PLAYBACK, capture.state)
    }

    @Test fun adaptsToSteadyNoise() {
        val hum = ShortArray(320) { if (it % 2 == 0) 1500 else -1500 }
        val capture = VoiceCapture()
        assertNotNull(capture.feed(hum, 600))
        capture.onPlaybackFinished()
        assertNull(capture.feed(hum, 600))
        assertEquals(VadState.IDLE, capture.state)
    }

    @Test fun ignoresClicks() {
        val capture = VoiceCapture()
        capture.feed(loud, 1)
        assertEquals(VadState.IDLE, capture.state)
        capture.feed(quiet, 1)
        capture.feed(loud, 3)
        assertNull(capture.feed(quiet, 100))
        assertEquals(VadState.IDLE, capture.state)
    }

    @Test fun emptyFrameIsSafe() {
        assertNull(VoiceCapture().accept(ShortArray(0)))
    }
}
