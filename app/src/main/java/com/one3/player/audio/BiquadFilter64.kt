package com.one3.player.audio

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * 64-bit Double-precision RBJ Audio EQ Cookbook Biquad Filter.
 * Eliminates 16-bit/32-bit quantization noise and low-frequency instability at 96/192 kHz.
 */
class BiquadFilter64 {
    @Volatile private var b0 = 1.0
    @Volatile private var b1 = 0.0
    @Volatile private var b2 = 0.0
    @Volatile private var a1 = 0.0
    @Volatile private var a2 = 0.0
    @Volatile private var active = false

    // Direct Form II Transposed state per channel (supports up to 8 channels)
    private val z1 = DoubleArray(8)
    private val z2 = DoubleArray(8)

    fun reset() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    fun setBypass() {
        b0 = 1.0; b1 = 0.0; b2 = 0.0; a1 = 0.0; a2 = 0.0
        active = false
    }

    fun configurePeaking(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 1.41) {
        if (kotlin.math.abs(gainDb) < 0.05 || freqHz >= sampleRate * 0.47) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q.coerceIn(0.3, 10.0))

        val a0 = 1.0 + alpha / a
        b0 = (1.0 + alpha * a) / a0
        b1 = (-2.0 * cosW0) / a0
        b2 = (1.0 - alpha * a) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha / a) / a0
        active = true
    }

    fun configureLowShelf(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 0.85) {
        if (kotlin.math.abs(gainDb) < 0.05 || freqHz >= sampleRate * 0.45) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q.coerceIn(0.4, 2.0))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (2.0 * a * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (-2.0 * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
        active = true
    }

    fun configureHighShelf(sampleRate: Double, freqHz: Double, gainDb: Double, q: Double = 0.85) {
        if (kotlin.math.abs(gainDb) < 0.05 || freqHz >= sampleRate * 0.47) {
            setBypass()
            return
        }
        val a = 10.0.pow(gainDb / 40.0)
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q.coerceIn(0.4, 2.0))
        val twoSqrtAAlpha = 2.0 * sqrt(a) * alpha

        val a0 = (a + 1.0) - (a - 1.0) * cosW0 + twoSqrtAAlpha
        b0 = (a * ((a + 1.0) + (a - 1.0) * cosW0 + twoSqrtAAlpha)) / a0
        b1 = (-2.0 * a * ((a - 1.0) + (a + 1.0) * cosW0)) / a0
        b2 = (a * ((a + 1.0) + (a - 1.0) * cosW0 - twoSqrtAAlpha)) / a0
        a1 = (2.0 * ((a - 1.0) - (a + 1.0) * cosW0)) / a0
        a2 = ((a + 1.0) - (a - 1.0) * cosW0 - twoSqrtAAlpha) / a0
        active = true
    }

    fun configureHighPass(sampleRate: Double, freqHz: Double, q: Double = 0.7071) {
        val w0 = 2.0 * PI * freqHz / sampleRate
        val cosW0 = cos(w0)
        val sinW0 = sin(w0)
        val alpha = sinW0 / (2.0 * q)

        val a0 = 1.0 + alpha
        b0 = ((1.0 + cosW0) / 2.0) / a0
        b1 = -(1.0 + cosW0) / a0
        b2 = ((1.0 + cosW0) / 2.0) / a0
        a1 = (-2.0 * cosW0) / a0
        a2 = (1.0 - alpha) / a0
        active = true
    }

    fun process(sample: Double, channel: Int): Double {
        if (!active || channel >= z1.size) return sample
        val out = b0 * sample + z1[channel]
        val nextZ1 = b1 * sample - a1 * out + z2[channel]
        val nextZ2 = b2 * sample - a2 * out
        // Denormal flush for steady CPU efficiency
        z1[channel] = if (kotlin.math.abs(nextZ1) < 1e-25) 0.0 else nextZ1
        z2[channel] = if (kotlin.math.abs(nextZ2) < 1e-25) 0.0 else nextZ2
        return out
    }
}
