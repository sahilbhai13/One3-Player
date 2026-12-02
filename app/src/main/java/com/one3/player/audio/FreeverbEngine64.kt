package com.one3.player.audio

import kotlin.math.roundToInt

/**
 * 64-bit Double-precision Stereo Freeverb Algorithmic Reverb.
 * Delay lines scale cleanly for 44.1 kHz, 48 kHz, 96 kHz, and 192 kHz Hi-Res audio.
 */
class FreeverbEngine64 {
    private class CombFilter(size: Int) {
        private val buffer = DoubleArray(size.coerceAtLeast(16))
        private var idx = 0
        private var filterStore = 0.0

        fun reset() {
            buffer.fill(0.0)
            idx = 0
            filterStore = 0.0
        }

        fun process(input: Double, feedback: Double, damp1: Double, damp2: Double): Double {
            val output = buffer[idx]
            filterStore = (output * damp2) + (filterStore * damp1)
            if (kotlin.math.abs(filterStore) < 1e-25) filterStore = 0.0
            buffer[idx] = input + (filterStore * feedback)
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }

    private class AllPassFilter(size: Int) {
        private val buffer = DoubleArray(size.coerceAtLeast(16))
        private var idx = 0

        fun reset() {
            buffer.fill(0.0)
            idx = 0
        }

        fun process(input: Double): Double {
            val bufOut = buffer[idx]
            val output = -input + bufOut
            buffer[idx] = input + (bufOut * 0.5)
            idx++
            if (idx >= buffer.size) idx = 0
            return output
        }
    }

    // Classic Jezar Freeverb prime tuning lengths @ 44.1 kHz
    private val combTunings = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
    private val allPassTunings = intArrayOf(556, 441, 341, 225)
    private val stereoSpreadBase = 23

    private var combsL: Array<CombFilter> = emptyArray()
    private var combsR: Array<CombFilter> = emptyArray()
    private var allPassL: Array<AllPassFilter> = emptyArray()
    private var allPassR: Array<AllPassFilter> = emptyArray()

    init {
        configure(48000)
    }

    fun configure(sampleRateHz: Int) {
        val scale = sampleRateHz.toDouble().coerceIn(8000.0, 384000.0) / 44100.0
        val spread = (stereoSpreadBase * scale).roundToInt().coerceAtLeast(1)
        combsL = Array(combTunings.size) { CombFilter((combTunings[it] * scale).roundToInt()) }
        combsR = Array(combTunings.size) { CombFilter((combTunings[it] * scale).roundToInt() + spread) }
        allPassL = Array(allPassTunings.size) { AllPassFilter((allPassTunings[it] * scale).roundToInt()) }
        allPassR = Array(allPassTunings.size) { AllPassFilter((allPassTunings[it] * scale).roundToInt() + spread) }
    }

    fun reset() {
        combsL.forEach { it.reset() }
        combsR.forEach { it.reset() }
        allPassL.forEach { it.reset() }
        allPassR.forEach { it.reset() }
    }

    fun processStereo(
        inL: Double,
        inR: Double,
        enabled: Boolean,
        roomSize: Float,
        damping: Float,
        mix: Float,
        width: Float
    ): Pair<Double, Double> {
        if (!enabled || mix <= 0.005f) return Pair(inL, inR)

        val feedback = 0.70 + roomSize.toDouble().coerceIn(0.0, 1.0) * 0.27
        val damp1 = damping.toDouble().coerceIn(0.0, 1.0) * 0.45
        val damp2 = 1.0 - damp1
        val wet = mix.toDouble().coerceIn(0.0, 0.85)
        val dry = 1.0 - wet * 0.45
        val w = width.toDouble().coerceIn(0.0, 1.0)
        val wet1 = wet * (w / 2.0 + 0.5)
        val wet2 = wet * ((1.0 - w) / 2.0)

        // Feed scaled mono sum into reverb tank for smooth stereo bloom
        val input = (inL + inR) * 0.015
        var outL = 0.0
        var outR = 0.0

        for (i in combsL.indices) {
            outL += combsL[i].process(input, feedback, damp1, damp2)
            outR += combsR[i].process(input, feedback, damp1, damp2)
        }
        for (i in allPassL.indices) {
            outL = allPassL[i].process(outL)
            outR = allPassR[i].process(outR)
        }

        val finalL = outL * wet1 + outR * wet2 + inL * dry
        val finalR = outR * wet1 + outL * wet2 + inR * dry
        return Pair(finalL, finalR)
    }
}
