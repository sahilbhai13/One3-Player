package com.one3.player.audio

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor.AudioFormat
import androidx.media3.common.audio.AudioProcessor.UnhandledAudioFormatException
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow

/**
 * One3 Player Custom 64-bit Float Internal DSP AudioProcessor for Media3.
 *
 * Signal Chain:
 *  Input (16/24/32-bit/Float PCM @ 44.1-192 kHz)
 *    -> Convert to 64-bit Double
 *    -> [If Bit-Perfect Bypass: Direct pass to 32-bit Float Output]
 *    -> Subsonic 20 Hz High-Pass (stops bass speaker/earbud distortion)
 *    -> Auto-Headroom (Poweramp-style No-DVC Bluetooth LHDC 5.0 headroom) + Preamp
 *    -> Tone Stage (64-bit Bass Low-Shelf & Treble High-Shelf with tunable Freq/Q)
 *    -> 10-Band Audiophile Graphic/Parametric Biquad EQ
 *    -> Surround Sound (StereoX Width + 3D Haas Binaural Virtualizer)
 *    -> Studio Freeverb Engine (sample-rate scaled)
 *    -> L/R Balance
 *    -> Soft-Knee Limiter + Anti-Clip Saturation (-0.35 dBFS ceiling)
 *    -> 32-bit Float PCM Output (zero quantization loss into Android AudioTrack)
 */
@OptIn(UnstableApi::class)
class One3AudioDspProcessor : BaseAudioProcessor() {

    @Volatile private var dspState: DspState = DspState()
    @Volatile private var coefficientsDirty: Boolean = true
    @Volatile private var configuredSampleRate: Int = 48000
    @Volatile private var configuredChannels: Int = 2

    private val subsonicFilter = BiquadFilter64()
    private val bassShelf = BiquadFilter64()
    private val trebleShelf = BiquadFilter64()
    private val eqFilters = Array(10) { BiquadFilter64() }
    private val surroundProcessor = SurroundProcessor64()
    private val reverbEngine = FreeverbEngine64()
    private val limiter = SoftKneeLimiter64()

    private val _telemetry = MutableStateFlow(AudioTelemetry())
    val telemetry: StateFlow<AudioTelemetry> = _telemetry.asStateFlow()

    private var frameCounter = 0
    private var windowPeak = 0.0

    fun updateState(newState: DspState) {
        dspState = newState
        coefficientsDirty = true
    }

    override fun onConfigure(inputAudioFormat: AudioFormat): AudioFormat {
        val encoding = inputAudioFormat.encoding
        if (encoding != C.ENCODING_PCM_16BIT &&
            encoding != C.ENCODING_PCM_FLOAT &&
            encoding != C.ENCODING_PCM_24BIT &&
            encoding != C.ENCODING_PCM_32BIT
        ) {
            throw UnhandledAudioFormatException(inputAudioFormat)
        }

        configuredSampleRate = inputAudioFormat.sampleRate.coerceAtLeast(8000)
        configuredChannels = inputAudioFormat.channelCount.coerceIn(1, 8)

        surroundProcessor.configure(configuredSampleRate)
        reverbEngine.configure(configuredSampleRate)
        limiter.configure(configuredSampleRate)
        coefficientsDirty = true
        recalculateFilters()

        val inName = when (encoding) {
            C.ENCODING_PCM_FLOAT -> "32-bit Float"
            C.ENCODING_PCM_32BIT -> "32-bit PCM"
            C.ENCODING_PCM_24BIT -> "24-bit PCM"
            else -> "16-bit PCM"
        }
        val outEncoding = if (dspState.hiResFloatOutput) C.ENCODING_PCM_FLOAT else C.ENCODING_PCM_16BIT
        val outName = if (outEncoding == C.ENCODING_PCM_FLOAT) {
            "32-bit Float (64-bit DSP)"
        } else {
            "16-bit PCM (64-bit DSP)"
        }

        _telemetry.value = _telemetry.value.copy(
            sampleRateHz = configuredSampleRate,
            channelCount = configuredChannels,
            inputEncodingName = inName,
            outputEncodingName = outName,
            isHiRes = configuredSampleRate > 48000 || encoding == C.ENCODING_PCM_24BIT || encoding == C.ENCODING_PCM_FLOAT
        )

        return AudioFormat(configuredSampleRate, configuredChannels, outEncoding)
    }

    private fun recalculateFilters() {
        val s = dspState
        val sr = configuredSampleRate.toDouble()
        if (s.subsonicFilterEnabled) {
            subsonicFilter.configureHighPass(sr, 20.0, 0.7071)
        } else {
            subsonicFilter.setBypass()
        }

        if (s.toneEnabled) {
            bassShelf.configureLowShelf(sr, s.bassFreqHz.toDouble(), s.bassGainDb.toDouble(), s.bassQ.toDouble())
            trebleShelf.configureHighShelf(sr, s.trebleFreqHz.toDouble(), s.trebleGainDb.toDouble(), s.trebleQ.toDouble())
        } else {
            bassShelf.setBypass()
            trebleShelf.setBypass()
        }

        for (i in eqFilters.indices) {
            val gain = if (s.eqEnabled) s.eqBandsDb.getOrElse(i) { 0f }.toDouble() else 0.0
            eqFilters[i].configurePeaking(sr, DspPresets.BAND_FREQUENCIES_HZ[i], gain, q = 1.41)
        }
        coefficientsDirty = false
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (coefficientsDirty) {
            recalculateFilters()
        }

        val s = dspState
        val channels = inputAudioFormat.channelCount
        val inEncoding = inputAudioFormat.encoding
        val outEncoding = outputAudioFormat.encoding

        val bytesPerInSample = when (inEncoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> return
        }
        val bytesPerOutSample = if (outEncoding == C.ENCODING_PCM_FLOAT) 4 else 2

        val remainingBytes = inputBuffer.remaining()
        val frameCount = remainingBytes / (bytesPerInSample * channels)
        if (frameCount <= 0) return

        val outputBuffer = replaceOutputBuffer(frameCount * channels * bytesPerOutSample)

        val totalGainLinear = if (s.bitPerfectBypass) {
            1.0
        } else {
            // Apply Preamp + Auto-Headroom (stops LHDC/Bluetooth Absolute Volume clipping)
            val totalDb = (s.preampDb + s.autoHeadroomDb).toDouble()
            10.0.pow(totalDb / 20.0)
        }

        val bal = s.balance.toDouble().coerceIn(-1.0, 1.0)
        val balL = if (bal > 0.0) 1.0 - bal else 1.0
        val balR = if (bal < 0.0) 1.0 + bal else 1.0

        val frameSamples = DoubleArray(channels)

        for (f in 0 until frameCount) {
            // Read input frame into 64-bit Double [-1.0, +1.0]
            for (ch in 0 until channels) {
                frameSamples[ch] = when (inEncoding) {
                    C.ENCODING_PCM_16BIT -> inputBuffer.short.toDouble() / 32768.0
                    C.ENCODING_PCM_FLOAT -> inputBuffer.float.toDouble()
                    C.ENCODING_PCM_24BIT -> {
                        val b0 = inputBuffer.get().toInt() and 0xFF
                        val b1 = inputBuffer.get().toInt() and 0xFF
                        val b2 = inputBuffer.get().toInt() // signed MSB
                        val sample24 = (b2 shl 16) or (b1 shl 8) or b0
                        sample24.toDouble() / 8388608.0
                    }
                    C.ENCODING_PCM_32BIT -> inputBuffer.int.toDouble() / 2147483648.0
                    else -> 0.0
                }
            }

            if (!s.bitPerfectBypass) {
                // 1. Subsonic + Headroom/Preamp + Tone + 10-Band EQ per channel
                for (ch in 0 until channels) {
                    var x = frameSamples[ch] * totalGainLinear
                    x = subsonicFilter.process(x, ch)
                    x = bassShelf.process(x, ch)
                    x = trebleShelf.process(x, ch)
                    for (band in eqFilters.indices) {
                        x = eqFilters[band].process(x, ch)
                    }
                    frameSamples[ch] = x
                }

                // 2. Stereo Surround (StereoX + 3D Haas) + Studio Reverb + Balance + Soft-Knee Limiter
                if (channels >= 2) {
                    var l = frameSamples[0]
                    var r = frameSamples[1]

                    val (surL, surR) = surroundProcessor.processStereo(
                        l, r, s.surroundEnabled, s.stereoWidth, s.surroundDepth
                    )
                    l = surL
                    r = surR

                    val (revL, revR) = reverbEngine.processStereo(
                        l, r, s.reverbEnabled, s.reverbRoomSize, s.reverbDamping, s.reverbMix, s.reverbWidth
                    )
                    l = revL * balL
                    r = revR * balR

                    val (limL, limR) = limiter.processStereo(l, r, s.limiterEnabled)
                    frameSamples[0] = limL
                    frameSamples[1] = limR

                    // Limit any extra surround channels (e.g., 5.1 MKV tracks) cleanly too
                    for (ch in 2 until channels) {
                        val (limExtra, _) = limiter.processStereo(frameSamples[ch], 0.0, s.limiterEnabled)
                        frameSamples[ch] = limExtra
                    }
                } else {
                    val (limM, _) = limiter.processStereo(frameSamples[0], frameSamples[0], s.limiterEnabled)
                    frameSamples[0] = limM
                }
            }

            // Write output frame & track peak meter
            for (ch in 0 until channels) {
                val outVal = frameSamples[ch]
                windowPeak = max(windowPeak, abs(outVal))
                if (outEncoding == C.ENCODING_PCM_FLOAT) {
                    outputBuffer.putFloat(outVal.toFloat())
                } else {
                    val pcm16 = (outVal.coerceIn(-1.0, 0.999969) * 32767.0).toInt().toShort()
                    outputBuffer.putShort(pcm16)
                }
            }

            frameCounter++
            if (frameCounter >= configuredSampleRate / 12) { // ~12 Hz telemetry refresh
                val peakDb = if (windowPeak > 1e-6) {
                    (20.0 * ln(windowPeak) / ln(10.0)).toFloat().coerceIn(-60f, 0f)
                } else -60f
                _telemetry.value = _telemetry.value.copy(
                    peakLevelDb = peakDb,
                    gainReductionDb = limiter.lastGainReductionDb,
                    limiterTriggered = limiter.isLimiting
                )
                windowPeak = 0.0
                frameCounter = 0
            }
        }

        outputBuffer.flip()
    }

    override fun onFlush() {
        subsonicFilter.reset()
        bassShelf.reset()
        trebleShelf.reset()
        eqFilters.forEach { it.reset() }
        surroundProcessor.reset()
        reverbEngine.reset()
        limiter.reset()
        windowPeak = 0.0
    }

    override fun onReset() {
        onFlush()
    }
}
