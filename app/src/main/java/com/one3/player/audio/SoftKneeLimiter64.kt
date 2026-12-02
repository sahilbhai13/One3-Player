package com.one3.player.audio

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.tanh

/**
 * Audiophile Soft-Knee Peak Limiter + Safety Saturation Stage.
 * Prevents digital clipping (> 0 dBFS) when Bass, Treble, or EQ bands are boosted,
 * specifically stopping harsh crackling on Bluetooth LHDC 5.0 / LDAC codecs.
 */
class SoftKneeLimiter64 {
    private var sampleRate = 48000.0
    private var attackCoeff = 0.0
    private var releaseCoeff = 0.0
    private var envelope = 0.0

    // Ceiling at -0.35 dBFS (~0.9605) leaves true-peak margin for Bluetooth encoders (LHDC 5.0)
    private val threshold = 0.85
    private val ceiling = 0.96

    @Volatile var lastGainReductionDb: Float = 0f
        private set
    @Volatile var isLimiting: Boolean = false
        private set

    fun configure(sampleRateHz: Int) {
        sampleRate = sampleRateHz.toDouble().coerceAtLeast(8000.0)
        // Fast 0.4 ms attack, smooth 70 ms release (musical, zero pumping)
        attackCoeff = exp(-1.0 / (0.0004 * sampleRate))
        releaseCoeff = exp(-1.0 / (0.070 * sampleRate))
        reset()
    }

    fun reset() {
        envelope = 0.0
        lastGainReductionDb = 0f
        isLimiting = false
    }

    fun processStereo(left: Double, right: Double, enabled: Boolean): Pair<Double, Double> {
        if (!enabled) {
            lastGainReductionDb = 0f
            isLimiting = false
            // Gentle safety clamp only at ±0.999 to protect DAC/AudioTrack
            return Pair(left.coerceIn(-0.999, 0.999), right.coerceIn(-0.999, 0.999))
        }

        val peak = max(abs(left), abs(right))
        envelope = if (peak > envelope) {
            attackCoeff * envelope + (1.0 - attackCoeff) * peak
        } else {
            releaseCoeff * envelope + (1.0 - releaseCoeff) * peak
        }

        val gain = if (envelope > threshold) {
            // Smooth soft-knee compression toward ceiling
            val excess = envelope - threshold
            val kneeHeadroom = ceiling - threshold
            val targetLevel = threshold + kneeHeadroom * tanh(excess / kneeHeadroom)
            (targetLevel / envelope).coerceIn(0.05, 1.0)
        } else {
            1.0
        }

        if (gain < 0.995) {
            isLimiting = true
            lastGainReductionDb = (20.0 * ln(gain) / ln(10.0)).toFloat()
        } else {
            isLimiting = false
            lastGainReductionDb = 0f
        }

        // Final smooth saturation safety net guarantees ZERO hard digital clipping
        val outL = ceiling * tanh((left * gain) / ceiling)
        val outR = ceiling * tanh((right * gain) / ceiling)
        return Pair(outL, outR)
    }
}
