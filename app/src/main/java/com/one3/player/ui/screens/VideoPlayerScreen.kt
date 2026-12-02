package com.one3.player.ui.screens

import android.app.Activity
import android.content.Context
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.view.ViewGroup
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.one3.player.ui.components.LiquidGlassCard
import com.one3.player.ui.components.LiquidGlassChip
import com.one3.player.ui.components.formatDuration
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AccentGold
import com.one3.player.ui.theme.AmoledBlack
import com.one3.player.ui.theme.TextPrimary
import com.one3.player.ui.theme.TextSecondary
import com.one3.player.viewmodel.PlayerViewModel
import kotlinx.coroutines.delay

@OptIn(UnstableApi::class)
@Composable
fun VideoPlayerScreen(
    viewModel: PlayerViewModel,
    onPickSubtitle: () -> Unit,
    onEnterPip: () -> Unit,
    onClose: (keepBackgroundAudio: Boolean) -> Unit
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }

    val currentMedia by viewModel.currentMedia.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val positionMs by viewModel.positionMs.collectAsState()
    val durationMs by viewModel.durationMs.collectAsState()
    val speed by viewModel.playbackSpeed.collectAsState()
    val resizeMode by viewModel.resizeMode.collectAsState()
    val dspState by viewModel.dspState.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val outputRoute by viewModel.outputRoute.collectAsState()
    val audioTracks by viewModel.audioTracks.collectAsState()
    val subtitleTracks by viewModel.subtitleTracks.collectAsState()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var showDspOverlay by remember { mutableStateOf(false) }
    var showTrackDialog by remember { mutableStateOf(false) }
    var gestureHudText by remember { mutableStateOf<String?>(null) }
    var brightness by remember {
        mutableFloatStateOf(
            activity?.window?.attributes?.screenBrightness?.takeIf { it > 0f } ?: 0.6f
        )
    }

    LaunchedEffect(controlsVisible, isPlaying, showDspOverlay, showTrackDialog) {
        if (controlsVisible && isPlaying && !showDspOverlay && !showTrackDialog) {
            delay(4000L)
            controlsVisible = false
        }
    }

    LaunchedEffect(gestureHudText) {
        if (gestureHudText != null) {
            delay(1100L)
            gestureHudText = null
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
    ) {
        // Native ExoPlayer Video Surface
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = viewModel.player
                    useController = false
                    keepScreenOn = true
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                }
            },
            update = { pv ->
                pv.resizeMode = resizeMode
            },
            modifier = Modifier.fillMaxSize()
        )

        // Touch Gesture Layer (Tap, Double-Tap ±10s, Left=Brightness, Right=Volume)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(isLocked) {
                    detectTapGestures(
                        onTap = { controlsVisible = !controlsVisible },
                        onDoubleTap = { offset ->
                            if (!isLocked) {
                                if (offset.x < size.width / 2f) {
                                    viewModel.seekBy(-10_000L)
                                    gestureHudText = "-10 sec"
                                } else {
                                    viewModel.seekBy(10_000L)
                                    gestureHudText = "+10 sec"
                                }
                            }
                        }
                    )
                }
                .pointerInput(isLocked) {
                    detectVerticalDragGestures { change, dragAmount ->
                        if (isLocked) return@detectVerticalDragGestures
                        val delta = -dragAmount / 500f
                        if (change.position.x < size.width / 2f) {
                            brightness = (brightness + delta).coerceIn(0.05f, 1.0f)
                            activity?.window?.let { win ->
                                val lp = win.attributes
                                lp.screenBrightness = brightness
                                win.attributes = lp
                            }
                            gestureHudText = "Brightness ${(brightness * 100).toInt()}%"
                        } else {
                            val maxVol = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC)
                            val curVol = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
                            val step = if (delta > 0.02f) 1 else if (delta < -0.02f) -1 else 0
                            if (step != 0) {
                                val nextVol = (curVol + step).coerceIn(0, maxVol)
                                audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, nextVol, 0)
                                gestureHudText = "Volume ${(nextVol * 100 / maxVol.coerceAtLeast(1))}%"
                            }
                        }
                    }
                }
        )

        // Gesture HUD Pill
        gestureHudText?.let { hud ->
            LiquidGlassCard(
                modifier = Modifier.align(Alignment.Center),
                cornerRadius = 16.dp
            ) {
                Text(
                    text = hud,
                    color = TextPrimary,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp)
                )
            }
        }

        // Player Controls Overlay
        if (controlsVisible) {
            if (isLocked) {
                LiquidGlassCard(
                    modifier = Modifier
                        .align(Alignment.CenterStart)
                        .padding(start = 20.dp),
                    cornerRadius = 50.dp
                ) {
                    IconButton(onClick = { isLocked = false }) {
                        Icon(Icons.Rounded.Lock, contentDescription = "Unlock", tint = AccentGold)
                    }
                }
            } else {
                // Top Gradient Bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(Color(0xCC000000), Color.Transparent)))
                        .padding(horizontal = 12.dp, vertical = 16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { onClose(false) }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = currentMedia?.title ?: "One3 Player",
                            color = TextPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${telemetry.sampleRateHz / 1000.0} kHz • ${if (dspState.surroundEnabled) "3D Surround" else "Stereo"} • ${if (dspState.limiterEnabled) "Anti-Clip" else "Direct"}",
                            color = AccentCyan,
                            fontSize = 11.sp
                        )
                    }
                    IconButton(onClick = { onClose(true) }) {
                        Icon(Icons.Rounded.Headphones, contentDescription = "Background Audio", tint = TextPrimary)
                    }
                    IconButton(onClick = { showTrackDialog = true }) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = "Audio & Subtitles", tint = TextPrimary)
                    }
                    IconButton(onClick = { showDspOverlay = true }) {
                        Icon(Icons.Rounded.GraphicEq, contentDescription = "One3 DSP", tint = AccentGold)
                    }
                    IconButton(onClick = onEnterPip) {
                        Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = TextPrimary)
                    }
                }

                // Center Transport Controls
                Row(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalArrangement = Arrangement.spacedBy(22.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = { viewModel.seekBy(-10_000L) }) {
                        Icon(Icons.Rounded.Replay10, contentDescription = "-10s", tint = TextPrimary, modifier = Modifier.size(34.dp))
                    }
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(Color(0x33FFFFFF))
                            .clickable { viewModel.togglePlayPause() },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            contentDescription = "Play/Pause",
                            tint = TextPrimary,
                            modifier = Modifier.size(38.dp)
                        )
                    }
                    IconButton(onClick = { viewModel.seekBy(10_000L) }) {
                        Icon(Icons.Rounded.Forward10, contentDescription = "+10s", tint = TextPrimary, modifier = Modifier.size(34.dp))
                    }
                }

                // Bottom Controls + Seekbar
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, Color(0xDD000000))))
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(formatDuration(positionMs), color = TextPrimary, fontSize = 12.sp)
                        Text(formatDuration(durationMs), color = TextSecondary, fontSize = 12.sp)
                    }
                    Slider(
                        value = if (durationMs > 0L) positionMs.toFloat() / durationMs.toFloat() else 0f,
                        onValueChange = { frac ->
                            if (durationMs > 0L) viewModel.seekTo((frac * durationMs).toLong())
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = TextPrimary,
                            activeTrackColor = AccentCyan,
                            inactiveTrackColor = Color(0x33FFFFFF)
                        )
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = "Lock", tint = TextPrimary)
                        }
                        IconButton(onClick = { viewModel.playPrevious() }) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Prev", tint = TextPrimary)
                        }
                        LiquidGlassChip(
                            text = "${String.format("%.2g", speed)}x",
                            selected = speed != 1.0f,
                            onClick = {
                                val next = when {
                                    speed < 1.0f -> 1.0f
                                    speed < 1.25f -> 1.25f
                                    speed < 1.5f -> 1.5f
                                    speed < 2.0f -> 2.0f
                                    else -> 0.75f
                                }
                                viewModel.setPlaybackSpeed(next)
                            }
                        )
                        IconButton(onClick = { viewModel.cycleResizeMode() }) {
                            Icon(Icons.Rounded.AspectRatio, contentDescription = "Resize", tint = TextPrimary)
                        }
                        IconButton(onClick = {
                            activity?.let { act ->
                                val isLand = act.resources.configuration.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
                                act.requestedOrientation = if (isLand) {
                                    ActivityInfo.SCREEN_ORIENTATION_PORTRAIT
                                } else {
                                    ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                                }
                            }
                        }) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate", tint = TextPrimary)
                        }
                        IconButton(onClick = { viewModel.playNext() }) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
                        }
                    }
                }
            }
        }

        // Floating DSP Overlay right over the playing video
        if (showDspOverlay) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(0.78f)
                    .align(Alignment.BottomCenter)
                    .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                    .background(Color(0xF5000000))
            ) {
                DspStudioScreen(
                    dspState = dspState,
                    telemetry = telemetry,
                    outputRoute = outputRoute,
                    viewModel = viewModel,
                    compactOverlay = true
                )
                IconButton(
                    onClick = { showDspOverlay = false },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp)
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close DSP", tint = TextPrimary)
                }
            }
        }

        // Audio & Subtitle Track Picker Overlay
        if (showTrackDialog) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xAA000000))
                    .clickable { showTrackDialog = false },
                contentAlignment = Alignment.Center
            ) {
                LiquidGlassCard(
                    modifier = Modifier
                        .fillMaxWidth(0.88f)
                        .clickable(enabled = false) {},
                    highlightBorder = true
                ) {
                    Column(
                        modifier = Modifier
                            .padding(18.dp)
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("Audio & Subtitle Tracks", color = TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(12.dp))

                        Text("Audio Tracks", color = AccentCyan, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        if (audioTracks.isEmpty()) {
                            Text("Default Audio Stream", color = TextSecondary, fontSize = 12.sp)
                        } else {
                            audioTracks.forEach { track ->
                                LiquidGlassChip(
                                    text = track.label,
                                    selected = track.isSelected,
                                    onClick = {
                                        viewModel.selectTrack(track, C.TRACK_TYPE_AUDIO)
                                        showTrackDialog = false
                                    }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }

                        Spacer(modifier = Modifier.height(12.dp))
                        Text("Subtitles", color = AccentGold, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            LiquidGlassChip(
                                text = "Off",
                                selected = subtitleTracks.none { it.isSelected },
                                onClick = {
                                    viewModel.disableSubtitles()
                                    showTrackDialog = false
                                }
                            )
                            LiquidGlassChip(
                                text = "+ Load SRT/VTT/ASS",
                                selected = false,
                                onClick = {
                                    showTrackDialog = false
                                    onPickSubtitle()
                                },
                                accentColor = AccentGold
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        subtitleTracks.forEach { sub ->
                            LiquidGlassChip(
                                text = sub.label,
                                selected = sub.isSelected,
                                onClick = {
                                    viewModel.selectTrack(sub, C.TRACK_TYPE_TEXT)
                                    showTrackDialog = false
                                },
                                accentColor = AccentGold
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                        }
                    }
                }
            }
        }
    }
}
