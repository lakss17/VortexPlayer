package com.vortex.player.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.view.Surface
import com.vortex.player.data.AspectMode
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.EQ_FREQUENCIES
import com.vortex.player.data.EqPreset
import com.vortex.player.data.PlayerTrack
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.TelemetryStats
import com.vortex.player.data.ToneMappingMode
import com.vortex.player.data.VideoChapter
import com.vortex.player.data.VideoColorSettings
import dev.jdtech.mpv.MPVLib
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class VortexPlayerState(
    val title: String = "",
    val uriString: String = "",
    val extension: String = "",
    val isStream: Boolean = false,
    val isReady: Boolean = false,
    val isPlaying: Boolean = false,
    val isEnded: Boolean = false,
    val isBuffering: Boolean = true,
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val speed: Double = 1.0,
    val volume: Int = 100, // 0..200 (software boost > 100)
    val isMuted: Boolean = false,
    val decoderMode: DecoderMode = DecoderMode.HW_COPY,
    val aspectMode: AspectMode = AspectMode.FIT,
    val zoomLevel: Double = 0.0,
    val audioTracks: List<PlayerTrack> = emptyList(),
    val subtitleTracks: List<PlayerTrack> = emptyList(),
    val selectedAudioId: Int = -1,
    val selectedSubId: Int = -1,
    val secondarySubId: Int = -1,
    val subDelaySec: Double = 0.0,
    val subScale: Double = 1.0,
    val subPos: Int = 100,
    val subAssOverride: Boolean = false,
    val audioDelaySec: Double = 0.0,
    val chapters: List<VideoChapter> = emptyList(),
    val currentChapterIndex: Int = -1,
    val abLoopA: Double? = null,
    val abLoopB: Double? = null,
    val colorSettings: VideoColorSettings = VideoColorSettings(),
    val eqPreset: EqPreset = EqPreset.FLAT,
    val eqBands: List<Float> = EqPreset.FLAT.bands,
    val telemetry: TelemetryStats = TelemetryStats(),
    val videoWidth: Int = 16,
    val videoHeight: Int = 9,
    val backgroundAudioEnabled: Boolean = false,
    val errorMessage: String? = null
)

class VortexMpvEngine(
    private val context: Context,
    initialDecoder: DecoderMode = DecoderMode.HW_COPY,
    initialSubScale: Float = 1.0f,
    initialDeband: Boolean = false
) : MPVLib.EventObserver {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mpv: MPVLib? = null
    private var isInitialized = false
    private var surfaceAttached = false
    private var pendingLoadUri: String? = null
    private var pendingSeekSec: Double = 0.0
    private var telemetryJob: Job? = null

    private val _state = MutableStateFlow(
        VortexPlayerState(
            decoderMode = initialDecoder,
            subScale = initialSubScale.toDouble(),
            colorSettings = VideoColorSettings(deband = initialDeband)
        )
    )
    val state: StateFlow<VortexPlayerState> = _state.asStateFlow()

    @Synchronized
    fun initialize() {
        if (isInitialized) return
        val instance = MPVLib.create(appContext)
        if (instance == null) {
            _state.update { it.copy(errorMessage = "Failed to initialize libmpv native core") }
            return
        }
        mpv = instance

        // Core rendering & decoding configuration
        instance.setOptionString("config", "no")
        instance.setOptionString("vo", "gpu")
        instance.setOptionString("gpu-context", "android")
        instance.setOptionString("opengl-es", "yes")
        instance.setOptionString("hwdec", _state.value.decoderMode.mpvValue)
        instance.setOptionString("hwdec-codecs", "h264,hevc,mpeg4,mpeg2video,vp8,vp9,av1")
        instance.setOptionString("ao", "audiotrack,opensles")
        instance.setOptionString("audio-pitch-correction", "yes")
        instance.setOptionString("volume-max", "200")
        instance.setOptionString("keep-open", "yes")
        instance.setOptionString("save-position-on-quit", "no")

        // Subtitle & font rendering (ASS/SSA/SRT/VTT/PGS full fidelity)
        instance.setOptionString("sub-auto", "fuzzy")
        instance.setOptionString("sub-scale", _state.value.subScale.toString())
        instance.setOptionString("sub-font-size", "46")
        instance.setOptionString("sub-border-size", "2.5")
        instance.setOptionString("sub-shadow-offset", "1.5")
        instance.setOptionString("sub-use-margins", "yes")
        instance.setOptionString("blend-subtitles", "yes")
        instance.setOptionString("embeddedfonts", "yes")
        instance.setOptionString("sub-codepage", "UTF-8")

        // Network & stream buffering (smooth HLS/DASH/RTSP/RTMP/HTTP playback)
        instance.setOptionString("cache", "yes")
        instance.setOptionString("demuxer-max-bytes", "67108864") // 64 MiB
        instance.setOptionString("demuxer-max-back-bytes", "25165824") // 24 MiB
        instance.setOptionString("demuxer-readahead-secs", "25")
        instance.setOptionString("tls-verify", "no")
        instance.setOptionString("user-agent", "VortexPlayer/1.0 (Android; libmpv)")

        // Video quality
        instance.setOptionString("deband", if (_state.value.colorSettings.deband) "yes" else "no")
        instance.setOptionString("tone-mapping", _state.value.colorSettings.toneMapping.mpvValue)
        instance.setOptionString("screenshot-format", "png")
        instance.setOptionString("screenshot-png-compression", "4")

        instance.init()
        instance.requestLogMessages("warn")
        instance.addObserver(this)

        // Observe live playback properties
        instance.observeProperty("time-pos", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("duration", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("pause", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("eof-reached", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("paused-for-cache", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("core-idle", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("speed", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("volume", MPVLib.MpvFormat.MPV_FORMAT_DOUBLE)
        instance.observeProperty("mute", MPVLib.MpvFormat.MPV_FORMAT_FLAG)
        instance.observeProperty("video-params/w", MPVLib.MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("video-params/h", MPVLib.MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("chapter", MPVLib.MpvFormat.MPV_FORMAT_INT64)
        instance.observeProperty("track-list/count", MPVLib.MpvFormat.MPV_FORMAT_INT64)

        isInitialized = true
        startTelemetryTicker()
    }

    @Synchronized
    fun attachSurface(surface: Surface) {
        val instance = mpv ?: return
        instance.attachSurface(surface)
        instance.setOptionString("force-window", "yes")
        instance.setPropertyString("vid", "auto")
        surfaceAttached = true

        pendingLoadUri?.let { uri ->
            pendingLoadUri = null
            loadInternal(uri)
        }
    }

    @Synchronized
    fun detachSurface() {
        val instance = mpv ?: return
        surfaceAttached = false
        if (_state.value.backgroundAudioEnabled) {
            // Keep audio playing while video output is detached
            instance.setPropertyString("vid", "no")
        } else {
            instance.setPropertyBoolean("pause", true)
        }
        instance.setOptionString("force-window", "no")
        instance.detachSurface()
    }

    fun updateSurfaceSize(width: Int, height: Int) {
        if (width > 0 && height > 0) {
            runSafe { mpv?.setPropertyString("android-surface-size", "${width}x${height}") }
        }
    }

    fun loadMedia(
        uriString: String,
        title: String,
        extension: String,
        isStream: Boolean,
        startPositionSec: Double = 0.0
    ) {
        pendingSeekSec = startPositionSec
        _state.update {
            it.copy(
                title = title,
                uriString = uriString,
                extension = extension,
                isStream = isStream,
                isEnded = false,
                isBuffering = true,
                errorMessage = null,
                abLoopA = null,
                abLoopB = null
            )
        }
        if (!isInitialized) initialize()
        if (surfaceAttached) {
            loadInternal(uriString)
        } else {
            pendingLoadUri = uriString
        }
    }

    private fun loadInternal(uriString: String) {
        val instance = mpv ?: return
        val playableTarget = resolvePlayablePath(uriString)
        if (playableTarget == null) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    errorMessage = "Unable to open media source. Check storage permissions or file access."
                )
            }
            return
        }
        runSafe {
            instance.setPropertyString("ab-loop-a", "no")
            instance.setPropertyString("ab-loop-b", "no")
            instance.command(arrayOf("loadfile", playableTarget, "replace"))
            instance.setPropertyBoolean("pause", false)
        }
    }

    private fun resolvePlayablePath(uriString: String): String? {
        if (uriString.startsWith("http://", true) ||
            uriString.startsWith("https://", true) ||
            uriString.startsWith("rtsp://", true) ||
            uriString.startsWith("rtmp://", true) ||
            uriString.startsWith("rtmps://", true) ||
            uriString.startsWith("mms://", true) ||
            uriString.startsWith("mmsh://", true) ||
            uriString.startsWith("rtp://", true) ||
            uriString.startsWith("udp://", true) ||
            uriString.startsWith("smb://", true) ||
            uriString.startsWith("ftp://", true)
        ) {
            return uriString
        }

        val uri = Uri.parse(uriString)
        if (uri.scheme == "file" || uri.scheme == null) {
            val path = uri.path ?: uriString
            if (File(path).canRead()) return path
        }

        if (uri.scheme == "content") {
            // Try direct readable file path first (allows libmpv to auto-discover adjacent .srt/.ass subs!)
            val directPath = queryFilePathFromUri(uri)
            if (directPath != null && File(directPath).canRead()) {
                return directPath
            }
            // Fallback to fdclose:// via ParcelFileDescriptor (works on 100% of scoped storage / SAF URIs!)
            val pfd = runCatching { appContext.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            if (pfd != null) {
                val fd = pfd.detachFd()
                return "fdclose://$fd"
            }
        }
        return uriString
    }

    private fun queryFilePathFromUri(uri: Uri): String? {
        return runCatching {
            appContext.contentResolver.query(
                uri,
                arrayOf(MediaStore.MediaColumns.DATA),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    // --- Transport Controls ---

    fun togglePlayPause() = runSafe {
        val instance = mpv ?: return@runSafe
        val current = _state.value
        val atEof = (instance.getPropertyBoolean("eof-reached") == true) ||
            current.isEnded ||
            (current.durationSec > 1.0 && current.positionSec >= current.durationSec - 0.5)

        if (atEof) {
            instance.command(arrayOf("seek", "0", "absolute"))
            instance.setPropertyBoolean("pause", false)
            _state.update { it.copy(positionSec = 0.0, isEnded = false, isPlaying = true) }
            return@runSafe
        }

        val paused = instance.getPropertyBoolean("pause") ?: false
        instance.setPropertyBoolean("pause", !paused)
    }

    fun play() = runSafe {
        val instance = mpv ?: return@runSafe
        val current = _state.value
        val atEof = (instance.getPropertyBoolean("eof-reached") == true) ||
            current.isEnded ||
            (current.durationSec > 1.0 && current.positionSec >= current.durationSec - 0.5)
        if (atEof) {
            instance.command(arrayOf("seek", "0", "absolute"))
            _state.update { it.copy(positionSec = 0.0, isEnded = false) }
        }
        instance.setPropertyBoolean("pause", false)
    }

    fun pause() = runSafe { mpv?.setPropertyBoolean("pause", true) }

    fun seekTo(seconds: Double) = runSafe {
        val duration = _state.value.durationSec
        val target = if (duration > 0) seconds.coerceIn(0.0, duration) else seconds.coerceAtLeast(0.0)
        mpv?.command(arrayOf("seek", target.toString(), "absolute"))
        _state.update { it.copy(positionSec = target, isEnded = false) }
    }

    fun seekRelative(deltaSec: Double) = runSafe {
        mpv?.command(arrayOf("seek", deltaSec.toString(), "relative"))
        _state.update { it.copy(isEnded = false) }
    }

    fun frameStepForward() = runSafe {
        mpv?.command(arrayOf("frame-step"))
    }

    fun frameStepBackward() = runSafe {
        mpv?.command(arrayOf("frame-back-step"))
    }

    fun setSpeed(speed: Double) = runSafe {
        val clamped = speed.coerceIn(0.25, 4.0)
        mpv?.setPropertyDouble("speed", clamped)
        _state.update { it.copy(speed = clamped) }
    }

    fun setVolume(percent: Int) = runSafe {
        val clamped = percent.coerceIn(0, 200)
        mpv?.setPropertyDouble("volume", clamped.toDouble())
        _state.update { it.copy(volume = clamped, isMuted = clamped == 0) }
    }

    fun toggleMute() = runSafe {
        val next = !_state.value.isMuted
        mpv?.setPropertyBoolean("mute", next)
        _state.update { it.copy(isMuted = next) }
    }

    // --- Decoder & Aspect Ratio ---

    fun setDecoderMode(mode: DecoderMode) = runSafe {
        mpv?.setPropertyString("hwdec", mode.mpvValue)
        _state.update { it.copy(decoderMode = mode) }
    }

    fun setAspectMode(mode: AspectMode) = runSafe {
        val instance = mpv ?: return@runSafe
        when (mode) {
            AspectMode.FIT -> {
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-aspect-override", "-1")
                instance.setPropertyBoolean("keepaspect", true)
            }
            AspectMode.FILL -> {
                instance.setPropertyString("video-aspect-override", "-1")
                instance.setPropertyBoolean("keepaspect", true)
                instance.setPropertyDouble("panscan", 1.0)
            }
            AspectMode.STRETCH -> {
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyString("video-aspect-override", "-1")
                instance.setPropertyBoolean("keepaspect", false)
            }
            AspectMode.RATIO_16_9 -> {
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyBoolean("keepaspect", true)
                instance.setPropertyString("video-aspect-override", "16:9")
            }
            AspectMode.RATIO_4_3 -> {
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyBoolean("keepaspect", true)
                instance.setPropertyString("video-aspect-override", "4:3")
            }
            AspectMode.RATIO_21_9 -> {
                instance.setPropertyDouble("panscan", 0.0)
                instance.setPropertyBoolean("keepaspect", true)
                instance.setPropertyString("video-aspect-override", "21:9")
            }
        }
        _state.update { it.copy(aspectMode = mode) }
    }

    fun setZoom(zoom: Double) = runSafe {
        val clamped = zoom.coerceIn(-0.5, 2.5)
        mpv?.setPropertyDouble("video-zoom", clamped)
        _state.update { it.copy(zoomLevel = clamped) }
    }

    // --- Audio & Dual Subtitles ---

    fun selectAudioTrack(trackId: Int) = runSafe {
        if (trackId <= 0) {
            mpv?.setPropertyString("aid", "no")
        } else {
            mpv?.setPropertyInt("aid", trackId)
        }
        _state.update { it.copy(selectedAudioId = trackId) }
        refreshTracksAndChapters()
    }

    fun selectPrimarySubtitle(trackId: Int) = runSafe {
        if (trackId <= 0) {
            mpv?.setPropertyString("sid", "no")
        } else {
            mpv?.setPropertyInt("sid", trackId)
        }
        _state.update { it.copy(selectedSubId = trackId) }
        refreshTracksAndChapters()
    }

    fun selectSecondarySubtitle(trackId: Int) = runSafe {
        if (trackId <= 0) {
            mpv?.setPropertyString("secondary-sid", "no")
        } else {
            mpv?.setPropertyInt("secondary-sid", trackId)
        }
        _state.update { it.copy(secondarySubId = trackId) }
    }

    fun setSubtitleDelay(delaySec: Double) = runSafe {
        val clamped = delaySec.coerceIn(-30.0, 30.0)
        mpv?.setPropertyDouble("sub-delay", clamped)
        _state.update { it.copy(subDelaySec = clamped) }
    }

    fun setSubtitleScale(scale: Double) = runSafe {
        val clamped = scale.coerceIn(0.4, 3.0)
        mpv?.setPropertyDouble("sub-scale", clamped)
        _state.update { it.copy(subScale = clamped) }
    }

    fun setSubtitlePosition(pos: Int) = runSafe {
        val clamped = pos.coerceIn(10, 100)
        mpv?.setPropertyInt("sub-pos", clamped)
        _state.update { it.copy(subPos = clamped) }
    }

    fun toggleSubAssOverride(enabled: Boolean) = runSafe {
        mpv?.setPropertyString("sub-ass-override", if (enabled) "force" else "no")
        _state.update { it.copy(subAssOverride = enabled) }
    }

    fun setAudioDelay(delaySec: Double) = runSafe {
        val clamped = delaySec.coerceIn(-10.0, 10.0)
        mpv?.setPropertyDouble("audio-delay", clamped)
        _state.update { it.copy(audioDelaySec = clamped) }
    }

    suspend fun loadExternalSubtitle(uri: Uri): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val subsDir = File(appContext.cacheDir, "subs").apply { mkdirs() }
            val displayName = com.vortex.player.data.MediaScanner.resolveDisplayName(appContext, uri)
            val safeExt = SupportedFormats.extractExtension(displayName).let {
                if (it in SupportedFormats.SUBTITLE_EXTENSIONS) it else "srt"
            }
            val dest = File(subsDir, "ext_sub_${System.currentTimeMillis()}.$safeExt")
            appContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { output -> input.copyTo(output) }
            } ?: return@withContext false

            withContext(Dispatchers.Main.immediate) {
                mpv?.command(arrayOf("sub-add", dest.absolutePath, "select"))
                delay(200)
                refreshTracksAndChapters()
            }
            true
        }.getOrDefault(false)
    }

    // --- 10-Band Parametric Equalizer via FFmpeg lavfi ---

    fun applyEqPreset(preset: EqPreset) {
        _state.update { it.copy(eqPreset = preset, eqBands = preset.bands) }
        applyAudioFilters(preset.bands, isNightDrc = preset == EqPreset.NIGHT)
    }

    fun setEqBand(index: Int, gainDb: Float) {
        val updated = _state.value.eqBands.toMutableList()
        if (index !in updated.indices) return
        updated[index] = gainDb.coerceIn(-12f, 12f)
        _state.update { it.copy(eqPreset = EqPreset.CUSTOM, eqBands = updated) }
        applyAudioFilters(updated, isNightDrc = false)
    }

    private fun applyAudioFilters(bands: List<Float>, isNightDrc: Boolean) = runSafe {
        val activeFilters = mutableListOf<String>()
        bands.forEachIndexed { idx, gain ->
            if (kotlin.math.abs(gain) >= 0.2f && idx < EQ_FREQUENCIES.size) {
                val freq = EQ_FREQUENCIES[idx]
                activeFilters += String.format(
                    Locale.US,
                    "equalizer=f=%d:t=q:w=1.2:g=%.1f",
                    freq,
                    gain
                )
            }
        }
        if (isNightDrc) {
            activeFilters += "acompressor=threshold=-18dB:ratio=4:attack=20:release=250"
        }
        val afValue = if (activeFilters.isEmpty()) {
            ""
        } else {
            "lavfi=[${activeFilters.joinToString(",")}]"
        }
        mpv?.setPropertyString("af", afValue)
    }

    // --- Video Lab (Color, HDR, Filters, Mirror/Flip, Rotate) ---

    fun updateColorSettings(transform: (VideoColorSettings) -> VideoColorSettings) = runSafe {
        val updated = transform(_state.value.colorSettings)
        _state.update { it.copy(colorSettings = updated) }

        val instance = mpv ?: return@runSafe
        instance.setPropertyInt("brightness", updated.brightness.coerceIn(-100, 100))
        instance.setPropertyInt("contrast", updated.contrast.coerceIn(-100, 100))
        instance.setPropertyInt("saturation", updated.saturation.coerceIn(-100, 100))
        instance.setPropertyInt("gamma", updated.gamma.coerceIn(-100, 100))
        instance.setPropertyInt("hue", updated.hue.coerceIn(-100, 100))
        instance.setPropertyBoolean("deband", updated.deband)
        instance.setPropertyBoolean("deinterlace", updated.deinterlace)
        instance.setPropertyInt("video-rotate", updated.rotationDeg % 360)
        instance.setPropertyString("tone-mapping", updated.toneMapping.mpvValue)

        val vfList = mutableListOf<String>()
        if (updated.mirrorH) vfList += "hflip"
        if (updated.flipV) vfList += "vflip"
        instance.setPropertyString("vf", vfList.joinToString(","))
    }

    fun resetColorSettings() = updateColorSettings { VideoColorSettings() }

    // --- A-B Loop & Chapters ---

    fun toggleAbLoop() = runSafe {
        val current = _state.value
        val pos = current.positionSec
        when {
            current.abLoopA == null -> {
                mpv?.setPropertyDouble("ab-loop-a", pos)
                _state.update { it.copy(abLoopA = pos, abLoopB = null) }
            }
            current.abLoopB == null -> {
                val bPos = if (pos > current.abLoopA + 0.5) pos else current.abLoopA + 3.0
                mpv?.setPropertyDouble("ab-loop-b", bPos)
                _state.update { it.copy(abLoopB = bPos) }
            }
            else -> clearAbLoop()
        }
    }

    fun clearAbLoop() = runSafe {
        mpv?.setPropertyString("ab-loop-a", "no")
        mpv?.setPropertyString("ab-loop-b", "no")
        _state.update { it.copy(abLoopA = null, abLoopB = null) }
    }

    fun jumpToChapter(index: Int) = runSafe {
        mpv?.setPropertyInt("chapter", index)
    }

    fun setBackgroundAudioEnabled(enabled: Boolean) {
        _state.update { it.copy(backgroundAudioEnabled = enabled) }
    }

    // --- Screenshot Capture ---

    suspend fun captureScreenshot(): String? = withContext(Dispatchers.IO) {
        val instance = mpv ?: return@withContext null
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val fileName = "Vortex_$timestamp.png"
        val tempFile = File(appContext.cacheDir, fileName)

        val ok = runCatching {
            instance.command(arrayOf("screenshot-to-file", tempFile.absolutePath, "subtitles"))
            // Give libmpv a moment to flush PNG to disk
            var waited = 0
            while (!tempFile.exists() && waited < 1500) {
                delay(50)
                waited += 50
            }
            tempFile.exists() && tempFile.length() > 0L
        }.getOrDefault(false)

        if (!ok) return@withContext null

        return@withContext runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/VortexPlayer")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = appContext.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                if (uri != null) {
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        tempFile.inputStream().use { it.copyTo(out) }
                    }
                    values.clear()
                    values.put(MediaStore.Images.Media.IS_PENDING, 0)
                    appContext.contentResolver.update(uri, values, null, null)
                }
                tempFile.delete()
                "Pictures/VortexPlayer/$fileName"
            } else {
                val picDir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "VortexPlayer"
                ).apply { mkdirs() }
                val dest = File(picDir, fileName)
                tempFile.copyTo(dest, overwrite = true)
                tempFile.delete()
                dest.absolutePath
            }
        }.getOrNull()
    }

    // --- Track, Chapter & Telemetry Refresh ---

    fun refreshTracksAndChapters() {
        val instance = mpv ?: return
        runSafe {
            val trackCount = instance.getPropertyInt("track-list/count") ?: 0
            val audioList = mutableListOf<PlayerTrack>()
            val subList = mutableListOf<PlayerTrack>()
            var activeAudio = -1
            var activeSub = -1

            for (i in 0 until trackCount) {
                val type = instance.getPropertyString("track-list/$i/type") ?: continue
                val id = instance.getPropertyInt("track-list/$i/id") ?: continue
                val title = instance.getPropertyString("track-list/$i/title").orEmpty()
                val lang = instance.getPropertyString("track-list/$i/lang").orEmpty()
                val codec = instance.getPropertyString("track-list/$i/codec").orEmpty()
                val selected = instance.getPropertyBoolean("track-list/$i/selected") ?: false
                val isDefault = instance.getPropertyBoolean("track-list/$i/default") ?: false
                val channels = instance.getPropertyString("track-list/$i/demux-channels").orEmpty()
                val sampleRate = instance.getPropertyInt("track-list/$i/demux-samplerate") ?: 0

                val track = PlayerTrack(
                    id = id,
                    type = type,
                    title = title,
                    lang = lang,
                    codec = codec,
                    selected = selected,
                    isDefault = isDefault,
                    channels = channels,
                    sampleRate = sampleRate
                )
                when (type) {
                    "audio" -> {
                        audioList += track
                        if (selected) activeAudio = id
                    }
                    "sub" -> {
                        subList += track
                        if (selected) activeSub = id
                    }
                }
            }

            val chapterCount = instance.getPropertyInt("chapter-list/count") ?: 0
            val chapters = mutableListOf<VideoChapter>()
            for (i in 0 until chapterCount) {
                val title = instance.getPropertyString("chapter-list/$i/title")
                    ?.takeIf { it.isNotBlank() } ?: "Chapter ${i + 1}"
                val time = instance.getPropertyDouble("chapter-list/$i/time") ?: 0.0
                chapters += VideoChapter(index = i, title = title, timeSec = time)
            }

            val secondarySid = instance.getPropertyInt("secondary-sid") ?: -1

            _state.update {
                it.copy(
                    audioTracks = audioList,
                    subtitleTracks = subList,
                    selectedAudioId = activeAudio,
                    selectedSubId = activeSub,
                    secondarySubId = secondarySid,
                    chapters = chapters
                )
            }
        }
    }

    private fun startTelemetryTicker() {
        telemetryJob?.cancel()
        telemetryJob = scope.launch(Dispatchers.Default) {
            while (isActive) {
                delay(1000)
                val instance = mpv ?: continue
                if (!_state.value.isReady) continue
                runCatching {
                    val container = instance.getPropertyString("file-format").orEmpty().ifBlank { "-" }
                    val vCodec = instance.getPropertyString("video-codec").orEmpty().ifBlank { "-" }
                    val w = instance.getPropertyInt("video-params/w") ?: 0
                    val h = instance.getPropertyInt("video-params/h") ?: 0
                    val fps = instance.getPropertyDouble("estimated-vf-fps")
                        ?: instance.getPropertyDouble("container-fps") ?: 0.0
                    val pixFmt = instance.getPropertyString("video-params/pixelformat").orEmpty().ifBlank { "-" }
                    val hwdec = instance.getPropertyString("hwdec-current").orEmpty().ifBlank { "software" }
                    val vBitrate = (instance.getPropertyDouble("video-bitrate") ?: 0.0) / 1000.0
                    val aCodec = instance.getPropertyString("audio-codec-name").orEmpty().ifBlank { "-" }
                    val aCh = instance.getPropertyString("audio-params/channels").orEmpty().ifBlank { "-" }
                    val aRate = instance.getPropertyInt("audio-params/samplerate") ?: 0
                    val avSync = (instance.getPropertyDouble("avsync") ?: 0.0) * 1000.0
                    val dropped = instance.getPropertyInt("frame-drop-count") ?: 0
                    val cacheDur = instance.getPropertyDouble("demuxer-cache-duration") ?: 0.0

                    _state.update {
                        it.copy(
                            telemetry = TelemetryStats(
                                container = container,
                                videoCodec = vCodec,
                                width = w,
                                height = h,
                                fps = fps,
                                pixelFormat = pixFmt,
                                hwdecCurrent = hwdec,
                                videoBitrateKbps = vBitrate,
                                audioCodec = aCodec,
                                audioChannels = aCh,
                                audioSampleRate = aRate,
                                avSyncMs = avSync,
                                droppedFrames = dropped,
                                cacheDurationSec = cacheDur
                            )
                        )
                    }
                }
            }
        }
    }

    // --- MPVLib.EventObserver ---

    override fun event(eventId: Int) {
        when (eventId) {
            MPVLib.MpvEvent.MPV_EVENT_FILE_LOADED -> {
                _state.update { it.copy(isReady = true, isBuffering = false, errorMessage = null) }
                if (pendingSeekSec > 1.0) {
                    val target = pendingSeekSec
                    pendingSeekSec = 0.0
                    seekTo(target)
                }
                refreshTracksAndChapters()
            }
            MPVLib.MpvEvent.MPV_EVENT_PLAYBACK_RESTART -> {
                _state.update { it.copy(isBuffering = false) }
            }
        }
    }

    override fun eventEndFile(reason: Int, error: Int) {
        if (reason == MPVLib.MpvEndFileReason.MPV_END_FILE_REASON_ERROR) {
            _state.update {
                it.copy(
                    isBuffering = false,
                    isPlaying = false,
                    errorMessage = "Playback error (mpv code $error). Try switching decoder to SW (FFmpeg) or check network URL."
                )
            }
        }
    }

    override fun eventProperty(property: String, value: Double) {
        when (property) {
            "time-pos" -> _state.update { it.copy(positionSec = value.coerceAtLeast(0.0)) }
            "duration" -> _state.update { it.copy(durationSec = value.coerceAtLeast(0.0)) }
            "speed" -> _state.update { it.copy(speed = value) }
            "volume" -> _state.update { it.copy(volume = value.toInt().coerceIn(0, 200)) }
        }
    }

    override fun eventProperty(property: String, value: Boolean) {
        when (property) {
            "pause" -> _state.update { it.copy(isPlaying = !value) }
            "eof-reached" -> _state.update {
                it.copy(
                    isEnded = value,
                    isPlaying = if (value) false else it.isPlaying
                )
            }
            "paused-for-cache" -> _state.update { it.copy(isBuffering = value) }
            "mute" -> _state.update { it.copy(isMuted = value) }
        }
    }

    override fun eventProperty(property: String, value: Long) {
        when (property) {
            "video-params/w" -> if (value > 0) _state.update { it.copy(videoWidth = value.toInt()) }
            "video-params/h" -> if (value > 0) _state.update { it.copy(videoHeight = value.toInt()) }
            "chapter" -> _state.update { it.copy(currentChapterIndex = value.toInt()) }
            "track-list/count" -> refreshTracksAndChapters()
        }
    }

    @Synchronized
    fun destroy() {
        telemetryJob?.cancel()
        scope.cancel()
        mpv?.let { instance ->
            runCatching {
                instance.removeObserver(this)
                if (surfaceAttached) instance.detachSurface()
                instance.destroy()
            }
        }
        mpv = null
        isInitialized = false
        surfaceAttached = false
    }

    private inline fun runSafe(block: () -> Unit) {
        runCatching(block)
    }
}
