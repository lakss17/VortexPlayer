package com.vortex.player.data

import android.content.ContentUris
import android.content.Context
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaScanner(private val context: Context) {

    suspend fun scanAllVideos(): List<VideoItem> = withContext(Dispatchers.IO) {
        val resultMap = LinkedHashMap<String, VideoItem>()

        // 1. Primary fast scan via MediaStore.Video
        queryMediaStoreVideos(resultMap)

        // 2. Deep scan via MediaStore.Files for exotic video containers
        //    (MKV, FLV, RMVB, VOB, TS, M2TS, AVI, WMV, DIVX, MXF, WTV, ISO, etc.)
        queryExoticFiles(resultMap)

        resultMap.values.sortedByDescending { it.dateAddedSec }
    }

    private fun queryMediaStoreVideos(out: MutableMap<String, VideoItem>) {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = arrayOf(
            MediaStore.Video.Media._ID,
            MediaStore.Video.Media.DISPLAY_NAME,
            MediaStore.Video.Media.DURATION,
            MediaStore.Video.Media.SIZE,
            MediaStore.Video.Media.WIDTH,
            MediaStore.Video.Media.HEIGHT,
            MediaStore.Video.Media.DATE_ADDED,
            MediaStore.Video.Media.DATA,
            MediaStore.Video.Media.BUCKET_DISPLAY_NAME
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                null,
                null,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: continue
                    val size = cursor.getLong(sizeCol)
                    if (size <= 0L) continue

                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val parentFile = path?.let { File(it).parentFile }
                    val folderName = (if (bucketCol >= 0) cursor.getString(bucketCol) else null)
                        ?: parentFile?.name
                        ?: "Internal Storage"
                    val folderPath = parentFile?.absolutePath ?: folderName

                    val ext = SupportedFormats.extractExtension(displayName)
                    val title = displayName.substringBeforeLast('.', displayName)
                    val dedupeKey = path ?: contentUri.toString()

                    out[dedupeKey] = VideoItem(
                        id = id,
                        uriString = contentUri.toString(),
                        filePath = path,
                        title = title,
                        extension = ext,
                        folderName = folderName,
                        folderPath = folderPath,
                        sizeBytes = size,
                        durationMs = cursor.getLong(durCol).coerceAtLeast(0L),
                        width = cursor.getInt(widthCol).coerceAtLeast(0),
                        height = cursor.getInt(heightCol).coerceAtLeast(0),
                        dateAddedSec = cursor.getLong(dateCol)
                    )
                }
            }
        }
    }

    private fun queryExoticFiles(out: MutableMap<String, VideoItem>) {
        val collection = MediaStore.Files.getContentUri("external")
        val projection = arrayOf(
            MediaStore.Files.FileColumns._ID,
            MediaStore.Files.FileColumns.DISPLAY_NAME,
            MediaStore.Files.FileColumns.SIZE,
            MediaStore.Files.FileColumns.DATE_ADDED,
            MediaStore.Files.FileColumns.DATA
        )

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Files.FileColumns.SIZE} > 0",
                null,
                "${MediaStore.Files.FileColumns.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Files.FileColumns._ID)
                val nameCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DISPLAY_NAME)
                val sizeCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.SIZE)
                val dateCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATE_ADDED)
                val dataCol = cursor.getColumnIndex(MediaStore.Files.FileColumns.DATA)

                while (cursor.moveToNext()) {
                    val path = if (dataCol >= 0) cursor.getString(dataCol) else null
                    val displayName = (if (nameCol >= 0) cursor.getString(nameCol) else null)
                        ?: path?.substringAfterLast('/')
                        ?: continue

                    val ext = SupportedFormats.extractExtension(displayName)
                    if (ext !in SupportedFormats.VIDEO_EXTENSIONS) continue

                    val id = cursor.getLong(idCol)
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val dedupeKey = path ?: contentUri.toString()
                    if (out.containsKey(dedupeKey)) continue

                    val parentFile = path?.let { File(it).parentFile }
                    val folderName = parentFile?.name ?: "Files"
                    val folderPath = parentFile?.absolutePath ?: folderName
                    val title = displayName.substringBeforeLast('.', displayName)
                    val size = if (sizeCol >= 0) cursor.getLong(sizeCol) else 0L
                    val date = if (dateCol >= 0) cursor.getLong(dateCol) else 0L

                    out[dedupeKey] = VideoItem(
                        id = id,
                        uriString = contentUri.toString(),
                        filePath = path,
                        title = title,
                        extension = ext,
                        folderName = folderName,
                        folderPath = folderPath,
                        sizeBytes = size,
                        durationMs = 0L,
                        width = 0,
                        height = 0,
                        dateAddedSec = date
                    )
                }
            }
        }
    }

    fun groupByFolder(videos: List<VideoItem>): List<VideoFolder> {
        return videos.groupBy { it.folderPath }
            .map { (path, items) ->
                VideoFolder(
                    name = items.firstOrNull()?.folderName ?: "Folder",
                    path = path,
                    videos = items
                )
            }
            .sortedByDescending { it.videoCount }
    }

    companion object {
        fun resolveDisplayName(context: Context, uri: Uri): String {
            if (uri.scheme == "content") {
                runCatching {
                    context.contentResolver.query(
                        uri,
                        arrayOf(MediaStore.MediaColumns.DISPLAY_NAME),
                        null,
                        null,
                        null
                    )?.use { c ->
                        if (c.moveToFirst()) {
                            val name = c.getString(0)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
            }
            return uri.lastPathSegment?.substringAfterLast('/')?.substringBefore('?')
                ?.takeIf { it.isNotBlank() } ?: "Vortex Media"
        }
    }
}
