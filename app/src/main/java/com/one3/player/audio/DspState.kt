package com.one3.player.audio

data class EqPreset(
    val name: String,
    val bandsDb: List<Float>,
    val bassDb: Float = 0f,
    val trebleDb: Float = 0f,
    val preampDb: Float = 0f
)

data class ReverbPreset(
    val name: String,
    val enabled: Boolean,
    val roomSize: Float,
    val damping: Float,
    val mix: Float,
    val width: Float
)

data class DspState(
    val bitPerfectBypass: Boolean = false,
    val hiResFloatOutput: Boolean = true,

    // Poweramp-inspired Headroom & Anti-Clip Limiter (fixes LHDC 5.0 / Hi-Res distortion)
    val preampDb: Float = 0f,
    val autoHeadroomDb: Float = -6.0f, // Prevents Bluetooth Absolute Volume & EQ clipping
    val limiterEnabled: Boolean = true,
    val subsonicFilterEnabled: Boolean = true, // Clean 20 Hz high-pass stops sub-bass rattle

    // Dedicated Tone Stage (64-bit Low-Shelf Bass & High-Shelf Treble)
    val toneEnabled: Boolean = true,
    val bassGainDb: Float = 0f,
    val bassFreqHz: Float = 90f,
    val bassQ: Float = 0.85f,
    val trebleGainDb: Float = 0f,
    val trebleFreqHz: Float = 9000f,
    val trebleQ: Float = 0.85f,

    // 10-Band Audiophile Graphic/Parametric EQ
    val eqEnabled: Boolean = true,
    val eqPresetName: String = "Flat",
    val eqBandsDb: List<Float> = List(10) { 0f },

    // Surround Sound (StereoX Mid/Side Expander + 3D Binaural Virtualizer)
    val surroundEnabled: Boolean = false,
    val stereoWidth: Float = 1.25f,     // 0.0 (Mono) .. 1.0 (Natural) .. 2.0 (Wide StereoX)
    val surroundDepth: Float = 0.45f,   // 0.0 .. 1.0 (Haas 3D Virtual Surround + Crossfeed)
    val balance: Float = 0f,            // -1.0 (Left) .. 0.0 (Center) .. +1.0 (Right)

    // Studio Freeverb Engine
    val reverbEnabled: Boolean = false,
    val reverbPresetName: String = "Off",
    val reverbRoomSize: Float = 0.55f,
    val reverbDamping: Float = 0.45f,
    val reverbMix: Float = 0.22f,
    val reverbWidth: Float = 0.85f
)

data class AudioTelemetry(
    val sampleRateHz: Int = 48000,
    val channelCount: Int = 2,
    val inputEncodingName: String = "PCM 16-bit",
    val outputEncodingName: String = "32-bit Float (64-bit DSP)",
    val peakLevelDb: Float = -60f,
    val gainReductionDb: Float = 0f,
    val limiterTriggered: Boolean = false,
    val isHiRes: Boolean = false
)

object DspPresets {
    val BAND_FREQUENCIES_HZ = doubleArrayOf(
        31.0, 62.0, 125.0, 250.0, 500.0,
        1000.0, 2000.0, 4000.0, 8000.0, 16000.0
    )

    val BAND_LABELS = listOf(
        "31", "62", "125", "250", "500",
        "1K", "2K", "4K", "8K", "16K"
    )

    val EQ_PRESETS = listOf(
        EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
        EqPreset("LHDC 5.0 Clarity", listOf(2.0f, 2.5f, 1.0f, 0f, -0.5f, 0.5f, 1.5f, 2.5f, 3.0f, 3.5f), bassDb = 2.0f, trebleDb = 2.0f),
        EqPreset("Power Bass & Treble", listOf(5.5f, 4.5f, 2.5f, 0.5f, -1.0f, 0f, 1.0f, 2.5f, 4.0f, 4.5f), bassDb = 4.0f, trebleDb = 3.0f),
        EqPreset("Deep Sub-Bass", listOf(7.0f, 5.5f, 3.0f, 1.0f, 0f, 0f, 0.5f, 1.0f, 1.5f, 1.5f), bassDb = 5.5f, trebleDb = 1.0f),
        EqPreset("Cinema Surround", listOf(4.5f, 3.5f, 1.5f, 0f, -0.5f, 1.5f, 2.5f, 2.0f, 2.5f, 3.0f), bassDb = 3.0f, trebleDb = 2.0f),
        EqPreset("Vocal Studio", listOf(-1.5f, -1.0f, 0f, 1.5f, 2.5f, 3.5f, 3.0f, 2.0f, 1.0f, 0.5f), bassDb = -1.0f, trebleDb = 1.5f),
        EqPreset("Club Punch", listOf(5.0f, 4.5f, 2.0f, 0f, -1.5f, 0.5f, 2.0f, 3.0f, 3.5f, 2.5f), bassDb = 4.5f, trebleDb = 2.5f),
        EqPreset("Rock", listOf(3.5f, 2.5f, 1.0f, -1.0f, -1.5f, 0.5f, 2.5f, 3.5f, 3.5f, 3.0f)),
        EqPreset("Acoustic", listOf(1.5f, 1.0f, 0.5f, 1.0f, 1.5f, 1.5f, 2.0f, 2.5f, 2.0f, 1.5f)),
        EqPreset("Late Night", listOf(2.5f, 2.0f, 1.0f, 0.5f, 0f, 1.0f, 1.0f, 0.5f, -1.0f, -2.0f))
    )

    val REVERB_PRESETS = listOf(
        ReverbPreset("Off", enabled = false, roomSize = 0.4f, damping = 0.5f, mix = 0.0f, width = 0.8f),
        ReverbPreset("Small Room", enabled = true, roomSize = 0.35f, damping = 0.65f, mix = 0.16f, width = 0.75f),
        ReverbPreset("Studio Booth", enabled = true, roomSize = 0.45f, damping = 0.55f, mix = 0.20f, width = 0.85f),
        ReverbPreset("Cinema Hall", enabled = true, roomSize = 0.68f, damping = 0.42f, mix = 0.26f, width = 0.95f),
        ReverbPreset("Concert Hall", enabled = true, roomSize = 0.78f, damping = 0.35f, mix = 0.32f, width = 1.0f),
        ReverbPreset("Arena", enabled = true, roomSize = 0.86f, damping = 0.28f, mix = 0.38f, width = 1.0f),
        ReverbPreset("Cathedral", enabled = true, roomSize = 0.94f, damping = 0.22f, mix = 0.44f, width = 1.0f)
    )
}
