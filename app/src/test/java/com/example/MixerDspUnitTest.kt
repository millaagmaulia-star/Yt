package com.example

import com.example.audio.AnalogTubeWarmth
import com.example.audio.BiquadFilter
import com.example.audio.DynamicDeEsser
import com.example.audio.NoiseGate
import com.example.audio.SevenBandEq
import com.example.audio.StudioCompressor
import com.example.audio.StudioFxBus
import com.example.audio.StudioSubwooferProcessor
import com.example.audio.ThreeBandEq
import com.example.audio.VocalClaritySculpt
import com.example.audio.faderToLinear
import com.example.audio.gainKnobToLinear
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
        val gate = NoiseGate(sr)
        val sculpt = VocalClaritySculpt(sr)
        val eq = ThreeBandEq(sr).apply { update(2f, -1f, 3f) }
        val deEsser = DynamicDeEsser(sr)
        val comp = StudioCompressor(sr, ratio = 4f)
        val fx = StudioFxBus(48000)
        val warmth = AnalogTubeWarmth(sr)
        val limiter = StudioCompressor(sr, ratio = 20f, attackMs = 1f, releaseMs = 50f)

        for (i in 0 until 2048) {
            val input = if (i % 20 == 0) 0.8f else 0.15f
            var s = hpf.process(input)
            s = gate.process(s, true)
            s = sculpt.process(s)
            s = eq.process(s)
            s = deEsser.process(s, 0.5f)
            s = comp.process(s, 0.6f)
            fx.process(s * 0.3f, s * 0.2f)
            val warmL = warmth.processLeft(s + fx.outLeft, true)
            val warmR = warmth.processRight(s + fx.outRight, true)
            val limGain = limiter.computeStereoGain(warmL, warmR, 1f, thresholdOverrideDb = -0.5f)
            val outL = warmL * limGain
            val outR = warmR * limGain
            assertFalse(outL.isNaN())
            assertFalse(outR.isNaN())
            assertTrue(abs(outL) < 2.0f)
            assertTrue(abs(outR) < 2.0f)
        }
    }

    @Test
    fun stereoReverbSpreadsToLeftRightSidesWhileKeepingCenterClear() {
        val fx = StudioFxBus(48000)
        var midEnergy = 0.0
        var sideEnergy = 0.0

        // Feed an impulse + tone burst into reverb send (echo = 0) and inspect stereo bloom
        for (i in 0 until 8000) {
            val revIn = if (i in 0..400) 0.5f * kotlin.math.sin(i * 0.15f) else 0f
            fx.process(revIn, 0f)
            val l = fx.outLeft
            val r = fx.outRight
            val mid = (l + r) * 0.5
            val side = (l - r) * 0.5
            midEnergy += mid * mid
            sideEnergy += side * side
        }

        assertTrue("Expected audible stereo side energy", sideEnergy > 0.01)
        assertTrue(
            "Expected wide L/R side reverb ($sideEnergy) > center mid ($midEnergy)",
            sideEnergy > midEnergy
        )
    }

    @Test
    fun faderAndMeterTaperMatchStudioExpectations() {
        assertEquals(1.0f, gainKnobToLinear(1.0f), 0.01f)
        assertTrue(gainKnobToLinear(2.0f) > 7.5f)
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

        val limiter = StudioCompressor(48000f, ratio = 20f, attackMs = 1f, releaseMs = 50f)
        var linkedGain = 1f
        repeat(240) {
            linkedGain = limiter.computeStereoGain(0.95f, 0.1f, 1f, thresholdOverrideDb = -3f)
        }
        assertTrue(linkedGain.isFinite() && linkedGain < 1.0f)

        val filter = BiquadFilter(48000f).apply { setHighPass(80f, 0.707f) }
        val recovered = filter.process(Float.NaN)
        assertEquals(0f, recovered, 0.0001f)
        val next = filter.process(0.25f)
        assertTrue(next.isFinite())
    }

    @Test
    fun sevenBandEqBoostsAndCutsBandsWithoutNaN() {
        val eqFlat = SevenBandEq(48000f).apply { update(listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f)) }
        val eqBoosted = SevenBandEq(48000f).apply { update(listOf(-6f, -3f, 0f, 6f, 4f, 3f, 5f)) }

        var flatEnergy = 0.0
        var boostedEnergy = 0.0
        for (i in 0 until 2400) {
            // 1kHz test sine wave (matches band 3 = 1kHz +6dB boost)
            val s = 0.2f * kotlin.math.sin(2.0 * Math.PI * 1000.0 * i / 48000.0).toFloat()
            val yFlat = eqFlat.process(s)
            val yBoost = eqBoosted.process(s)
            assertTrue(yFlat.isFinite() && yBoost.isFinite())
            if (i > 400) {
                flatEnergy += yFlat * yFlat
                boostedEnergy += yBoost * yBoost
            }
        }
        assertTrue("Expected 1kHz +6dB boost ($boostedEnergy) > flat ($flatEnergy)", boostedEnergy > flatEnergy * 2.0)
    }

    @Test
    fun subwooferEnhancesLowEndWhenEnabledAndBypassesCleanlyWhenDisabled() {
        val subBypass = StudioSubwooferProcessor(48000f)
        val subActive = StudioSubwooferProcessor(48000f)

        var bypassEnergy = 0.0
        var activeEnergy = 0.0
        for (i in 0 until 2400) {
            val s = 0.25f * kotlin.math.sin(2.0 * Math.PI * 65.0 * i / 48000.0).toFloat()
            subBypass.process(s, s, enabled = false, level = 0.7f, cutoffHz = 95f)
            subActive.process(s, s, enabled = true, level = 0.7f, cutoffHz = 95f)

            assertTrue(subBypass.outLeft.isFinite() && subBypass.outRight.isFinite())
            assertTrue(subActive.outLeft.isFinite() && subActive.outRight.isFinite())
            assertFalse(subBypass.isSubActive)
            assertEquals(s, subBypass.outLeft, 0.0001f)

            if (i > 400) {
                bypassEnergy += subBypass.outLeft * subBypass.outLeft
                activeEnergy += subActive.outLeft * subActive.outLeft
            }
        }
        assertTrue(subActive.isSubActive)
        assertTrue("Expected subwoofer active energy ($activeEnergy) > bypass ($bypassEnergy)", activeEnergy > bypassEnergy * 1.4)
    }
}
