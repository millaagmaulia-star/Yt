package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Direct Form II Transposed Biquad IIR Filter.
 * Zero-allocation during process() with NaN/Inf self-healing for glitch-free real-time studio audio.
 */
class BiquadFilter(private val sampleRate: Float = 48000f) {
    private var b0 = 1f
    private var b1 = 0f
    private var b2 = 0f
    private var a1 = 0f
    private var a2 = 0f

    private var z1 = 0f
    private var z2 = 0f

    fun reset() {
        z1 = 0f
        z2 = 0f
    }

    fun setHighPass(freq: Float, q: Float = 0.707f) {
        val w0 = (2.0 * PI * freq.coerceIn(20f, sampleRate * 0.45f) / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * q)
        val a0 = 1f + alpha

        b0 = ((1f + cosW0) * 0.5f) / a0
        b1 = -(1f + cosW0) / a0
        b2 = ((1f + cosW0) * 0.5f) / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha) / a0
    }

    fun setLowPass(freq: Float, q: Float = 0.707f) {
        val w0 = (2.0 * PI * freq.coerceIn(40f, sampleRate * 0.45f) / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * q)
        val a0 = 1f + alpha

        b0 = ((1f - cosW0) * 0.5f) / a0
        b1 = (1f - cosW0) / a0
        b2 = ((1f - cosW0) * 0.5f) / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha) / a0
    }

    fun setLowShelf(freq: Float, gainDb: Float, slope: Float = 0.9f) {
        if (abs(gainDb) < 0.05f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha

        val a0 = (a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2f * a * ((a - 1f) - (a + 1f) * cosW0)) / a0
        b2 = (a * ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2f * ((a - 1f) + (a + 1f) * cosW0)) / a0
        a2 = ((a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun setHighShelf(freq: Float, gainDb: Float, slope: Float = 0.9f) {
        if (abs(gainDb) < 0.05f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / 2f * sqrt((a + 1f / a) * (1f / slope - 1f) + 2f)
        val twoSqrtAAlpha = 2f * sqrt(a) * alpha

        val a0 = (a + 1f) - (a - 1f) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1f) + (a - 1f) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (-2f * a * ((a - 1f) + (a + 1f) * cosW0)) / a0
        b2 = (a * ((a + 1f) + (a - 1f) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (2f * ((a - 1f) - (a + 1f) * cosW0)) / a0
        a2 = ((a + 1f) - (a - 1f) * cosW0 - twoSqrtAAlpha) / a0
    }

    fun setPeaking(freq: Float, gainDb: Float, q: Float = 1.2f) {
        if (abs(gainDb) < 0.05f) {
            setBypass()
            return
        }
        val a = 10f.pow(gainDb / 40f)
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * q)

        val a0 = 1f + alpha / a
        b0 = (1f + alpha * a) / a0
        b1 = (-2f * cosW0) / a0
        b2 = (1f - alpha * a) / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha / a) / a0
    }

    fun setBandPass(freq: Float, q: Float = 2.0f) {
        val w0 = (2.0 * PI * freq / sampleRate).toFloat()
        val cosW0 = cos(w0)
        val alpha = sin(w0) / (2f * q)
        val a0 = 1f + alpha
        b0 = alpha / a0
        b1 = 0f
        b2 = -alpha / a0
        a1 = (-2f * cosW0) / a0
        a2 = (1f - alpha) / a0
    }

    private fun setBypass() {
        b0 = 1f
        b1 = 0f
        b2 = 0f
        a1 = 0f
        a2 = 0f
    }

    fun process(input: Float): Float {
        val out = input * b0 + z1
        if (!out.isFinite()) {
            reset()
            return 0f
        }
        z1 = input * b1 - a1 * out + z2
        z2 = input * b2 - a2 * out
        return out
    }
}

class ThreeBandEq(private val sampleRate: Float = 48000f) {
    private val low = BiquadFilter(sampleRate)
    private val mid = BiquadFilter(sampleRate)
    private val high = BiquadFilter(sampleRate)

    private var lastLow = Float.NaN
    private var lastMid = Float.NaN
    private var lastHigh = Float.NaN

    fun update(lowDb: Float, midDb: Float, highDb: Float) {
        if (lowDb != lastLow) {
            low.setLowShelf(120f, lowDb)
            lastLow = lowDb
        }
        if (midDb != lastMid) {
            mid.setPeaking(1200f, midDb, 1.1f)
            lastMid = midDb
        }
        if (highDb != lastHigh) {
            high.setHighShelf(8000f, highDb)
            lastHigh = highDb
        }
    }

    fun process(sample: Float): Float {
        return high.process(mid.process(low.process(sample)))
    }
}

/**
 * 7-Band Studio Equalizer (63Hz, 160Hz, 400Hz, 1kHz, 2.5kHz, 6.3kHz, 12kHz).
 * Zero allocations during process(), only updates biquad coefficients when band dB changes.
 */
class SevenBandEq(sampleRate: Float = 48000f) {
    private val band0 = BiquadFilter(sampleRate) // 63 Hz Low Shelf
    private val band1 = BiquadFilter(sampleRate) // 160 Hz Peaking
    private val band2 = BiquadFilter(sampleRate) // 400 Hz Peaking
    private val band3 = BiquadFilter(sampleRate) // 1.0 kHz Peaking
    private val band4 = BiquadFilter(sampleRate) // 2.5 kHz Peaking
    private val band5 = BiquadFilter(sampleRate) // 6.3 kHz Peaking
    private val band6 = BiquadFilter(sampleRate) // 12.0 kHz High Shelf

    private val lastBands = FloatArray(7) { Float.NaN }

    fun update(bands: List<Float>) {
        val b0 = (bands.getOrElse(0) { 0f }).coerceIn(-12f, 12f)
        val b1 = (bands.getOrElse(1) { 0f }).coerceIn(-12f, 12f)
        val b2 = (bands.getOrElse(2) { 0f }).coerceIn(-12f, 12f)
        val b3 = (bands.getOrElse(3) { 0f }).coerceIn(-12f, 12f)
        val b4 = (bands.getOrElse(4) { 0f }).coerceIn(-12f, 12f)
        val b5 = (bands.getOrElse(5) { 0f }).coerceIn(-12f, 12f)
        val b6 = (bands.getOrElse(6) { 0f }).coerceIn(-12f, 12f)

        if (b0 != lastBands[0]) {
            band0.setLowShelf(63f, b0)
            lastBands[0] = b0
        }
        if (b1 != lastBands[1]) {
            band1.setPeaking(160f, b1, 1.35f)
            lastBands[1] = b1
        }
        if (b2 != lastBands[2]) {
            band2.setPeaking(400f, b2, 1.35f)
            lastBands[2] = b2
        }
        if (b3 != lastBands[3]) {
            band3.setPeaking(1000f, b3, 1.35f)
            lastBands[3] = b3
        }
        if (b4 != lastBands[4]) {
            band4.setPeaking(2500f, b4, 1.35f)
            lastBands[4] = b4
        }
        if (b5 != lastBands[5]) {
            band5.setPeaking(6300f, b5, 1.35f)
            lastBands[5] = b5
        }
        if (b6 != lastBands[6]) {
            band6.setHighShelf(12000f, b6)
            lastBands[6] = b6
        }
    }

    fun process(sample: Float): Float {
        var s = band0.process(sample)
        s = band1.process(s)
        s = band2.process(s)
        s = band3.process(s)
        s = band4.process(s)
        s = band5.process(s)
        return band6.process(s)
    }
}

/**
 * Broadcast-grade vocal clarity chain:
 * - Permanent 30Hz subsonic DC blocker (prevents low-end headroom waste)
 * - Gentle 250Hz (-2.0dB) mud cleanup
 * - Subtle 3.4kHz (+1.8dB) vocal presence clarity so center vocals cut cleanly through music
 */
class VocalClaritySculpt(sampleRate: Float = 48000f) {
    private val dcBlocker = BiquadFilter(sampleRate).apply { setHighPass(30f, 0.707f) }
    private val mudCut = BiquadFilter(sampleRate).apply { setPeaking(250f, -2.0f, 1.3f) }
    private val presenceBoost = BiquadFilter(sampleRate).apply { setPeaking(3400f, 1.8f, 1.0f) }

    fun process(sample: Float): Float {
        return presenceBoost.process(mudCut.process(dcBlocker.process(sample)))
    }
}

class NoiseGate(sampleRate: Float = 48000f) {
    private val openThreshold = 0.0048f  // ~ -46.4 dBFS
    private val closeThreshold = 0.0030f // ~ -50.5 dBFS hysteresis prevents chatter
    private val attackCoeff = exp(-1f / (0.002f * sampleRate))
    private val releaseCoeff = exp(-1f / (0.110f * sampleRate))
    private var envelope = 0f
    private var gateGain = 0f
    private var isOpen = false

    fun process(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        val level = abs(sample)
        envelope = if (level > envelope) {
            attackCoeff * envelope + (1f - attackCoeff) * level
        } else {
            releaseCoeff * envelope + (1f - releaseCoeff) * level
        }
        if (isOpen) {
            if (envelope < closeThreshold) isOpen = false
        } else {
            if (envelope >= openThreshold) isOpen = true
        }
        val targetGain = if (isOpen) 1f else 0.015f
        val smooth = if (targetGain > gateGain) 0.06f else 0.0012f
        gateGain += (targetGain - gateGain) * smooth
        return sample * gateGain
    }
}

class DynamicDeEsser(sampleRate: Float = 48000f) {
    private val detectorBand = BiquadFilter(sampleRate).apply { setBandPass(6500f, 2.2f) }
    private val attenuationFilter = BiquadFilter(sampleRate)
    private var envelope = 0f
    private val attackCoeff = exp(-1f / (0.0015f * sampleRate))
    private val releaseCoeff = exp(-1f / (0.045f * sampleRate))
    private var currentCutDb = 0f

    fun process(sample: Float, amount: Float): Float {
        if (amount <= 0.02f) return sample
        val sibilance = abs(detectorBand.process(sample))
        envelope = if (sibilance > envelope) {
            attackCoeff * envelope + (1f - attackCoeff) * sibilance
        } else {
            releaseCoeff * envelope + (1f - releaseCoeff) * sibilance
        }
        val threshold = 0.052f - amount * 0.032f
        val excess = max(0f, envelope - threshold)
        val targetCutDb = -(excess * 140f * amount).coerceIn(0f, 11f)
        if (abs(targetCutDb - currentCutDb) > 0.25f) {
            currentCutDb = targetCutDb
            attenuationFilter.setPeaking(6500f, currentCutDb, 2.0f)
        }
        return attenuationFilter.process(sample)
    }
}

class StudioCompressor(
    sampleRate: Float = 48000f,
    private val ratio: Float = 4f,
    attackMs: Float = 5f,
    releaseMs: Float = 80f
) {
    private val attackCoeff = exp(-1f / ((attackMs / 1000f) * sampleRate))
    private val releaseCoeff = exp(-1f / ((releaseMs / 1000f) * sampleRate))
    private var envDb = -96f
    var lastGainReductionNorm: Float = 0f
        private set
    var isCompressing: Boolean = false
        private set

    fun process(sample: Float, amount: Float, thresholdOverrideDb: Float? = null): Float {
        val thresholdDb = thresholdOverrideDb ?: (-8f - amount * 24f)
        if (thresholdOverrideDb == null && amount <= 0.02f) {
            lastGainReductionNorm = 0f
            isCompressing = false
            return sample
        }
        val absSample = max(abs(sample), 1e-6f)
        val inputDb = 20f * (ln(absSample) / ln(10f))
        envDb = if (inputDb > envDb) {
            attackCoeff * envDb + (1f - attackCoeff) * inputDb
        } else {
            releaseCoeff * envDb + (1f - releaseCoeff) * inputDb
        }

        val gainReductionDb = if (envDb > thresholdDb) {
            val over = envDb - thresholdDb
            over * (1f - 1f / ratio)
        } else {
            0f
        }

        isCompressing = gainReductionDb > 0.4f
        lastGainReductionNorm = (gainReductionDb / 14f).coerceIn(0f, 1f)

        val makeupDb = if (thresholdOverrideDb == null) amount * 3.5f else 0f
        val gainLinear = 10f.pow((-gainReductionDb + makeupDb) / 20f)
        return sample * gainLinear
    }

    fun computeStereoGain(
        sampleL: Float,
        sampleR: Float,
        amount: Float,
        thresholdOverrideDb: Float? = null
    ): Float {
        if (thresholdOverrideDb == null && amount <= 0.02f) {
            lastGainReductionNorm = 0f
            isCompressing = false
            return 1f
        }
        val thresholdDb = thresholdOverrideDb ?: (-8f - amount * 24f)
        val peak = max(max(abs(sampleL), abs(sampleR)), 1e-6f)
        val inputDb = 20f * (ln(peak) / ln(10f))
        envDb = if (inputDb > envDb) {
            attackCoeff * envDb + (1f - attackCoeff) * inputDb
        } else {
            releaseCoeff * envDb + (1f - releaseCoeff) * inputDb
        }

        val gainReductionDb = if (envDb > thresholdDb) {
            (envDb - thresholdDb) * (1f - 1f / ratio)
        } else {
            0f
        }
        isCompressing = gainReductionDb > 0.4f
        lastGainReductionNorm = (gainReductionDb / 14f).coerceIn(0f, 1f)
        val makeupDb = if (thresholdOverrideDb == null) amount * 3.5f else 0f
        return 10f.pow((-gainReductionDb + makeupDb) / 20f)
    }
}

class AnalogTubeWarmth(sampleRate: Float = 48000f) {
    private val airBandL = BiquadFilter(sampleRate).apply { setHighShelf(11000f, 2.5f) }
    private val airBandR = BiquadFilter(sampleRate).apply { setHighShelf(11000f, 2.5f) }
    private val dcFixL = BiquadFilter(sampleRate).apply { setHighPass(22f, 0.707f) }
    private val dcFixR = BiquadFilter(sampleRate).apply { setHighPass(22f, 0.707f) }

    fun processLeft(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        // Transparent studio soft saturation + 11kHz Air Band (+2.5dB), DC-centered
        val driven = sample * 1.12f
        val saturated = tanh(driven) * 0.94f
        return dcFixL.process(airBandL.process(saturated))
    }

    fun processRight(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        val driven = sample * 1.12f
        val saturated = tanh(driven) * 0.94f
        return dcFixR.process(airBandR.process(saturated))
    }
}

/**
 * Studio Subwoofer & Sub-Bass Psychoacoustic Processor (zero allocations per sample).
 *
 * Extracts mono-coherent low end below [cutoffHz] (60–130 Hz), removes subsonic < 32 Hz rumble
 * that wastes headroom, adds controlled even/odd low-end punch & harmonic weight (audible even
 * on smaller transducers and massive on external subwoofers/USB DACs), and blends smoothly back
 * into L/R with phase coherence before the stereo master limiter.
 */
class StudioSubwooferProcessor(sampleRate: Float = 48000f) {
    private val subLpf1 = BiquadFilter(sampleRate)
    private val subLpf2 = BiquadFilter(sampleRate)
    private val subsonicHpf = BiquadFilter(sampleRate).apply { setHighPass(32f, 0.707f) }
    private val punchShelf = BiquadFilter(sampleRate).apply { setPeaking(62f, 3.0f, 0.95f) }

    private var lastCutoffHz = Float.NaN
    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set
    var isSubActive: Boolean = false
        private set

    fun process(
        left: Float,
        right: Float,
        enabled: Boolean,
        level: Float,
        cutoffHz: Float
    ) {
        if (!enabled || level <= 0.01f) {
            outLeft = left
            outRight = right
            isSubActive = false
            return
        }

        val clampedCutoff = cutoffHz.coerceIn(60f, 130f)
        if (clampedCutoff != lastCutoffHz) {
            subLpf1.setLowPass(clampedCutoff, 0.707f)
            subLpf2.setLowPass(clampedCutoff, 0.707f)
            lastCutoffHz = clampedCutoff
        }

        // Mono sum for tight, phase-coherent center sub-bass
        val monoLowSrc = (left + right) * 0.5f
        var sub = subLpf2.process(subLpf1.process(monoLowSrc))
        sub = subsonicHpf.process(sub)
        sub = punchShelf.process(sub)

        // Musical soft saturation generates warm 2nd/3rd harmonics without harsh clipping
        val drive = 1.0f + level.coerceIn(0f, 1f) * 1.45f
        val warmSub = tanh(sub * drive) * (level.coerceIn(0f, 1f) * 0.85f)

        isSubActive = abs(warmSub) > 0.015f
        outLeft = left + warmSub
        outRight = right + warmSub
    }
}

/**
 * True-Stereo Wide Studio Reverb + Ping-Pong Echo FX Bus (zero allocations per sample).
 *
 * Uses dual decorrelated comb/allpass banks + pre-delay + Mid/Side stereo spreading
 * (Mid attenuated 0.22x, Side boosted 1.50x) + Abbey-Road 280Hz High-Pass clarity filter
 * so the reverb wraps cleanly around the Left & Right sides while keeping the dry vocal
 * dead-center and crystal clear.
 */
class StudioFxBus(sampleRate: Int = 48000) {
    // 18ms stereo pre-delay separates dry center vocal from reverb bloom
    private val preDelayLen = (0.018f * sampleRate).toInt().coerceAtLeast(1)
    private val preDelayBuf = FloatArray(preDelayLen)
    private var preDelayIdx = 0

    // Left & Right decorrelated prime comb lengths (+19..+31 sample offset for true stereo width)
    private val combLengthsL = intArrayOf(
        (0.0297f * sampleRate).toInt(),
        (0.0371f * sampleRate).toInt(),
        (0.0411f * sampleRate).toInt(),
        (0.0437f * sampleRate).toInt()
    )
    private val combLengthsR = intArrayOf(
        (0.0297f * sampleRate).toInt() + 23,
        (0.0371f * sampleRate).toInt() + 31,
        (0.0411f * sampleRate).toInt() + 19,
        (0.0437f * sampleRate).toInt() + 29
    )

    private val combBufL = Array(4) { i -> FloatArray(combLengthsL[i]) }
    private val combBufR = Array(4) { i -> FloatArray(combLengthsR[i]) }
    private val combIdxL = IntArray(4)
    private val combIdxR = IntArray(4)
    private val combDampL = FloatArray(4)
    private val combDampR = FloatArray(4)

    // Stereo all-pass diffusers
    private val apLengthsL = intArrayOf((0.0051f * sampleRate).toInt(), (0.0017f * sampleRate).toInt())
    private val apLengthsR = intArrayOf((0.0051f * sampleRate).toInt() + 17, (0.0017f * sampleRate).toInt() + 11)
    private val apBufL = Array(2) { i -> FloatArray(apLengthsL[i]) }
    private val apBufR = Array(2) { i -> FloatArray(apLengthsR[i]) }
    private val apIdxL = IntArray(2)
    private val apIdxR = IntArray(2)

    // Abbey Road Reverb Clarity: 280Hz High-Pass removes mud + 8kHz gentle air sheen
    private val revHighPassL = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(280f, 0.707f) }
    private val revHighPassR = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(280f, 0.707f) }
    private val revAirL = BiquadFilter(sampleRate.toFloat()).apply { setHighShelf(7500f, 1.8f) }
    private val revAirR = BiquadFilter(sampleRate.toFloat()).apply { setHighShelf(7500f, 1.8f) }

    // Stereo Ping-Pong Echo Delay (~260ms L, ~340ms R) with band-limited clarity
    private val echoLenL = (0.26f * sampleRate).toInt()
    private val echoLenR = (0.34f * sampleRate).toInt()
    private val echoBufL = FloatArray(echoLenL)
    private val echoBufR = FloatArray(echoLenR)
    private var echoIdxL = 0
    private var echoIdxR = 0
    private val echoHpL = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(320f, 0.707f) }
    private val echoHpR = BiquadFilter(sampleRate.toFloat()).apply { setHighPass(320f, 0.707f) }
    private val echoLpL = BiquadFilter(sampleRate.toFloat()).apply { setLowPass(5500f, 0.707f) }
    private val echoLpR = BiquadFilter(sampleRate.toFloat()).apply { setLowPass(5500f, 0.707f) }

    var outLeft: Float = 0f
        private set
    var outRight: Float = 0f
        private set

    fun process(reverbInput: Float, echoInput: Float) {
        // Pre-delay for clean vocal separation
        val preDelayed = preDelayBuf[preDelayIdx]
        preDelayBuf[preDelayIdx] = reverbInput
        preDelayIdx = if (preDelayIdx + 1 >= preDelayLen) 0 else preDelayIdx + 1

        // Dual stereo comb filters
        var sumL = 0f
        var sumR = 0f
        val feedback = 0.76f
        val damp = 0.22f
        for (i in 0 until 4) {
            val bL = combBufL[i]
            val iL = combIdxL[i]
            val dL = bL[iL]
            combDampL[i] = dL * (1f - damp) + combDampL[i] * damp
            bL[iL] = preDelayed * 0.26f + combDampL[i] * feedback
            combIdxL[i] = if (iL + 1 >= bL.size) 0 else iL + 1
            sumL += dL

            val bR = combBufR[i]
            val iR = combIdxR[i]
            val dR = bR[iR]
            combDampR[i] = dR * (1f - damp) + combDampR[i] * damp
            bR[iR] = preDelayed * 0.26f + combDampR[i] * feedback
            combIdxR[i] = if (iR + 1 >= bR.size) 0 else iR + 1
            sumR += dR
        }

        // Stereo all-pass diffusion
        var apL = sumL * 0.42f
        var apR = sumR * 0.42f
        for (i in 0 until 2) {
            val bL = apBufL[i]
            val iL = apIdxL[i]
            val vL = bL[iL]
            val oL = -apL + vL
            bL[iL] = apL + vL * 0.5f
            apIdxL[i] = if (iL + 1 >= bL.size) 0 else iL + 1
            apL = oL

            val bR = apBufR[i]
            val iR = apIdxR[i]
            val vR = bR[iR]
            val oR = -apR + vR
            bR[iR] = apR + vR * 0.5f
            apIdxR[i] = if (iR + 1 >= bR.size) 0 else iR + 1
            apR = oR
        }

        // Clarity EQ on reverb return
        val crispL = revAirL.process(revHighPassL.process(apL))
        val crispR = revAirR.process(revHighPassR.process(apR))

        // Mid/Side stereo widening: suppress center (Mid = 0.22x) and spread to L/R sides (Side = 1.50x)
        val mid = (crispL + crispR) * 0.5f
        val side = (crispL - crispR) * 0.5f
        val wideRevL = mid * 0.22f + side * 1.50f
        val wideRevR = mid * 0.22f - side * 1.50f

        // Ping-Pong Stereo Echo (harder L/R separation so center stays open)
        val rawDelayL = echoBufL[echoIdxL]
        val rawDelayR = echoBufR[echoIdxR]
        val cleanEchoIn = echoInput
        echoBufL[echoIdxL] = cleanEchoIn + rawDelayR * 0.32f
        echoBufR[echoIdxR] = cleanEchoIn * 0.35f + rawDelayL * 0.38f
        echoIdxL = if (echoIdxL + 1 >= echoLenL) 0 else echoIdxL + 1
        echoIdxR = if (echoIdxR + 1 >= echoLenR) 0 else echoIdxR + 1

        val crispEchoL = echoLpL.process(echoHpL.process(rawDelayL))
        val crispEchoR = echoLpR.process(echoHpR.process(rawDelayR))
        val echoMid = (crispEchoL + crispEchoR) * 0.5f
        val echoSide = (crispEchoL - crispEchoR) * 0.5f
        val wideEchoL = echoMid * 0.35f + echoSide * 1.35f
        val wideEchoR = echoMid * 0.35f - echoSide * 1.35f

        outLeft = (wideRevL * 0.72f + wideEchoL * 0.55f).coerceIn(-1f, 1f)
        outRight = (wideRevR * 0.72f + wideEchoR * 0.55f).coerceIn(-1f, 1f)
    }
}

fun gainKnobToLinear(gainKnob: Float): Float {
    val db = ((gainKnob - 1f) * 18f).coerceIn(-18f, 18f)
    return 10f.pow(db / 20f)
}

fun faderToLinear(fader: Float): Float {
    if (fader <= 0.005f) return 0f
    // 0.78 -> 0 dB (1.0f); 1.0 -> +6 dB (~2.0f); 0.0 -> -56 dB
    val db = if (fader >= 0.78f) {
        ((fader - 0.78f) / 0.22f) * 6f
    } else {
        -((0.78f - fader) / 0.78f) * 56f
    }
    return 10f.pow(db / 20f)
}

fun faderToDbLabel(fader: Float): String {
    if (fader <= 0.005f) return "-∞ dB"
    val db = if (fader >= 0.78f) {
        ((fader - 0.78f) / 0.22f) * 6f
    } else {
        -((0.78f - fader) / 0.78f) * 56f
    }
    return if (db >= 0f) String.format("+%.1f", db) else String.format("%.1f", db)
}

fun linearToMeterNorm(linear: Float): Float {
    val clamped = max(linear, 1e-5f)
    val db = 20f * (ln(clamped) / ln(10f))
    return ((db + 46f) / 46f).coerceIn(0f, 1f)
}
