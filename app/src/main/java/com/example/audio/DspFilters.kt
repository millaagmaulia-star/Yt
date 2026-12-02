package com.example.audio

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

/**
 * Direct Form II Transposed Biquad IIR Filter.
 * Zero-allocation during processSample() for glitch-free real-time studio audio.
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

class NoiseGate(sampleRate: Float = 48000f) {
    private val thresholdLinear = 0.0045f // ~ -47 dBFS
    private val attackCoeff = exp(-1f / (0.002f * sampleRate))
    private val releaseCoeff = exp(-1f / (0.085f * sampleRate))
    private var envelope = 0f
    private var gateGain = 0f

    fun process(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        val level = abs(sample)
        envelope = if (level > envelope) {
            attackCoeff * envelope + (1f - attackCoeff) * level
        } else {
            releaseCoeff * envelope + (1f - releaseCoeff) * level
        }
        val targetGain = if (envelope >= thresholdLinear) 1f else 0.03f
        val smooth = if (targetGain > gateGain) 0.05f else 0.0015f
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
        val threshold = 0.055f - amount * 0.035f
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

    fun computeStereoGain(sampleL: Float, sampleR: Float, amount: Float): Float {
        if (amount <= 0.02f) {
            lastGainReductionNorm = 0f
            isCompressing = false
            return 1f
        }
        val thresholdDb = -8f - amount * 24f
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
        val makeupDb = amount * 3.5f
        return 10f.pow((-gainReductionDb + makeupDb) / 20f)
    }
}

class AnalogTubeWarmth(sampleRate: Float = 48000f) {
    private val airBandL = BiquadFilter(sampleRate).apply { setHighShelf(11000f, 2.5f) }
    private val airBandR = BiquadFilter(sampleRate).apply { setHighShelf(11000f, 2.5f) }

    fun processLeft(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        // Gentle analog tube harmonic soft-clipping + even-order warmth + 11kHz Air Band (+2.5dB)
        val driven = sample * 1.18f
        val saturated = tanh(driven + 0.035f * driven * driven) * 0.92f
        return airBandL.process(saturated)
    }

    fun processRight(sample: Float, enabled: Boolean): Float {
        if (!enabled) return sample
        val driven = sample * 1.18f
        val saturated = tanh(driven + 0.035f * driven * driven) * 0.92f
        return airBandR.process(saturated)
    }
}

/**
 * Zero-allocation algorithmic Studio Reverb + Stereo Echo FX processor.
 */
class StudioFxBus(sampleRate: Int = 48000) {
    // 4 parallel comb buffers tuned to prime studio room lengths
    private val combLengths = intArrayOf(
        (0.0297f * sampleRate).toInt(),
        (0.0371f * sampleRate).toInt(),
        (0.0411f * sampleRate).toInt(),
        (0.0437f * sampleRate).toInt()
    )
    private val combBuffers = Array(4) { i -> FloatArray(combLengths[i]) }
    private val combIndices = IntArray(4)
    private val combDamp = FloatArray(4)

    // 2 series all-pass diffusers
    private val apLengths = intArrayOf(
        (0.005f * sampleRate).toInt(),
        (0.0017f * sampleRate).toInt()
    )
    private val apBuffers = Array(2) { i -> FloatArray(apLengths[i]) }
    private val apIndices = IntArray(2)

    // Stereo Echo Delay (~260ms L, ~340ms R)
    private val echoLenL = (0.26f * sampleRate).toInt()
    private val echoLenR = (0.34f * sampleRate).toInt()
    private val echoBufL = FloatArray(echoLenL)
    private val echoBufR = FloatArray(echoLenR)
    private var echoIdxL = 0
    private var echoIdxR = 0

    private val highCut = BiquadFilter(sampleRate.toFloat()).apply { setLowShelf(180f, -3f) }

    fun process(reverbInput: Float, echoInput: Float): Pair<Float, Float> {
        // Reverb processing
        var reverbSum = 0f
        val feedback = 0.78f
        val damp = 0.28f
        for (i in 0 until 4) {
            val buf = combBuffers[i]
            val idx = combIndices[i]
            val delayed = buf[idx]
            combDamp[i] = delayed * (1f - damp) + combDamp[i] * damp
            buf[idx] = reverbInput * 0.28f + combDamp[i] * feedback
            combIndices[i] = if (idx + 1 >= buf.size) 0 else idx + 1
            reverbSum += delayed
        }

        var apOut = reverbSum * 0.45f
        for (i in 0 until 2) {
            val buf = apBuffers[i]
            val idx = apIndices[i]
            val bufVal = buf[idx]
            val out = -apOut + bufVal
            buf[idx] = apOut + bufVal * 0.5f
            apIndices[i] = if (idx + 1 >= buf.size) 0 else idx + 1
            apOut = out
        }
        val cleanReverb = highCut.process(apOut)

        // Stereo Echo Delay
        val delayedL = echoBufL[echoIdxL]
        val delayedR = echoBufR[echoIdxR]
        echoBufL[echoIdxL] = echoInput + delayedR * 0.34f
        echoBufR[echoIdxR] = echoInput * 0.7f + delayedL * 0.38f
        echoIdxL = if (echoIdxL + 1 >= echoLenL) 0 else echoIdxL + 1
        echoIdxR = if (echoIdxR + 1 >= echoLenR) 0 else echoIdxR + 1

        val outL = (cleanReverb * 0.65f + delayedL * 0.55f).coerceIn(-1f, 1f)
        val outR = (cleanReverb * 0.65f + delayedR * 0.55f).coerceIn(-1f, 1f)
        return outL to outR
    }
}

fun faderToLinear(fader: Float): Float {
    if (fader <= 0.005f) return 0f
    // 0.78 -> 0 dB (1.0f); 1.0 -> +6 dB (~2.0f); 0.0 -> -60 dB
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
