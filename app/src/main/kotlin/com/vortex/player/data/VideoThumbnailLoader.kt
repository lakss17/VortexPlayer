package com.vortex.player.data

import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object VideoThumbnailLoader {
    private val cache: LruCache<String, Bitmap> = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount / 1024
    }

    suspend fun loadThumbnail(context: Context, uriString: String, filePath: String?): Bitmap? {
        cache.get(uriString)?.let { return it }

        return withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                if (!filePath.isNullOrBlank() && java.io.File(filePath).canRead()) {
                    retriever.setDataSource(filePath)
                } else {
                    retriever.setDataSource(context.applicationContext, Uri.parse(uriString))
                }
                val frame = retriever.getFrameAtTime(2_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.frameAtTime
                frame?.let { raw ->
                    val targetW = 320
                    val ratio = raw.height.toFloat() / raw.width.coerceAtLeast(1).toFloat()
                    val targetH = (targetW * ratio).toInt().coerceIn(90, 320)
                    val scaled = Bitmap.createScaledBitmap(raw, targetW, targetH, true)
                    if (scaled != raw) raw.recycle()
                    cache.put(uriString, scaled)
                    scaled
                }
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
    }
}
