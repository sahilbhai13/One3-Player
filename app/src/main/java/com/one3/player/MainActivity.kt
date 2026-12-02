package com.one3.player

import android.Manifest
import android.app.PictureInPictureParams
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.util.Rational
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.one3.player.ui.components.LiquidGlassCard
import com.one3.player.ui.screens.DspStudioScreen
import com.one3.player.ui.screens.MediaLibraryScreen
import com.one3.player.ui.screens.MiniNowPlayingBar
import com.one3.player.ui.screens.SettingsScreen
import com.one3.player.ui.screens.VideoPlayerScreen
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AmoledBlack
import com.one3.player.ui.theme.One3PlayerTheme
import com.one3.player.ui.theme.TextMuted
import com.one3.player.viewmodel.PlayerViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: PlayerViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            One3PlayerTheme {
                One3RootApp(
                    viewModel = viewModel,
                    requiredPermissions = requiredMediaPermissions(),
                    hasMediaPermission = { hasAllMediaPermissions() },
                    onEnterPip = { enterVideoPip() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (intent.action == Intent.ACTION_VIEW) {
            viewModel.openExternalUri(uri)
        }
    }

    private fun requiredMediaPermissions(): Array<String> {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            arrayOf(Manifest.permission.READ_MEDIA_VIDEO, Manifest.permission.READ_MEDIA_AUDIO)
        } else {
            arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }
    }

    private fun hasAllMediaPermissions(): Boolean {
        return requiredMediaPermissions().all { perm ->
            ContextCompat.checkSelfPermission(this, perm) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun enterVideoPip() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            try {
                val params = PictureInPictureParams.Builder()
                    .setAspectRatio(Rational(16, 9))
                    .build()
                enterPictureInPictureMode(params)
            } catch (_: Exception) {
            }
        }
    }
}

private data class NavTabItem(
    val label: String,
    val icon: ImageVector
)

@Composable
private fun One3RootApp(
    viewModel: PlayerViewModel,
    requiredPermissions: Array<String>,
    hasMediaPermission: () -> Boolean,
    onEnterPip: () -> Unit
) {
    var selectedTab by remember { mutableIntStateOf(0) }
    var permissionGranted by remember { mutableStateOf(hasMediaPermission()) }

    val videos by viewModel.videos.collectAsState()
    val audios by viewModel.audios.collectAsState()
    val currentMedia by viewModel.currentMedia.collectAsState()
    val isPlaying by viewModel.isPlaying.collectAsState()
    val showVideoPlayer by viewModel.showVideoPlayer.collectAsState()
    val dspState by viewModel.dspState.collectAsState()
    val telemetry by viewModel.telemetry.collectAsState()
    val outputRoute by viewModel.outputRoute.collectAsState()

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        permissionGranted = results.values.any { it } || hasMediaPermission()
        if (permissionGranted) viewModel.scanLibrary()
    }

    val mediaFilePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.openExternalUri(it) }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.attachExternalSubtitle(it) }
    }

    LaunchedEffect(permissionGranted) {
        if (permissionGranted) {
            viewModel.scanLibrary()
        } else {
            permissionLauncher.launch(requiredPermissions)
        }
    }

    if (showVideoPlayer) {
        VideoPlayerScreen(
            viewModel = viewModel,
            onPickSubtitle = { subtitlePicker.launch(arrayOf("*/*")) },
            onEnterPip = onEnterPip,
            onClose = { keepBg -> viewModel.closeVideoPlayer(keepBg) }
        )
        return
    }

    val navItems = listOf(
        NavTabItem("Videos", Icons.Rounded.Movie),
        NavTabItem("Audio", Icons.Rounded.MusicNote),
        NavTabItem("DSP", Icons.Rounded.GraphicEq),
        NavTabItem("Settings", Icons.Rounded.Settings)
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        when (selectedTab) {
            0 -> MediaLibraryScreen(
                title = "Videos",
                entries = videos,
                isVideoTab = true,
                hasPermission = permissionGranted,
                onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                onRefresh = { viewModel.scanLibrary() },
                onOpenFilePicker = { mediaFilePicker.launch(arrayOf("*/*")) },
                onSelectEntry = { list, idx -> viewModel.playFromList(list, idx, openFullscreenVideo = true) }
            )
            1 -> MediaLibraryScreen(
                title = "Hi-Res Audio",
                entries = audios,
                isVideoTab = false,
                hasPermission = permissionGranted,
                onRequestPermission = { permissionLauncher.launch(requiredPermissions) },
                onRefresh = { viewModel.scanLibrary() },
                onOpenFilePicker = { mediaFilePicker.launch(arrayOf("*/*")) },
                onSelectEntry = { list, idx -> viewModel.playFromList(list, idx, openFullscreenVideo = false) }
            )
            2 -> DspStudioScreen(
                dspState = dspState,
                telemetry = telemetry,
                outputRoute = outputRoute,
                viewModel = viewModel
            )
            3 -> SettingsScreen(
                dspState = dspState,
                viewModel = viewModel
            )
        }

        // Bottom Floating Mini-Player + Liquid Glass Dock
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(horizontal = 14.dp, vertical = 10.dp)
        ) {
            currentMedia?.let { media ->
                MiniNowPlayingBar(
                    media = media,
                    isPlaying = isPlaying,
                    sampleRateHz = telemetry.sampleRateHz,
                    onTogglePlay = { viewModel.togglePlayPause() },
                    onNext = { viewModel.playNext() },
                    onOpenDsp = { selectedTab = 2 },
                    onOpenPlayer = {
                        if (media.isVideo) viewModel.openCurrentInVideoPlayer()
                        else selectedTab = 2
                    }
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            LiquidGlassCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 26.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 8.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceAround,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    navItems.forEachIndexed { idx, item ->
                        val active = selectedTab == idx
                        Column(
                            modifier = Modifier
                                .clickable { selectedTab = idx }
                                .padding(horizontal = 14.dp, vertical = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (active) AccentCyan else TextMuted,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = item.label,
                                color = if (active) AccentCyan else TextMuted,
                                fontSize = 10.sp,
                                fontWeight = if (active) FontWeight.Bold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }
    }
}
