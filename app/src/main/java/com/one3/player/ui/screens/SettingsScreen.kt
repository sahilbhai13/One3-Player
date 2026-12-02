package com.one3.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.one3.player.BuildConfig
import com.one3.player.audio.AudioRouteMonitor
import com.one3.player.audio.DspState
import com.one3.player.ui.components.GlassToggleRow
import com.one3.player.ui.components.LiquidGlassCard
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AccentGold
import com.one3.player.ui.theme.AccentMint
import com.one3.player.ui.theme.AmoledBlack
import com.one3.player.ui.theme.TextPrimary
import com.one3.player.ui.theme.TextSecondary
import com.one3.player.viewmodel.PlayerViewModel

@Composable
fun SettingsScreen(
    dspState: DspState,
    viewModel: PlayerViewModel
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 14.dp)
    ) {
        Text("SETTINGS & ENGINE", color = AccentCyan, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
        Text("One3 Player", color = TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(modifier = Modifier.height(14.dp))

        // Auto-Updated Version Card
        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("App Version (Auto-Updated Every Build)", color = AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "One3 Player v${BuildConfig.VERSION_NAME}",
                    color = TextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Build Code: ${BuildConfig.VERSION_CODE} • Package: ${BuildConfig.APPLICATION_ID}",
                    color = TextSecondary,
                    fontSize = 12.sp
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Every GitHub push automatically bumps versionCode & versionName so Android updates smoothly over the previous APK.",
                    color = AccentMint,
                    fontSize = 11.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        // Audio & Video Engine Preferences
        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Audio Engine Preferences", color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(8.dp))
                GlassToggleRow(
                    title = "32-bit Float Hi-Res AudioSink",
                    subtitle = "Keeps full 64-bit DSP headroom into Android AudioTrack",
                    checked = dspState.hiResFloatOutput,
                    onCheckedChange = { on -> viewModel.updateDsp { it.copy(hiResFloatOutput = on) } }
                )
                GlassToggleRow(
                    title = "Anti-Clip Limiter Protection",
                    subtitle = "Prevents distortion on LHDC 5.0, speakers, and heavy bass tracks",
                    checked = dspState.limiterEnabled,
                    onCheckedChange = { on -> viewModel.updateDsp { it.copy(limiterEnabled = on) } },
                    accentColor = AccentMint
                )
                GlassToggleRow(
                    title = "20 Hz Subsonic Filter",
                    subtitle = "Cleans ultra-low DC rumble for tighter, distortion-free bass",
                    checked = dspState.subsonicFilterEnabled,
                    onCheckedChange = { on -> viewModel.updateDsp { it.copy(subsonicFilterEnabled = on) } }
                )
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = { AudioRouteMonitor.openDeveloperCodecSettings(context) },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentCyan, contentColor = Color.Black),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Configure Bluetooth LHDC 5.0 Codec", fontWeight = FontWeight.Bold)
                }
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text("Supported Formats", color = AccentCyan, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "Video: MP4, MKV, WebM, MOV, AVI, FLV, 3GP, TS, HLS, DASH (HW + SW fallback)
" +
                        "Audio: FLAC, WAV, ALAC, MP3, Opus, OGG, M4A, AAC, PCM (44.1 / 48 / 96 / 192 kHz)
" +
                        "Subtitles: Embedded + External SRT, VTT, ASS/SSA",
                    color = TextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
            }
        }

        Spacer(modifier = Modifier.height(110.dp))
    }
}
