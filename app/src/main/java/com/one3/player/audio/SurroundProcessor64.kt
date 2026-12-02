package com.one3.player.audio

import kotlin.math.roundToInt

/**
 * StereoX Mid/Side Expander + 3D Haas Binaural Surround Virtualizer.
 * Gives wide, immersive surround soundstage on earbuds (e.g., LHDC 5.0 TWS),
 * headphones, and speakers without collapsing vocals or causing harsh phase smear.
 */
class SurroundProcessor64 {
    private var delayLineL = DoubleArray(256)
    private var delayLineR = DoubleArray(256)
    private var writeIdx = 0
    private var delaySamples = 20
    private var crossfeedLpL = 0.0
    private var crossfeedLpR = 0.0
    private var lpCoeff = 0.15

    fun configure(sampleRateHz: Int) {
        val sr = sampleRateHz.coerceAtLeast(8000)
        // ~0.42 ms interaural time difference for natural 3D externalization
        delaySamples = (sr * 0.00042).roundToInt().coerceIn(8, 240)
        val bufSize = (delaySamples * 2 + 16).coerceAtLeast(64)
        delayLineL = DoubleArray(bufSize)
        delayLineR = DoubleArray(bufSize)
        // Low-pass filter around 1.2 kHz for head-shadow acoustic crossfeed
        lpCoeff = (2.0 * Math.PI * 1200.0 / sr).coerceIn(0.02, 0.5)
        reset()
    }

    fun reset() {
        delayLineL.fill(0.0)
        delayLineR.fill(0.0)
        writeIdx = 0
        crossfeedLpL = 0.0
        crossfeedLpR = 0.0
    }

    fun processStereo(
        inL: Double,
        inR: Double,
        enabled: Boolean,
        stereoWidth: Float,
        surroundDepth: Float
    ): Pair<Double, Double> {
        if (!enabled) return Pair(inL, inR)

        // 1. Mid/Side StereoX expansion
        val mid = 0.5 * (inL + inR)
        val side = 0.5 * (inL - inR)
        val width = stereoWidth.toDouble().coerceIn(0.0, 2.0)

        // Keep center vocal integrity while gently scaling side energy
        val norm = 1.0 / (1.0 + 0.18 * kotlin.math.max(0.0, width - 1.0))
        var outL = (mid + side * width) * norm
        var outR = (mid - side * width) * norm

        // 2. 3D Surround Virtualizer (phase-safe Haas micro-delay + head-shadow crossfeed)
        val depth = surroundDepth.toDouble().coerceIn(0.0, 1.0)
        if (depth > 0.01 && delayLineL.isNotEmpty()) {
            val readIdx = (writeIdx - delaySamples + delayLineL.size) % delayLineL.size
            val delL = delayLineL[readIdx]
            val delR = delayLineR[readIdx]

            delayLineL[writeIdx] = outL
            delayLineR[writeIdx] = outR
            writeIdx = (writeIdx + 1) % delayLineL.size

            // Acoustic low-passed crossfeed + opposing spatial reflection
            crossfeedLpL += lpCoeff * (delR - crossfeedLpL)
            crossfeedLpR += lpCoeff * (delL - crossfeedLpR)

            val spatialAmt = 0.24 * depth
            val crossAmt = 0.14 * depth
            val sL = outL + spatialAmt * (delL - delR) * 0.5 + crossAmt * crossfeedLpL
            val sR = outR + spatialAmt * (delR - delL) * 0.5 + crossAmt * crossfeedLpR

            // Gain compensation so surround doesn't clip
            val comp = 1.0 / (1.0 + 0.22 * depth)
            outL = sL * comp
            outR = sR * comp
        }

        return Pair(outL, outR)
    }
}
