package com.example

import com.example.audio.AnalogTubeWarmth
import com.example.audio.BiquadFilter
import com.example.audio.DynamicDeEsser
import com.example.audio.NoiseGate
import com.example.audio.StudioCompressor
import com.example.audio.StudioFxBus
import com.example.audio.ThreeBandEq
import com.example.audio.faderToLinear
import com.example.audio.linearToMeterNorm
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MixerDspUnitTest {

    @Test
    fun dspChainProcessesBoundedAudioWithoutNaN() {
        val sr = 48000f
        val hpf = BiquadFilter(sr).apply { setHighPass(80f, 0.707f) }
        val eq = ThreeBandEq(sr).apply { update(2f, -1f, 3f) }
        val gate = NoiseGate(sr)
        val deEsser = DynamicDeEsser(sr)
        val comp = StudioCompressor(sr, ratio = 4f)
        val fx = StudioFxBus(48000)
        val warmth = AnalogTubeWarmth(sr)
        val limiter = StudioCompressor(sr, ratio = 20f, attackMs = 1f, releaseMs = 50f)

        for (i in 0 until 1024) {
            val input = if (i % 20 == 0) 0.8f else 0.15f
            var s = hpf.process(input)
            s = gate.process(s, true)
            s = eq.process(s)
            s = deEsser.process(s, 0.5f)
            s = comp.process(s, 0.6f)
            val (fxL, fxR) = fx.process(s * 0.3f, s * 0.2f)
            val warmL = warmth.processLeft(s + fxL, true)
            val outL = limiter.process(warmL, 1f, thresholdOverrideDb = -0.5f)
            assertFalse(outL.isNaN())
            assertFalse(fxR.isNaN())
            assertTrue(abs(outL) < 2.0f)
        }
    }

    @Test
    fun faderAndMeterTaperMatchStudioExpectations() {
        assertEquals(1.0f, faderToLinear(0.78f), 0.02f)
        assertEquals(0.0f, faderToLinear(0f), 0.001f)
        assertEquals(1.0f, linearToMeterNorm(1.0f), 0.01f)
        assertEquals(0.0f, linearToMeterNorm(0.0f), 0.01f)
    }

    @Test
    fun stereoCompressorHandlesOutOfPhaseSignalsAndFilterRecoversFromNaN() {
        val comp = StudioCompressor(48000f, ratio = 4f)
        val gain = comp.computeStereoGain(0.5f, -0.5f, 0.8f)
        assertTrue(gain.isFinite() && gain in 0.05f..2.0f)

        val filter = BiquadFilter(48000f).apply { setHighPass(80f, 0.707f) }
        val recovered = filter.process(Float.NaN)
        assertEquals(0f, recovered, 0.0001f)
        val next = filter.process(0.25f)
        assertTrue(next.isFinite())
    }
}
