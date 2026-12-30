package com.vortex.player.utils

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

object ShareHelper {

    fun shareMedia(
        context: Context,
        uriString: String,
        title: String,
        isStream: Boolean
    ) {
        if (uriString.isBlank()) {
            Toast.makeText(context, "No media available to share", Toast.LENGTH_SHORT).show()
            return
        }

        runCatching {
            if (isStream ||
                uriString.startsWith("http://", true) ||
                uriString.startsWith("https://", true) ||
                uriString.startsWith("rtsp://", true) ||
                uriString.startsWith("rtmp://", true) ||
                uriString.startsWith("mms://", true)
            ) {
                val textIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, title.ifBlank { "VortexPlayer Stream" })
                    putExtra(Intent.EXTRA_TEXT, "$title\n$uriString")
                }
                context.startActivity(Intent.createChooser(textIntent, "Share Stream"))
                return
            }

            val parsed = Uri.parse(uriString)
            val shareUri: Uri = when (parsed.scheme) {
                "content" -> parsed
                "file", null -> {
                    val file = File(parsed.path ?: uriString)
                    if (!file.exists()) {
                        Toast.makeText(context, "Video file not found on storage", Toast.LENGTH_SHORT).show()
                        return
                    }
                    FileProvider.getUriForFile(
                        context,
                        "${context.packageName}.fileprovider",
                        file
                    )
                }
                else -> parsed
            }

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, shareUri)
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TITLE, title)
                clipData = ClipData.newRawUri(title, shareUri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(sendIntent, "Share Video").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(chooser)
        }.onFailure { err ->
            Toast.makeText(
                context,
                "Unable to share media: ${err.localizedMessage ?: "Unsupported source"}",
                Toast.LENGTH_SHORT
            ).show()
        }
    }
}
