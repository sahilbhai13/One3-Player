package com.one3.player.data

import android.content.ContentUris
import android.content.Context
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MediaRepository(private val context: Context) {

    suspend fun loadVideos(): List<MediaEntry> = withContext(Dispatchers.IO) {
        val list = mutableListOf<MediaEntry>()
        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT
        )
        val sortOrder = "${MediaStore.Video.Media.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                null,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Unknown Video"
                    val duration = cursor.getLong(durCol)
                    val size = cursor.getLong(sizeCol)
                    val folder = cursor.getString(bucketCol) ?: "Videos"
                    val width = cursor.getInt(wCol)
                    val height = cursor.getInt(hCol)
                    val ext = displayName.substringAfterLast('.', "MP4").uppercase().take(5)
                    val resTag = when {
                        height >= 2160 || width >= 3840 -> "4K"
                        height >= 1080 -> "1080P"
                        height >= 720 -> "720P"
                        else -> ext
                    }
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

                    list.add(
                        MediaEntry(
                            id = id,
                            uri = uri,
                            title = displayName.substringBeforeLast('.'),
                            subtitle = "$folder • ${formatSize(size)}",
                            folderName = folder,
                            durationMs = duration,
                            sizeBytes = size,
                            formatBadge = "$ext • $resTag",
                            isVideo = true,
                            isHiRes = height >= 1080,
                            width = width,
                            height = height
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        list
    }

    suspend fun loadAudio(): List<MediaEntry> = withContext(Dispatchers.IO) {
        val list = mutableListOf<MediaEntry>()
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.DISPLAY_NAME,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.SIZE
        )
        val selection = "${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_MODIFIED} DESC"

        try {
            context.contentResolver.query(
                MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Audio Track"
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val artist = cursor.getString(artistCol)?.takeIf { it != "<unknown>" && it.isNotBlank() }
                        ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf { it.isNotBlank() } ?: "Music"
                    val duration = cursor.getLong(durCol)
                    val size = cursor.getLong(sizeCol)
                    val ext = displayName.substringAfterLast('.', "MP3").uppercase().take(5)
                    val isHiRes = ext in setOf("FLAC", "WAV", "ALAC", "AIF", "AIFF", "DSF", "DFF")
                    val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id)

                    list.add(
                        MediaEntry(
                            id = id,
                            uri = uri,
                            title = title,
                            subtitle = "$artist • $album",
                            folderName = album,
                            durationMs = duration,
                            sizeBytes = size,
                            formatBadge = if (isHiRes) "$ext HI-RES" else ext,
                            isVideo = false,
                            isHiRes = isHiRes
                        )
                    )
                }
            }
        } catch (_: Exception) {
        }
        list
    }

    private fun formatSize(bytes: Long): String {
        val mb = bytes / (1024.0 * 1024.0)
        return if (mb >= 1024.0) {
            String.format("%.2f GB", mb / 1024.0)
        } else {
            String.format("%.1f MB", mb)
        }
    }
}
