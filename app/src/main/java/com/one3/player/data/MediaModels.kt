package com.one3.player.data

import android.net.Uri

data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val title: String,
    val subtitle: String,
    val folderName: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val formatBadge: String,
    val isVideo: Boolean,
    val isHiRes: Boolean = false,
    val width: Int = 0,
    val height: Int = 0
)

data class TrackOption(
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean
)
