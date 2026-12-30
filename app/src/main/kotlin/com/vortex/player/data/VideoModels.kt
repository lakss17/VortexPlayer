package com.vortex.player.data

import kotlinx.serialization.Serializable
import java.util.Locale
import kotlin.math.abs

@Serializable
enum class DecoderMode(val mpvValue: String, val label: String, val description: String) {
    HW_PLUS("mediacodec", "HW+", "Zero-copy MediaCodec hardware decoding (lowest battery)"),
    HW_COPY("mediacodec-copy", "HW", "Hardware decode with full Video Lab filter & shader pipeline"),
    SW("no", "SW", "Multi-threaded FFmpeg software decoding (plays every exotic codec)")
}

enum class AspectMode(val label: String) {
    FIT("Fit"),
    FILL("Crop / Fill"),
    STRETCH("Stretch"),
    RATIO_16_9("16:9"),
    RATIO_4_3("4:3"),
    RATIO_21_9("21:9 Cinema")
}

enum class ToneMappingMode(val mpvValue: String, val label: String) {
    AUTO("auto", "Auto"),
    BT_2446A("bt.2446a", "BT.2446a (HDR)"),
    SPLINE("spline", "Spline"),
    HABLE("hable", "Hable Filmic"),
    REINHARD("reinhard", "Reinhard"),
    MOBIUS("mobius", "Mobius"),
    CLIP("clip", "Clip")
}

enum class EqPreset(val label: String, val bands: List<Float>) {
    FLAT("Flat", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    CINEMA("Cinema", listOf(4f, 3.5f, 2f, 0.5f, -0.5f, 0.5f, 2f, 3f, 2.5f, 1.5f)),
    BASS_BOOST("Bass Boost", listOf(7f, 6f, 4.5f, 2f, 0f, 0f, 0f, 0.5f, 1f, 1f)),
    VOCAL("Vocal Clarity", listOf(-2f, -1.5f, 0f, 2.5f, 4.5f, 5f, 3.5f, 1.5f, 0f, -1f)),
    NIGHT("Night Mode", listOf(-4f, -3f, -1f, 1.5f, 3.5f, 4f, 2.5f, 0f, -2f, -3f)),
    CONCERT("Live Concert", listOf(3f, 2.5f, 1f, 0f, 1.5f, 2.5f, 3.5f, 4f, 3.5f, 2.5f)),
    CUSTOM("Custom", listOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f))
}

val EQ_FREQUENCIES = listOf(32, 64, 125, 250, 500, 1000, 2000, 4000, 8000, 16000)

data class VideoItem(
    val id: Long,
    val uriString: String,
    val filePath: String?,
    val title: String,
    val extension: String,
    val folderName: String,
    val folderPath: String,
    val sizeBytes: Long,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val dateAddedSec: Long
) {
    val resolutionLabel: String
        get() = when {
            height >= 2160 || width >= 3840 -> "4K UHD"
            height >= 1440 || width >= 2560 -> "2K QHD"
            height >= 1080 || width >= 1920 -> "1080p"
            height >= 720 || width >= 1280 -> "720p"
            height > 0 -> "${height}p"
            else -> ""
        }
}

data class VideoFolder(
    val name: String,
    val path: String,
    val videos: List<VideoItem>
) {
    val videoCount: Int get() = videos.size
    val totalSizeBytes: Long get() = videos.sumOf { it.sizeBytes }
}

@Serializable
data class WatchHistoryEntry(
    val uriString: String,
    val title: String,
    val extension: String,
    val positionSec: Double,
    val durationSec: Double,
    val timestampMs: Long,
    val isStream: Boolean = false
) {
    val progress: Float
        get() = if (durationSec > 1.0) (positionSec / durationSec).toFloat().coerceIn(0f, 1f) else 0f
}

@Serializable
data class SavedStream(
    val id: String,
    val name: String,
    val url: String,
    val protocol: String,
    val addedAtMs: Long
)

@Serializable
enum class UserGender(val label: String, val adCode: String) {
    MALE("Laki-laki", "male"),
    FEMALE("Perempuan", "female"),
    OTHER("Lainnya", "other")
}

@Serializable
data class UserProfile(
    val displayName: String = "",
    val email: String = "",
    val authProvider: String = "email", // "google" or "email"
    val passwordHash: String = "",
    val googleIdToken: String = "",
    val gender: UserGender? = null,
    val age: Int? = null,
    val location: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val isLoggedIn: Boolean = false,
    val updatedAtMs: Long = 0L
) {
    val ageBracket: String
        get() = when (age) {
            null -> "unknown"
            in 0..17 -> "under_18"
            in 18..24 -> "18_24"
            in 25..34 -> "25_34"
            in 35..44 -> "35_44"
            in 45..54 -> "45_54"
            else -> "55_plus"
        }
}

data class PlaylistEntry(
    val uriString: String,
    val title: String,
    val extension: String,
    val isStream: Boolean = false
)

@Serializable
data class AppSettings(
    val defaultDecoder: DecoderMode = DecoderMode.HW_COPY,
    val autoResume: Boolean = true,
    val doubleTapSeekSec: Int = 10,
    val defaultSubScale: Float = 1.0f,
    val defaultBackgroundAudio: Boolean = false,
    val hardwareDeband: Boolean = false,
    val autoEnterPip: Boolean = true
)

data class PlayerTrack(
    val id: Int,
    val type: String, // "video", "audio", "sub"
    val title: String,
    val lang: String,
    val codec: String,
    val selected: Boolean,
    val isDefault: Boolean,
    val channels: String = "",
    val sampleRate: Int = 0
) {
    val displayLabel: String
        get() = buildString {
            if (title.isNotBlank()) append(title)
            if (lang.isNotBlank()) {
                if (isNotEmpty()) append(" • ")
                append(lang.uppercase(Locale.US))
            }
            if (codec.isNotBlank()) {
                if (isNotEmpty()) append(" [")
                append(codec.uppercase(Locale.US))
                if (channels.isNotBlank()) append(" $channels")
                if (contains("[")) append("]")
            }
            if (isEmpty()) append("Track #$id")
        }
}

data class VideoChapter(
    val index: Int,
    val title: String,
    val timeSec: Double
)

data class VideoColorSettings(
    val brightness: Int = 0,     // -100..100
    val contrast: Int = 0,       // -100..100
    val saturation: Int = 0,     // -100..100
    val gamma: Int = 0,          // -100..100
    val hue: Int = 0,            // -100..100
    val deband: Boolean = false,
    val deinterlace: Boolean = false,
    val mirrorH: Boolean = false,
    val flipV: Boolean = false,
    val rotationDeg: Int = 0,
    val toneMapping: ToneMappingMode = ToneMappingMode.AUTO
)

data class TelemetryStats(
    val container: String = "-",
    val videoCodec: String = "-",
    val width: Int = 0,
    val height: Int = 0,
    val fps: Double = 0.0,
    val pixelFormat: String = "-",
    val hwdecCurrent: String = "no",
    val videoBitrateKbps: Double = 0.0,
    val audioCodec: String = "-",
    val audioChannels: String = "-",
    val audioSampleRate: Int = 0,
    val avSyncMs: Double = 0.0,
    val droppedFrames: Int = 0,
    val cacheDurationSec: Double = 0.0
)

object SupportedFormats {
    val VIDEO_EXTENSIONS: Set<String> = setOf(
        "mp4", "m4v", "mkv", "avi", "flv", "f4v", "wmv", "asf", "mov", "qt",
        "webm", "ts", "m2ts", "mts", "3gp", "3g2", "rmvb", "rm", "vob",
        "ogv", "ogm", "ogg", "mpg", "mpeg", "m2v", "divx", "xvid", "mxf",
        "wtv", "iso", "dv", "amv", "nsv", "yuv", "y4m", "m3u8", "mpd", "bik", "smk"
    )

    val SUBTITLE_EXTENSIONS: Set<String> = setOf(
        "srt", "ass", "ssa", "vtt", "sub", "idx", "sup", "pgs", "smi", "sami", "lrc", "ttml"
    )

    val STREAM_PROTOCOLS: List<String> = listOf(
        "HLS (.m3u8)", "DASH (.mpd)", "RTSP", "RTMP / RTMPS", "HTTP / HTTPS", "UDP / RTP", "MMS", "SMB / FTP"
    )

    fun extractExtension(nameOrPath: String): String {
        val clean = nameOrPath.substringBefore('?').substringBefore('#')
        val ext = clean.substringAfterLast('.', "").lowercase(Locale.US)
        return if (ext.length in 1..6 && ext.all { it.isLetterOrDigit() }) ext else "vid"
    }

    fun detectProtocol(url: String): String {
        val lower = url.lowercase(Locale.US)
        return when {
            lower.contains(".m3u8") -> "HLS"
            lower.contains(".mpd") -> "DASH"
            lower.startsWith("rtsp://") -> "RTSP"
            lower.startsWith("rtmp://") || lower.startsWith("rtmps://") -> "RTMP"
            lower.startsWith("smb://") -> "SMB"
            lower.startsWith("ftp://") -> "FTP"
            lower.startsWith("udp://") || lower.startsWith("rtp://") -> "UDP/RTP"
            lower.startsWith("https://") -> "HTTPS"
            lower.startsWith("http://") -> "HTTP"
            else -> "STREAM"
        }
    }
}

fun formatTimeSec(seconds: Double): String {
    if (!seconds.isFinite() || seconds < 0) return "00:00"
    val total = seconds.toLong()
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) {
        String.format(Locale.US, "%d:%02d:%02d", h, m, s)
    } else {
        String.format(Locale.US, "%02d:%02d", m, s)
    }
}

fun formatDeltaSec(deltaSeconds: Double): String {
    val sign = if (deltaSeconds >= 0) "+" else "-"
    return "$sign${formatTimeSec(abs(deltaSeconds))}"
}

fun formatFileSize(bytes: Long): String {
    if (bytes <= 0L) return ""
    val kb = bytes / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> String.format(Locale.US, "%.2f GB", gb)
        mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
        else -> String.format(Locale.US, "%.0f KB", kb)
    }
}
