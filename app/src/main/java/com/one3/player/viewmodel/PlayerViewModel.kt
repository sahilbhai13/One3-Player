package com.one3.player.viewmodel

import android.app.Application
import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import com.one3.player.audio.AudioRouteMonitor
import com.one3.player.audio.AudioTelemetry
import com.one3.player.audio.DspPresets
import com.one3.player.audio.DspState
import com.one3.player.audio.EqPreset
import com.one3.player.audio.OutputRouteInfo
import com.one3.player.audio.ReverbPreset
import com.one3.player.data.MediaEntry
import com.one3.player.data.MediaRepository
import com.one3.player.data.TrackOption
import com.one3.player.player.One3EngineHolder
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    val player: ExoPlayer = One3EngineHolder.getOrCreatePlayer(application)
    private val dspProcessor = One3EngineHolder.dspProcessor
    private val repository = MediaRepository(application)
    private val prefs = application.getSharedPreferences("one3_dsp_prefs", Context.MODE_PRIVATE)

    val telemetry: StateFlow<AudioTelemetry> = dspProcessor.telemetry

    private val _dspState = MutableStateFlow(loadSavedDspState())
    val dspState: StateFlow<DspState> = _dspState.asStateFlow()

    private val _outputRoute = MutableStateFlow(AudioRouteMonitor.getActiveOutputRoute(application))
    val outputRoute: StateFlow<OutputRouteInfo> = _outputRoute.asStateFlow()

    private val _videos = MutableStateFlow<List<MediaEntry>>(emptyList())
    val videos: StateFlow<List<MediaEntry>> = _videos.asStateFlow()

    private val _audios = MutableStateFlow<List<MediaEntry>>(emptyList())
    val audios: StateFlow<List<MediaEntry>> = _audios.asStateFlow()

    private val _currentMedia = MutableStateFlow<MediaEntry?>(null)
    val currentMedia: StateFlow<MediaEntry?> = _currentMedia.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _positionMs = MutableStateFlow(0L)
    val positionMs: StateFlow<Long> = _positionMs.asStateFlow()

    private val _durationMs = MutableStateFlow(0L)
    val durationMs: StateFlow<Long> = _durationMs.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)
    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _resizeMode = MutableStateFlow(AspectRatioFrameLayout.RESIZE_MODE_FIT)
    val resizeMode: StateFlow<Int> = _resizeMode.asStateFlow()

    private val _audioTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val audioTracks: StateFlow<List<TrackOption>> = _audioTracks.asStateFlow()

    private val _subtitleTracks = MutableStateFlow<List<TrackOption>>(emptyList())
    val subtitleTracks: StateFlow<List<TrackOption>> = _subtitleTracks.asStateFlow()

    private val _showVideoPlayer = MutableStateFlow(false)
    val showVideoPlayer: StateFlow<Boolean> = _showVideoPlayer.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)
    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    private val _shuffleEnabled = MutableStateFlow(false)
    val shuffleEnabled: StateFlow<Boolean> = _shuffleEnabled.asStateFlow()

    private var currentQueue: List<MediaEntry> = emptyList()

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _isPlaying.value = isPlaying
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val idx = player.currentMediaItemIndex
            if (idx in currentQueue.indices) {
                _currentMedia.value = currentQueue[idx]
            }
            _durationMs.value = player.duration.coerceAtLeast(0L)
        }

        override fun onTracksChanged(tracks: Tracks) {
            parseTracks(tracks)
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_READY) {
                _durationMs.value = player.duration.coerceAtLeast(0L)
            }
        }
    }

    init {
        dspProcessor.updateState(_dspState.value)
        player.addListener(playerListener)
        startPollingLoop()
    }

    private fun startPollingLoop() {
        viewModelScope.launch {
            var tick = 0
            while (true) {
                if (player.isPlaying) {
                    _positionMs.value = player.currentPosition.coerceAtLeast(0L)
                    _durationMs.value = player.duration.coerceAtLeast(0L)
                }
                if (tick % 6 == 0) {
                    _outputRoute.value = AudioRouteMonitor.getActiveOutputRoute(getApplication())
                }
                tick++
                delay(400L)
            }
        }
    }

    fun scanLibrary() {
        viewModelScope.launch {
            _videos.value = repository.loadVideos()
            _audios.value = repository.loadAudio()
        }
    }

    fun playFromList(entries: List<MediaEntry>, startIndex: Int, openFullscreenVideo: Boolean) {
        if (entries.isEmpty() || startIndex !in entries.indices) return
        currentQueue = entries
        val items = entries.map { entry ->
            MediaItem.Builder()
                .setUri(entry.uri)
                .setMediaId(entry.id.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(entry.title)
                        .setArtist(entry.subtitle)
                        .build()
                )
                .build()
        }
        player.setMediaItems(items, startIndex, 0L)
        player.prepare()
        player.play()
        _currentMedia.value = entries[startIndex]
        _showVideoPlayer.value = openFullscreenVideo
    }

    fun openExternalUri(uri: Uri) {
        val context = getApplication<Application>()
        var fileName = "External Media"
        try {
            context.contentResolver.query(uri, null, null, null, null)?.use { c ->
                val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (nameIdx >= 0 && c.moveToFirst()) {
                    fileName = c.getString(nameIdx) ?: fileName
                }
            }
        } catch (_: Exception) {
        }
        val ext = fileName.substringAfterLast('.', "").uppercase()
        val mime = context.contentResolver.getType(uri) ?: ""
        val isVideo = mime.startsWith("video/") || ext in setOf("MP4", "MKV", "WEBM", "MOV", "AVI", "FLV", "3GP", "TS", "M4V")
        val entry = MediaEntry(
            id = System.currentTimeMillis(),
            uri = uri,
            title = fileName.substringBeforeLast('.'),
            subtitle = "External File",
            folderName = "External",
            durationMs = 0L,
            sizeBytes = 0L,
            formatBadge = ext.ifBlank { if (isVideo) "VIDEO" else "AUDIO" },
            isVideo = isVideo,
            isHiRes = ext in setOf("FLAC", "WAV", "ALAC")
        )
        playFromList(listOf(entry), 0, openFullscreenVideo = isVideo)
    }

    fun attachExternalSubtitle(subUri: Uri) {
        val current = _currentMedia.value ?: return
        val pos = player.currentPosition
        val wasPlaying = player.isPlaying
        val subPath = subUri.toString().lowercase()
        val mime = when {
            subPath.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            subPath.endsWith(".ass") || subPath.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            else -> MimeTypes.APPLICATION_SUBRIP
        }
        val subtitleConfig = MediaItem.SubtitleConfiguration.Builder(subUri)
            .setMimeType(mime)
            .setLanguage("en")
            .setLabel("External Subtitle")
            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
            .build()

        val updatedItem = MediaItem.Builder()
            .setUri(current.uri)
            .setSubtitleConfigurations(listOf(subtitleConfig))
            .build()

        player.setMediaItem(updatedItem, pos)
        player.prepare()
        if (wasPlaying) player.play()
    }

    fun closeVideoPlayer(keepAudioInBackground: Boolean = false) {
        _showVideoPlayer.value = false
        if (!keepAudioInBackground && _currentMedia.value?.isVideo == true) {
            player.pause()
        }
    }

    fun openCurrentInVideoPlayer() {
        if (_currentMedia.value != null) {
            _showVideoPlayer.value = true
        }
    }

    fun togglePlayPause() {
        if (player.isPlaying) player.pause() else player.play()
    }

    fun seekTo(ms: Long) {
        player.seekTo(ms.coerceAtLeast(0L))
        _positionMs.value = player.currentPosition
    }

    fun seekBy(deltaMs: Long) {
        seekTo(player.currentPosition + deltaMs)
    }

    fun playNext() {
        if (player.hasNextMediaItem()) player.seekToNextMediaItem()
    }

    fun playPrevious() {
        if (player.hasPreviousMediaItem()) player.seekToPreviousMediaItem()
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.25f, 2.5f)
        player.setPlaybackSpeed(clamped)
        _playbackSpeed.value = clamped
    }

    @OptIn(UnstableApi::class)
    fun cycleResizeMode() {
        _resizeMode.value = when (_resizeMode.value) {
            AspectRatioFrameLayout.RESIZE_MODE_FIT -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            AspectRatioFrameLayout.RESIZE_MODE_ZOOM -> AspectRatioFrameLayout.RESIZE_MODE_FILL
            else -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        }
    }

    fun toggleRepeatMode() {
        val next = when (_repeatMode.value) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        player.repeatMode = next
        _repeatMode.value = next
    }

    fun toggleShuffle() {
        val next = !_shuffleEnabled.value
        player.shuffleModeEnabled = next
        _shuffleEnabled.value = next
    }

    private fun parseTracks(tracks: Tracks) {
        val audios = mutableListOf<TrackOption>()
        val subs = mutableListOf<TrackOption>()

        tracks.groups.forEachIndexed { gIdx, group ->
            if (group.type == C.TRACK_TYPE_AUDIO) {
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val lang = fmt.language ?: "Track ${audios.size + 1}"
                    val ch = if (fmt.channelCount > 0) "${fmt.channelCount}ch" else ""
                    val sr = if (fmt.sampleRate > 0) "${fmt.sampleRate / 1000}kHz" else ""
                    val label = listOf(fmt.label ?: lang.uppercase(), ch, sr).filter { it.isNotBlank() }.joinToString(" • ")
                    audios.add(TrackOption(gIdx, i, label, group.isTrackSelected(i)))
                }
            } else if (group.type == C.TRACK_TYPE_TEXT) {
                for (i in 0 until group.length) {
                    val fmt = group.getTrackFormat(i)
                    val label = fmt.label ?: fmt.language?.uppercase() ?: "Subtitle ${subs.size + 1}"
                    subs.add(TrackOption(gIdx, i, label, group.isTrackSelected(i)))
                }
            }
        }
        _audioTracks.value = audios
        _subtitleTracks.value = subs
    }

    fun selectTrack(option: TrackOption, trackType: Int) {
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(trackType, false)
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, listOf(option.trackIndex)))
            .build()
        player.trackSelectionParameters = params
    }

    fun disableSubtitles() {
        val params = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
            .build()
        player.trackSelectionParameters = params
    }

    // ==================== DSP CONTROLS ====================

    fun updateDsp(transform: (DspState) -> DspState) {
        val updated = transform(_dspState.value)
        _dspState.value = updated
        dspProcessor.updateState(updated)
        saveDspState(updated)
    }

    fun applyEqPreset(preset: EqPreset) {
        updateDsp {
            it.copy(
                eqEnabled = true,
                bitPerfectBypass = false,
                eqPresetName = preset.name,
                eqBandsDb = preset.bandsDb,
                bassGainDb = preset.bassDb,
                trebleGainDb = preset.trebleDb,
                preampDb = preset.preampDb
            )
        }
    }

    fun setEqBand(index: Int, gainDb: Float) {
        updateDsp { current ->
            val mutable = current.eqBandsDb.toMutableList()
            if (index in mutable.indices) {
                mutable[index] = gainDb.coerceIn(-12f, 12f)
            }
            current.copy(
                eqEnabled = true,
                bitPerfectBypass = false,
                eqPresetName = "Custom",
                eqBandsDb = mutable
            )
        }
    }

    fun applyReverbPreset(preset: ReverbPreset) {
        updateDsp {
            it.copy(
                bitPerfectBypass = false,
                reverbEnabled = preset.enabled,
                reverbPresetName = preset.name,
                reverbRoomSize = preset.roomSize,
                reverbDamping = preset.damping,
                reverbMix = preset.mix,
                reverbWidth = preset.width
            )
        }
    }

    fun resetDspToCleanReference() {
        val fresh = DspState()
        _dspState.value = fresh
        dspProcessor.updateState(fresh)
        saveDspState(fresh)
    }

    private fun saveDspState(s: DspState) {
        prefs.edit().apply {
            putBoolean("bit_perfect", s.bitPerfectBypass)
            putBoolean("float_out", s.hiResFloatOutput)
            putFloat("preamp", s.preampDb)
            putFloat("headroom", s.autoHeadroomDb)
            putBoolean("limiter", s.limiterEnabled)
            putBoolean("subsonic", s.subsonicFilterEnabled)
            putBoolean("tone_en", s.toneEnabled)
            putFloat("bass_db", s.bassGainDb)
            putFloat("bass_hz", s.bassFreqHz)
            putFloat("bass_q", s.bassQ)
            putFloat("treble_db", s.trebleGainDb)
            putFloat("treble_hz", s.trebleFreqHz)
            putFloat("treble_q", s.trebleQ)
            putBoolean("eq_en", s.eqEnabled)
            putString("eq_preset", s.eqPresetName)
            putString("eq_bands", s.eqBandsDb.joinToString(","))
            putBoolean("sur_en", s.surroundEnabled)
            putFloat("stereo_w", s.stereoWidth)
            putFloat("sur_depth", s.surroundDepth)
            putFloat("balance", s.balance)
            putBoolean("rev_en", s.reverbEnabled)
            putString("rev_preset", s.reverbPresetName)
            putFloat("rev_room", s.reverbRoomSize)
            putFloat("rev_damp", s.reverbDamping)
            putFloat("rev_mix", s.reverbMix)
            putFloat("rev_w", s.reverbWidth)
            apply()
        }
    }

    private fun loadSavedDspState(): DspState {
        val bandsStr = prefs.getString("eq_bands", null)
        val parsedBands = bandsStr?.split(",")?.mapNotNull { it.toFloatOrNull() }
            ?.takeIf { it.size == 10 } ?: List(10) { 0f }

        return DspState(
            bitPerfectBypass = prefs.getBoolean("bit_perfect", false),
            hiResFloatOutput = prefs.getBoolean("float_out", true),
            preampDb = prefs.getFloat("preamp", 0f),
            autoHeadroomDb = prefs.getFloat("headroom", -6.0f),
            limiterEnabled = prefs.getBoolean("limiter", true),
            subsonicFilterEnabled = prefs.getBoolean("subsonic", true),
            toneEnabled = prefs.getBoolean("tone_en", true),
            bassGainDb = prefs.getFloat("bass_db", 0f),
            bassFreqHz = prefs.getFloat("bass_hz", 90f),
            bassQ = prefs.getFloat("bass_q", 0.85f),
            trebleGainDb = prefs.getFloat("treble_db", 0f),
            trebleFreqHz = prefs.getFloat("treble_hz", 9000f),
            trebleQ = prefs.getFloat("treble_q", 0.85f),
            eqEnabled = prefs.getBoolean("eq_en", true),
            eqPresetName = prefs.getString("eq_preset", "Flat") ?: "Flat",
            eqBandsDb = parsedBands,
            surroundEnabled = prefs.getBoolean("sur_en", false),
            stereoWidth = prefs.getFloat("stereo_w", 1.25f),
            surroundDepth = prefs.getFloat("sur_depth", 0.45f),
            balance = prefs.getFloat("balance", 0f),
            reverbEnabled = prefs.getBoolean("rev_en", false),
            reverbPresetName = prefs.getString("rev_preset", "Off") ?: "Off",
            reverbRoomSize = prefs.getFloat("rev_room", 0.55f),
            reverbDamping = prefs.getFloat("rev_damp", 0.45f),
            reverbMix = prefs.getFloat("rev_mix", 0.22f),
            reverbWidth = prefs.getFloat("rev_w", 0.85f)
        )
    }

    override fun onCleared() {
        player.removeListener(playerListener)
        super.onCleared()
    }
}
