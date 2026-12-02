package com.one3.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.one3.player.audio.AudioRouteMonitor
import com.one3.player.audio.AudioTelemetry
import com.one3.player.audio.DspPresets
import com.one3.player.audio.DspState
import com.one3.player.audio.OutputRouteInfo
import com.one3.player.ui.components.EqCurveCanvas
import com.one3.player.ui.components.GlassToggleRow
import com.one3.player.ui.components.LabeledSlider
import com.one3.player.ui.components.LiquidGlassCard
import com.one3.player.ui.components.LiquidGlassChip
import com.one3.player.ui.components.PeakMeterBar
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AccentGold
import com.one3.player.ui.theme.AccentMint
import com.one3.player.ui.theme.AmoledBlack
import com.one3.player.ui.theme.TextMuted
import com.one3.player.ui.theme.TextPrimary
import com.one3.player.ui.theme.TextSecondary
import com.one3.player.viewmodel.PlayerViewModel

@Composable
fun DspStudioScreen(
    dspState: DspState,
    telemetry: AudioTelemetry,
    outputRoute: OutputRouteInfo,
    viewModel: PlayerViewModel,
    compactOverlay: Boolean = false
) {
    var activeTab by remember { mutableIntStateOf(0) }
    val tabs = listOf("EQ & Tone", "Surround 3D", "Reverb", "Hi-Res / LHDC")
    val scrollState = rememberScrollState()
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(if (compactOverlay) Color(0xEE000000) else AmoledBlack)
            .verticalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 12.dp)
    ) {
        // Title & Reset
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "64-BIT FLOAT DSP ENGINE",
                    color = AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.1.sp
                )
                Text(
                    text = "One3 Audio Studio",
                    color = TextPrimary,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            LiquidGlassChip(
                text = "Reset",
                selected = false,
                onClick = { viewModel.resetDspToCleanReference() }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Live Signal & Clip Protection Meter Card
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(),
            highlightBorder = dspState.bitPerfectBypass
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${telemetry.sampleRateHz / 1000.0} kHz • ${telemetry.outputEncodingName}",
                        color = if (telemetry.isHiRes) AccentGold else AccentCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (dspState.bitPerfectBypass) "BIT-PERFECT DIRECT" else "ANTI-CLIP ON",
                        color = if (dspState.bitPerfectBypass) AccentGold else AccentMint,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(8.dp))
                PeakMeterBar(
                    peakDb = telemetry.peakLevelDb,
                    limiterTriggered = telemetry.limiterTriggered,
                    gainReductionDb = telemetry.gainReductionDb
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Sub-tabs
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(tabs.indices.toList()) { idx ->
                LiquidGlassChip(
                    text = tabs[idx],
                    selected = activeTab == idx,
                    onClick = { activeTab = idx }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        when (activeTab) {
            0 -> EqAndToneTab(dspState = dspState, viewModel = viewModel)
            1 -> SurroundTab(dspState = dspState, outputRoute = outputRoute, viewModel = viewModel)
            2 -> ReverbTab(dspState = dspState, viewModel = viewModel)
            3 -> HiResLhdcTab(
                dspState = dspState,
                telemetry = telemetry,
                outputRoute = outputRoute,
                viewModel = viewModel,
                onOpenCodecSettings = { AudioRouteMonitor.openDeveloperCodecSettings(context) }
            )
        }

        Spacer(modifier = Modifier.height(if (compactOverlay) 24.dp else 110.dp))
    }
}

@Composable
private fun EqAndToneTab(
    dspState: DspState,
    viewModel: PlayerViewModel
) {
    val active = !dspState.bitPerfectBypass

    // 1. Headroom & Anti-Distortion Control (The core fix for Hi-Res/LHDC crackling)
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            GlassToggleRow(
                title = "Anti-Clip Soft-Knee Limiter",
                subtitle = "Prevents sound distortion (fatna) on LHDC 5.0 & high Bass/Treble",
                checked = dspState.limiterEnabled,
                onCheckedChange = { on -> viewModel.updateDsp { it.copy(limiterEnabled = on) } },
                accentColor = AccentMint
            )
            Spacer(modifier = Modifier.height(4.dp))
            LabeledSlider(
                title = "LHDC / No-DVC Headroom",
                valueText = "${String.format("%.1f", dspState.autoHeadroomDb)} dB",
                value = dspState.autoHeadroomDb,
                valueRange = -12f..0f,
                enabled = active,
                accentColor = AccentMint,
                onValueChange = { v -> viewModel.updateDsp { it.copy(autoHeadroomDb = v) } }
            )
            LabeledSlider(
                title = "Preamp Gain",
                valueText = "${String.format("%+.1f", dspState.preampDb)} dB",
                value = dspState.preampDb,
                valueRange = -12f..6f,
                enabled = active,
                onValueChange = { v -> viewModel.updateDsp { it.copy(preampDb = v) } }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 2. Dedicated Tone Stage (Poweramp-style Bass & Treble Shelves with Freq & Q)
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            GlassToggleRow(
                title = "Bass & Treble Tone Engine",
                subtitle = "64-bit Low-Shelf Bass & High-Shelf Treble with Subsonic 20Hz protection",
                checked = dspState.toneEnabled && active,
                onCheckedChange = { on ->
                    viewModel.updateDsp { it.copy(toneEnabled = on, bitPerfectBypass = false) }
                },
                accentColor = AccentGold
            )
            Spacer(modifier = Modifier.height(6.dp))
            LabeledSlider(
                title = "Bass Boost (${dspState.bassFreqHz.toInt()} Hz)",
                valueText = "${String.format("%+.1f", dspState.bassGainDb)} dB",
                value = dspState.bassGainDb,
                valueRange = -12f..15f,
                enabled = dspState.toneEnabled && active,
                accentColor = AccentGold,
                onValueChange = { v -> viewModel.updateDsp { it.copy(bassGainDb = v) } }
            )
            LabeledSlider(
                title = "Bass Cutoff Frequency",
                valueText = "${dspState.bassFreqHz.toInt()} Hz",
                value = dspState.bassFreqHz,
                valueRange = 50f..180f,
                enabled = dspState.toneEnabled && active,
                accentColor = AccentGold,
                onValueChange = { v -> viewModel.updateDsp { it.copy(bassFreqHz = v) } }
            )
            Spacer(modifier = Modifier.height(4.dp))
            LabeledSlider(
                title = "Treble Sparkle (${String.format("%.1f", dspState.trebleFreqHz / 1000f)} kHz)",
                valueText = "${String.format("%+.1f", dspState.trebleGainDb)} dB",
                value = dspState.trebleGainDb,
                valueRange = -12f..15f,
                enabled = dspState.toneEnabled && active,
                accentColor = AccentCyan,
                onValueChange = { v -> viewModel.updateDsp { it.copy(trebleGainDb = v) } }
            )
            LabeledSlider(
                title = "Treble Cutoff Frequency",
                valueText = "${String.format("%.1f", dspState.trebleFreqHz / 1000f)} kHz",
                value = dspState.trebleFreqHz,
                valueRange = 4000f..14000f,
                enabled = dspState.toneEnabled && active,
                accentColor = AccentCyan,
                onValueChange = { v -> viewModel.updateDsp { it.copy(trebleFreqHz = v) } }
            )
            GlassToggleRow(
                title = "20 Hz Subsonic Clean Filter",
                subtitle = "Removes inaudible rumble that makes speakers/earbuds crackle on bass",
                checked = dspState.subsonicFilterEnabled,
                onCheckedChange = { on -> viewModel.updateDsp { it.copy(subsonicFilterEnabled = on) } }
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    // 3. 10-Band Audiophile Equalizer
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            GlassToggleRow(
                title = "10-Band Audiophile Equalizer",
                subtitle = "Preset: ${dspState.eqPresetName}",
                checked = dspState.eqEnabled && active,
                onCheckedChange = { on ->
                    viewModel.updateDsp { it.copy(eqEnabled = on, bitPerfectBypass = false) }
                }
            )
            Spacer(modifier = Modifier.height(8.dp))

            // Preset selector
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DspPresets.EQ_PRESETS) { preset ->
                    LiquidGlassChip(
                        text = preset.name,
                        selected = dspState.eqPresetName == preset.name,
                        onClick = { viewModel.applyEqPreset(preset) }
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            EqCurveCanvas(
                bandsDb = dspState.eqBandsDb,
                enabled = dspState.eqEnabled && active
            )
            Spacer(modifier = Modifier.height(10.dp))

            // 10 Precision Band Sliders
            DspPresets.BAND_LABELS.forEachIndexed { idx, label ->
                val bandDb = dspState.eqBandsDb.getOrElse(idx) { 0f }
                LabeledSlider(
                    title = "$label Hz",
                    valueText = "${String.format("%+.1f", bandDb)} dB",
                    value = bandDb,
                    valueRange = -12f..12f,
                    enabled = dspState.eqEnabled && active,
                    onValueChange = { v -> viewModel.setEqBand(idx, v) }
                )
            }
        }
    }
}

@Composable
private fun SurroundTab(
    dspState: DspState,
    outputRoute: OutputRouteInfo,
    viewModel: PlayerViewModel
) {
    val active = !dspState.bitPerfectBypass

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            GlassToggleRow(
                title = "3D Surround Sound & StereoX",
                subtitle = "Mid/Side stage widener + Haas binaural 3D externalization (phase-safe)",
                checked = dspState.surroundEnabled && active,
                onCheckedChange = { on ->
                    viewModel.updateDsp { it.copy(surroundEnabled = on, bitPerfectBypass = false) }
                },
                accentColor = AccentCyan
            )
            Spacer(modifier = Modifier.height(10.dp))

            // Quick Surround Presets
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassChip(
                    text = "Natural Wide",
                    selected = dspState.surroundEnabled && dspState.stereoWidth in 1.15f..1.35f,
                    onClick = {
                        viewModel.updateDsp {
                            it.copy(surroundEnabled = true, bitPerfectBypass = false, stereoWidth = 1.25f, surroundDepth = 0.35f)
                        }
                    }
                )
                LiquidGlassChip(
                    text = "Cinema 3D",
                    selected = dspState.surroundEnabled && dspState.surroundDepth >= 0.65f,
                    onClick = {
                        viewModel.updateDsp {
                            it.copy(surroundEnabled = true, bitPerfectBypass = false, stereoWidth = 1.55f, surroundDepth = 0.72f)
                        }
                    }
                )
                LiquidGlassChip(
                    text = "Max Stage",
                    selected = dspState.surroundEnabled && dspState.stereoWidth >= 1.75f,
                    onClick = {
                        viewModel.updateDsp {
                            it.copy(surroundEnabled = true, bitPerfectBypass = false, stereoWidth = 1.85f, surroundDepth = 0.85f)
                        }
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            LabeledSlider(
                title = "StereoX Soundstage Width",
                valueText = "${(dspState.stereoWidth * 100).toInt()}%",
                value = dspState.stereoWidth,
                valueRange = 0f..2.0f,
                enabled = dspState.surroundEnabled && active,
                onValueChange = { v -> viewModel.updateDsp { it.copy(stereoWidth = v) } }
            )

            LabeledSlider(
                title = "3D Binaural Surround Depth",
                valueText = "${(dspState.surroundDepth * 100).toInt()}%",
                value = dspState.surroundDepth,
                valueRange = 0f..1.0f,
                enabled = dspState.surroundEnabled && active,
                accentColor = AccentMint,
                onValueChange = { v -> viewModel.updateDsp { it.copy(surroundDepth = v) } }
            )

            LabeledSlider(
                title = "Left / Right Balance",
                valueText = when {
                    dspState.balance < -0.05f -> "L ${(-dspState.balance * 100).toInt()}%"
                    dspState.balance > 0.05f -> "R ${(dspState.balance * 100).toInt()}%"
                    else -> "Center"
                },
                value = dspState.balance,
                valueRange = -1f..1f,
                enabled = active,
                accentColor = AccentGold,
                onValueChange = { v -> viewModel.updateDsp { it.copy(balance = v) } }
            )

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Android Hardware Spatializer: " +
                    if (outputRoute.spatializerAvailable) {
                        if (outputRoute.spatializerEnabled) "Available & Active" else "Available (Enable in System Sound Settings)"
                    } else {
                        "Using One3 64-bit Binaural Surround Engine"
                    },
                color = TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}

@Composable
private fun ReverbTab(
    dspState: DspState,
    viewModel: PlayerViewModel
) {
    val active = !dspState.bitPerfectBypass

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            GlassToggleRow(
                title = "Studio Reverb Engine",
                subtitle = "64-bit sample-rate scaled Freeverb (44.1 / 48 / 96 / 192 kHz clean)",
                checked = dspState.reverbEnabled && active,
                onCheckedChange = { on ->
                    viewModel.updateDsp { it.copy(reverbEnabled = on, bitPerfectBypass = false) }
                },
                accentColor = AccentGold
            )

            Spacer(modifier = Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(DspPresets.REVERB_PRESETS) { preset ->
                    LiquidGlassChip(
                        text = preset.name,
                        selected = dspState.reverbPresetName == preset.name,
                        onClick = { viewModel.applyReverbPreset(preset) },
                        accentColor = AccentGold
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))
            LabeledSlider(
                title = "Room Size",
                valueText = "${(dspState.reverbRoomSize * 100).toInt()}%",
                value = dspState.reverbRoomSize,
                valueRange = 0.1f..0.98f,
                enabled = dspState.reverbEnabled && active,
                accentColor = AccentGold,
                onValueChange = { v -> viewModel.updateDsp { it.copy(reverbRoomSize = v, reverbPresetName = "Custom") } }
            )
            LabeledSlider(
                title = "Damping (High-Freq Softness)",
                valueText = "${(dspState.reverbDamping * 100).toInt()}%",
                value = dspState.reverbDamping,
                valueRange = 0.05f..0.95f,
                enabled = dspState.reverbEnabled && active,
                accentColor = AccentGold,
                onValueChange = { v -> viewModel.updateDsp { it.copy(reverbDamping = v, reverbPresetName = "Custom") } }
            )
            LabeledSlider(
                title = "Wet / Dry Mix",
                valueText = "${(dspState.reverbMix * 100).toInt()}%",
                value = dspState.reverbMix,
                valueRange = 0f..0.75f,
                enabled = dspState.reverbEnabled && active,
                accentColor = AccentCyan,
                onValueChange = { v -> viewModel.updateDsp { it.copy(reverbMix = v, reverbPresetName = "Custom") } }
            )
            LabeledSlider(
                title = "Reverb Stereo Width",
                valueText = "${(dspState.reverbWidth * 100).toInt()}%",
                value = dspState.reverbWidth,
                valueRange = 0f..1.0f,
                enabled = dspState.reverbEnabled && active,
                accentColor = AccentMint,
                onValueChange = { v -> viewModel.updateDsp { it.copy(reverbWidth = v, reverbPresetName = "Custom") } }
            )
        }
    }
}

@Composable
private fun HiResLhdcTab(
    dspState: DspState,
    telemetry: AudioTelemetry,
    outputRoute: OutputRouteInfo,
    viewModel: PlayerViewModel,
    onOpenCodecSettings: () -> Unit
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("Active Audio Route", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(4.dp))
            Text(outputRoute.deviceName, color = TextPrimary, fontSize = 17.sp, fontWeight = FontWeight.Bold)
            Text(outputRoute.routeType, color = TextSecondary, fontSize = 12.sp)
            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Pipeline: ${telemetry.inputEncodingName} → 64-bit Double DSP → ${telemetry.outputEncodingName} @ ${telemetry.sampleRateHz} Hz (${telemetry.channelCount}ch)",
                color = AccentMint,
                fontSize = 11.sp,
                fontWeight = FontWeight.Medium
            )

            Spacer(modifier = Modifier.height(12.dp))
            GlassToggleRow(
                title = "Bit-Perfect Direct Bypass",
                subtitle = "Skips EQ, Tone, Surround & Reverb for 100% untouched Hi-Res PCM",
                checked = dspState.bitPerfectBypass,
                onCheckedChange = { on -> viewModel.updateDsp { it.copy(bitPerfectBypass = on) } },
                accentColor = AccentGold
            )
            GlassToggleRow(
                title = "32-bit Float Hi-Res Output",
                subtitle = "Sends 32-bit float directly to Android AudioTrack (applies on next track)",
                checked = dspState.hiResFloatOutput,
                onCheckedChange = { on -> viewModel.updateDsp { it.copy(hiResFloatOutput = on) } },
                accentColor = AccentCyan
            )
        }
    }

    Spacer(modifier = Modifier.height(12.dp))

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text("LHDC 5.0 Zero-Distortion Checklist", color = AccentGold, fontSize = 14.sp, fontWeight = FontWeight.Bold)
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                "1. Keep Anti-Clip Limiter ON and Headroom around -6 dB when boosting Bass/EQ over Bluetooth LHDC 5.0.
" +
                    "2. In Android Developer Options, set Bluetooth Audio Codec to LHDC V5, Sample Rate 96 kHz / 192 kHz, Bits Per Sample 24-bit, and Bitrate 900-1000 kbps.
" +
                    "3. Disable conflicting phone Dolby/system EQ effects while One3 DSP is active.",
                color = TextSecondary,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = onOpenCodecSettings,
                colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color.Black),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Open Bluetooth / LHDC 5.0 Settings", fontWeight = FontWeight.Bold)
            }
        }
    }
}
