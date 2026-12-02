package com.one3.player.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.one3.player.data.MediaEntry
import com.one3.player.ui.components.LiquidGlassCard
import com.one3.player.ui.components.LiquidGlassChip
import com.one3.player.ui.components.formatDuration
import com.one3.player.ui.theme.AccentCyan
import com.one3.player.ui.theme.AccentGold
import com.one3.player.ui.theme.AccentMint
import com.one3.player.ui.theme.AmoledBlack
import com.one3.player.ui.theme.GlassBorder
import com.one3.player.ui.theme.TextMuted
import com.one3.player.ui.theme.TextPrimary
import com.one3.player.ui.theme.TextSecondary

@Composable
fun MediaLibraryScreen(
    title: String,
    entries: List<MediaEntry>,
    isVideoTab: Boolean,
    hasPermission: Boolean,
    onRequestPermission: () -> Unit,
    onRefresh: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onSelectEntry: (List<MediaEntry>, Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedFolder by remember { mutableStateOf("All") }
    var hiResOnly by remember { mutableStateOf(false) }

    val folders = remember(entries) {
        listOf("All") + entries.map { it.folderName }.distinct().sorted()
    }

    val filtered = remember(entries, query, selectedFolder, hiResOnly) {
        entries.filter { item ->
            val matchQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.subtitle.contains(query, ignoreCase = true)
            val matchFolder = selectedFolder == "All" || item.folderName == selectedFolder
            val matchHiRes = !hiResOnly || item.isHiRes
            matchQuery && matchFolder && matchHiRes
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(AmoledBlack)
            .padding(horizontal = 16.dp)
    ) {
        Spacer(modifier = Modifier.height(12.dp))

        // Header Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "One3 Player",
                    color = AccentCyan,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = 1.2.sp
                )
                Text(
                    text = title,
                    color = TextPrimary,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.Bold
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                LiquidGlassCard(cornerRadius = 14.dp) {
                    IconButton(onClick = onOpenFilePicker) {
                        Icon(Icons.Rounded.FolderOpen, contentDescription = "Open File", tint = TextPrimary)
                    }
                }
                LiquidGlassCard(cornerRadius = 14.dp) {
                    IconButton(onClick = onRefresh) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = TextPrimary)
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Box
        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search ${title.lowercase()}, MKV, FLAC, MP3...", color = TextMuted, fontSize = 13.sp) },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary) },
            singleLine = true,
            shape = RoundedCornerShape(16.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color(0x14FFFFFF),
                unfocusedContainerColor = Color(0x0EFFFFFF),
                focusedBorderColor = AccentCyan,
                unfocusedBorderColor = GlassBorder,
                focusedTextColor = TextPrimary,
                unfocusedTextColor = TextPrimary
            ),
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips (Folders + Hi-Res)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            if (!isVideoTab) {
                item {
                    LiquidGlassChip(
                        text = "Hi-Res (FLAC/WAV)",
                        selected = hiResOnly,
                        onClick = { hiResOnly = !hiResOnly },
                        accentColor = AccentGold
                    )
                }
            }
            items(folders) { folder ->
                LiquidGlassChip(
                    text = folder,
                    selected = selectedFolder == folder,
                    onClick = { selectedFolder = folder }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (!hasPermission) {
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onRequestPermission),
                highlightBorder = true
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text("Storage Permission Needed", color = TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        "Tap here to allow One3 Player to scan all your local videos (MKV/MP4/AVI) and Hi-Res audio (FLAC/WAV/MP3). You can also tap the Folder button above to pick any file directly.",
                        color = TextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else if (filtered.isEmpty()) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(24.dp).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = if (isVideoTab) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = TextMuted,
                        modifier = Modifier.size(40.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("No files found in this view", color = TextPrimary, fontWeight = FontWeight.SemiBold)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tap the folder icon on top-right to open any file directly.", color = TextSecondary, fontSize = 12.sp)
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 120.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                itemsIndexed(filtered, key = { _, item -> item.id }) { idx, item ->
                    MediaRowCard(
                        entry = item,
                        onClick = { onSelectEntry(filtered, idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaRowCard(
    entry: MediaEntry,
    onClick: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        cornerRadius = 18.dp
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(
                        if (entry.isHiRes) AccentGold.copy(alpha = 0.16f)
                        else Color(0x18FFFFFF)
                    )
                    .border(
                        1.dp,
                        if (entry.isHiRes) AccentGold.copy(alpha = 0.45f) else GlassBorder,
                        RoundedCornerShape(14.dp)
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when {
                        entry.isVideo -> Icons.Rounded.Movie
                        entry.isHiRes -> Icons.Rounded.HighQuality
                        else -> Icons.Rounded.MusicNote
                    },
                    contentDescription = null,
                    tint = if (entry.isHiRes) AccentGold else AccentCyan,
                    modifier = Modifier.size(26.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    color = TextPrimary,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.subtitle,
                    color = TextSecondary,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(5.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = entry.formatBadge,
                        color = if (entry.isHiRes) AccentGold else AccentCyan,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "• ${formatDuration(entry.durationMs)}",
                        color = TextMuted,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }
}

@Composable
fun MiniNowPlayingBar(
    media: MediaEntry,
    isPlaying: Boolean,
    sampleRateHz: Int,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpenDsp: () -> Unit,
    onOpenPlayer: () -> Unit,
    modifier: Modifier = Modifier
) {
    LiquidGlassCard(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer),
        cornerRadius = 22.dp,
        highlightBorder = true
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(AccentCyan.copy(alpha = 0.2f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (media.isVideo) Icons.Rounded.Movie else Icons.Rounded.MusicNote,
                    contentDescription = null,
                    tint = AccentCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = media.title,
                    color = TextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${media.formatBadge} • ${sampleRateHz / 1000.0} kHz • 64-bit DSP",
                    color = AccentMint,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1
                )
            }
            IconButton(onClick = onOpenDsp) {
                Icon(Icons.Rounded.GraphicEq, contentDescription = "DSP", tint = AccentGold)
            }
            IconButton(onClick = onTogglePlay) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = "Play/Pause",
                    tint = TextPrimary
                )
            }
            IconButton(onClick = onNext) {
                Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = TextPrimary)
            }
        }
    }
}
