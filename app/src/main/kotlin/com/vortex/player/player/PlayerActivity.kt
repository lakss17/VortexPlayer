package com.vortex.player.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Forward10
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Replay10
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.vortex.player.data.AspectMode
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.EqPreset
import com.vortex.player.data.MediaScanner
import com.vortex.player.data.PlaylistEntry
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.VortexPreferences
import com.vortex.player.data.formatTimeSec
import com.vortex.player.engine.VortexMpvEngine
import com.vortex.player.ui.theme.VortexAmber
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexEmerald
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexOutline
import com.vortex.player.ui.theme.VortexPlayerTheme
import com.vortex.player.ui.theme.VortexRed
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.utils.ShareHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureMode { NONE, BRIGHTNESS, VOLUME, SWITCH_VIDEO }

class PlayerActivity : ComponentActivity() {

    private lateinit var prefs: VortexPreferences
    private lateinit var engine: VortexMpvEngine
    private val inPipModeState = mutableStateOf(false)
    private var isLandscapeLocked = false

    private val playlistState = mutableStateOf<List<PlaylistEntry>>(emptyList())
    private val currentIndexState = mutableIntStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()

        prefs = VortexPreferences(this)
        val settings = prefs.settings.value
        engine = VortexMpvEngine(
            context = this,
            initialDecoder = settings.defaultDecoder,
            initialSubScale = settings.defaultSubScale,
            initialDeband = settings.hardwareDeband
        )
        engine.setBackgroundAudioEnabled(settings.defaultBackgroundAudio)
        engine.initialize()

        handleLaunchIntent(intent)

        setContent {
            VortexPlayerTheme {
                val playlist = playlistState.value
                val currentIndex = currentIndexState.intValue
                VortexPlayerScreen(
                    engine = engine,
                    prefs = prefs,
                    isInPip = inPipModeState.value,
                    playlist = playlist,
                    currentIndex = currentIndex,
                    onSelectPlaylistIndex = { targetIndex ->
                        switchToPlaylistIndex(targetIndex)
                    },
                    onBack = { finish() },
                    onEnterPip = { enterPipIfSupported() },
                    onToggleOrientation = { toggleOrientation() },
                    onSetBrightness = { level -> setWindowBrightness(level) },
                    getBrightness = { getWindowBrightness() },
                    onShareCurrent = { uri, title, isStream ->
                        ShareHelper.shareMedia(this, uri, title, isStream)
                    },
                    onShowToast = { msg -> Toast.makeText(this, msg, Toast.LENGTH_SHORT).show() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent?) {
        if (intent == null) return

        val uris = intent.getStringArrayListExtra(EXTRA_PLAYLIST_URIS)
        val titles = intent.getStringArrayListExtra(EXTRA_PLAYLIST_TITLES)
        val exts = intent.getStringArrayListExtra(EXTRA_PLAYLIST_EXTS)
        val streams = intent.getBooleanArrayExtra(EXTRA_PLAYLIST_STREAMS)

        if (!uris.isNullOrEmpty()) {
            val built = uris.indices.map { i ->
                val u = uris[i]
                val isStream = streams?.getOrNull(i) ?: isStreamUri(u)
                val t = titles?.getOrNull(i)?.takeIf { it.isNotBlank() } ?: "Vortex Media"
                val e = exts?.getOrNull(i)?.takeIf { it.isNotBlank() }
                    ?: if (isStream) SupportedFormats.detectProtocol(u) else SupportedFormats.extractExtension(t)
                PlaylistEntry(uriString = u, title = t, extension = e, isStream = isStream)
            }
            val startIdx = intent.getIntExtra(EXTRA_PLAYLIST_INDEX, 0).coerceIn(0, built.lastIndex)
            playlistState.value = built
            currentIndexState.intValue = startIdx
            loadPlaylistEntry(built[startIdx])
            return
        }

        val extraUri = intent.getStringExtra(EXTRA_URI)
        val dataUri = intent.data
        val rawUri = extraUri ?: dataUri?.toString() ?: return

        val isStream = intent.getBooleanExtra(EXTRA_IS_STREAM, isStreamUri(rawUri))

        val resolvedName = intent.getStringExtra(EXTRA_TITLE)
            ?: dataUri?.let { MediaScanner.resolveDisplayName(this, it) }
            ?: rawUri.substringAfterLast('/').substringBefore('?').ifBlank { "Vortex Media" }

        val ext = intent.getStringExtra(EXTRA_EXTENSION)
            ?: if (isStream) SupportedFormats.detectProtocol(rawUri)
            else SupportedFormats.extractExtension(resolvedName)

        val currentEntry = PlaylistEntry(
            uriString = rawUri,
            title = resolvedName.substringBeforeLast('.', resolvedName),
            extension = ext,
            isStream = isStream
        )
        playlistState.value = listOf(currentEntry)
        currentIndexState.intValue = 0
        loadPlaylistEntry(currentEntry)

        // When launched from an external file manager, populate sibling videos so swipe next/prev still works
        if (!isStream) {
            populateExternalPlaylistAsync(currentEntry)
        }
    }

    private fun populateExternalPlaylistAsync(current: PlaylistEntry) {
        lifecycleScope.launch {
            val scanned = runCatching { MediaScanner(this@PlayerActivity).scanAllVideos() }.getOrDefault(emptyList())
            if (scanned.size <= 1) return@launch

            val matchIndex = scanned.indexOfFirst { item ->
                item.uriString == current.uriString ||
                    (item.filePath != null && current.uriString.contains(item.filePath)) ||
                    item.title.equals(current.title, ignoreCase = true)
            }

            val targetVideos = if (matchIndex >= 0) {
                val folderPath = scanned[matchIndex].folderPath
                val sameFolder = scanned.filter { it.folderPath == folderPath }
                if (sameFolder.size > 1) sameFolder else scanned
            } else {
                scanned
            }

            val mapped = targetVideos.map {
                PlaylistEntry(
                    uriString = it.uriString,
                    title = it.title,
                    extension = it.extension,
                    isStream = false
                )
            }
            val newIndex = mapped.indexOfFirst { item ->
                item.uriString == current.uriString || item.title.equals(current.title, ignoreCase = true)
            }
            if (newIndex >= 0) {
                playlistState.value = mapped
                currentIndexState.intValue = newIndex
            } else {
                playlistState.value = listOf(current) + mapped
                currentIndexState.intValue = 0
            }
        }
    }

    private fun switchToPlaylistIndex(targetIndex: Int): Boolean {
        val list = playlistState.value
        if (targetIndex !in list.indices || targetIndex == currentIndexState.intValue) return false
        persistProgress()
        currentIndexState.intValue = targetIndex
        loadPlaylistEntry(list[targetIndex])
        return true
    }

    private fun loadPlaylistEntry(entry: PlaylistEntry) {
        val resumePos = prefs.getResumePositionSec(entry.uriString)
        engine.loadMedia(
            uriString = entry.uriString,
            title = entry.title,
            extension = entry.extension,
            isStream = entry.isStream,
            startPositionSec = resumePos
        )
    }

    private fun isStreamUri(uri: String): Boolean {
        return uri.startsWith("http", true) ||
            uri.startsWith("rtsp", true) ||
            uri.startsWith("rtmp", true) ||
            uri.startsWith("mms", true) ||
            uri.startsWith("udp", true) ||
            uri.startsWith("rtp", true) ||
            uri.startsWith("smb", true) ||
            uri.startsWith("ftp", true)
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val controller = WindowInsetsControllerCompat(window, window.decorView)
        controller.systemBarsBehavior =
            WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        controller.hide(WindowInsetsCompat.Type.systemBars())
    }

    private fun toggleOrientation() {
        isLandscapeLocked = !isLandscapeLocked
        requestedOrientation = if (isLandscapeLocked) {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        } else {
            ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
        }
    }

    private fun enterPipIfSupported() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val s = engine.state.value
            val w = s.videoWidth.coerceAtLeast(1)
            val h = s.videoHeight.coerceAtLeast(1)
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.35f)
            val rational = Rational((ratio * 100).roundToInt(), 100)
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(rational)
                .build()
            runCatching { enterPictureInPictureMode(params) }
        } else {
            Toast.makeText(this, "Picture-in-Picture membutuhkan Android 8.0+", Toast.LENGTH_SHORT).show()
        }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        val s = engine.state.value
        if (s.isPlaying && !s.backgroundAudioEnabled && prefs.settings.value.autoEnterPip) {
            enterPipIfSupported()
        } else if (s.isPlaying && s.backgroundAudioEnabled) {
            BackgroundAudioService.start(this, s.title)
        }
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPipModeState.value = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            hideSystemBars()
        }
    }

    private fun getWindowBrightness(): Float {
        val current = window.attributes.screenBrightness
        return if (current in 0f..1f) current else 0.5f
    }

    private fun setWindowBrightness(value: Float) {
        val params = window.attributes
        params.screenBrightness = value.coerceIn(0.02f, 1.0f)
        window.attributes = params
    }

    private fun persistProgress() {
        val s = engine.state.value
        if (s.uriString.isNotBlank() && s.positionSec > 1.0) {
            prefs.updateWatchProgress(
                uriString = s.uriString,
                title = s.title,
                extension = s.extension,
                positionSec = s.positionSec,
                durationSec = s.durationSec,
                isStream = s.isStream
            )
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        BackgroundAudioService.stop(this)
    }

    override fun onPause() {
        super.onPause()
        persistProgress()
        val isPip = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) isInPictureInPictureMode else false
        if (!isPip && !engine.state.value.backgroundAudioEnabled) {
            engine.pause()
        }
    }

    override fun onDestroy() {
        persistProgress()
        BackgroundAudioService.stop(this)
        engine.destroy()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_URI = "extra_uri"
        const val EXTRA_TITLE = "extra_title"
        const val EXTRA_EXTENSION = "extra_extension"
        const val EXTRA_IS_STREAM = "extra_is_stream"
        const val EXTRA_PLAYLIST_URIS = "extra_playlist_uris"
        const val EXTRA_PLAYLIST_TITLES = "extra_playlist_titles"
        const val EXTRA_PLAYLIST_EXTS = "extra_playlist_exts"
        const val EXTRA_PLAYLIST_STREAMS = "extra_playlist_streams"
        const val EXTRA_PLAYLIST_INDEX = "extra_playlist_index"

        fun createIntent(
            context: Context,
            uriString: String,
            title: String,
            extension: String,
            isStream: Boolean = false
        ): Intent = Intent(context, PlayerActivity::class.java).apply {
            putExtra(EXTRA_URI, uriString)
            putExtra(EXTRA_TITLE, title)
            putExtra(EXTRA_EXTENSION, extension)
            putExtra(EXTRA_IS_STREAM, isStream)
        }

        fun createPlaylistIntent(
            context: Context,
            playlist: List<PlaylistEntry>,
            startIndex: Int
        ): Intent {
            val safeIndex = startIndex.coerceIn(0, (playlist.size - 1).coerceAtLeast(0))
            val current = playlist.getOrNull(safeIndex)
            return Intent(context, PlayerActivity::class.java).apply {
                if (current != null) {
                    putExtra(EXTRA_URI, current.uriString)
                    putExtra(EXTRA_TITLE, current.title)
                    putExtra(EXTRA_EXTENSION, current.extension)
                    putExtra(EXTRA_IS_STREAM, current.isStream)
                }
                putStringArrayListExtra(EXTRA_PLAYLIST_URIS, ArrayList(playlist.map { it.uriString }))
                putStringArrayListExtra(EXTRA_PLAYLIST_TITLES, ArrayList(playlist.map { it.title }))
                putStringArrayListExtra(EXTRA_PLAYLIST_EXTS, ArrayList(playlist.map { it.extension }))
                putExtra(EXTRA_PLAYLIST_STREAMS, playlist.map { it.isStream }.toBooleanArray())
                putExtra(EXTRA_PLAYLIST_INDEX, safeIndex)
            }
        }
    }
}

@Composable
private fun VortexPlayerScreen(
    engine: VortexMpvEngine,
    prefs: VortexPreferences,
    isInPip: Boolean,
    playlist: List<PlaylistEntry>,
    currentIndex: Int,
    onSelectPlaylistIndex: (Int) -> Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onToggleOrientation: () -> Unit,
    onSetBrightness: (Float) -> Unit,
    getBrightness: () -> Float,
    onShareCurrent: (uri: String, title: String, isStream: Boolean) -> Unit,
    onShowToast: (String) -> Unit
) {
    val state by engine.state.collectAsState()
    val settings by prefs.settings.collectAsState()
    val scope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var isLocked by remember { mutableStateOf(false) }
    var activeSheet by remember { mutableStateOf(ActivePlayerSheet.NONE) }
    var showTelemetry by remember { mutableStateOf(false) }
    var sleepTimerMins by remember { mutableStateOf<Int?>(null) }

    // Gesture HUD state
    var containerSize by remember { mutableStateOf(IntSize(1, 1)) }
    var gestureMode by remember { mutableStateOf(GestureMode.NONE) }
    var gestureLabel by remember { mutableStateOf("") }
    var swipeDeltaX by remember { mutableFloatStateOf(0f) }
    var swipeReadyToTrigger by remember { mutableStateOf(false) }
    var isLongPressBoost by remember { mutableStateOf(false) }
    var preBoostSpeed by remember { mutableStateOf(1.0) }
    var quickFeedbackText by remember { mutableStateOf<String?>(null) }
    var isUserScrubbing by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }

    val hasPrev = currentIndex > 0
    val hasNext = currentIndex < playlist.lastIndex

    fun goNextVideo() {
        if (hasNext) {
            val nextIdx = currentIndex + 1
            if (onSelectPlaylistIndex(nextIdx)) {
                val nextTitle = playlist[nextIdx].title
                quickFeedbackText = "${nextIdx + 1}/${playlist.size} • $nextTitle"
            }
        } else {
            quickFeedbackText = "Sudah di video terakhir"
        }
    }

    fun goPrevVideo() {
        if (hasPrev) {
            val prevIdx = currentIndex - 1
            if (onSelectPlaylistIndex(prevIdx)) {
                val prevTitle = playlist[prevIdx].title
                quickFeedbackText = "${prevIdx + 1}/${playlist.size} • $prevTitle"
            }
        } else {
            quickFeedbackText = "Sudah di video pertama"
        }
    }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = engine.loadExternalSubtitle(uri)
                onShowToast(if (ok) "Subtitle eksternal dimuat" else "Gagal memuat file subtitle")
            }
        }
    }

    LaunchedEffect(state.isEnded) {
        if (state.isEnded) {
            controlsVisible = true
        }
    }

    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet, isLocked) {
        if (controlsVisible && state.isPlaying && activeSheet == ActivePlayerSheet.NONE && !isLocked) {
            delay(4000)
            controlsVisible = false
        }
    }

    LaunchedEffect(quickFeedbackText) {
        if (quickFeedbackText != null) {
            delay(1500)
            quickFeedbackText = null
        }
    }

    LaunchedEffect(sleepTimerMins) {
        val mins = sleepTimerMins ?: return@LaunchedEffect
        delay(mins * 60_000L)
        engine.pause()
        sleepTimerMins = null
        onShowToast("Sleep timer selesai — pemutaran dijeda")
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { containerSize = it }
    ) {
        // 1. Hardware/GPU libmpv Video Surface
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx ->
                SurfaceView(ctx).apply {
                    holder.addCallback(object : SurfaceHolder.Callback {
                        override fun surfaceCreated(holder: SurfaceHolder) {
                            engine.attachSurface(holder.surface)
                        }

                        override fun surfaceChanged(
                            holder: SurfaceHolder,
                            format: Int,
                            width: Int,
                            height: Int
                        ) {
                            engine.updateSurfaceSize(width, height)
                        }

                        override fun surfaceDestroyed(holder: SurfaceHolder) {
                            engine.detachSurface()
                        }
                    })
                }
            }
        )

        // 2. Touch & Gesture Layer (Swipe Left = Next, Swipe Right = Previous, Vertical = Brightness/Volume)
        if (!isInPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, settings.doubleTapSeekSec, state.durationSec, state.isPlaying) {
                        detectTapGestures(
                            onTap = {
                                if (activeSheet != ActivePlayerSheet.NONE) {
                                    activeSheet = ActivePlayerSheet.NONE
                                } else {
                                    controlsVisible = !controlsVisible
                                }
                            },
                            onDoubleTap = { offset ->
                                if (isLocked) return@detectTapGestures
                                val width = containerSize.width.coerceAtLeast(1)
                                val seekAmt = settings.doubleTapSeekSec.toDouble()
                                when {
                                    offset.x < width * 0.35f -> {
                                        engine.seekRelative(-seekAmt)
                                        quickFeedbackText = "-${seekAmt.toInt()} detik"
                                    }
                                    offset.x > width * 0.65f -> {
                                        engine.seekRelative(seekAmt)
                                        quickFeedbackText = "+${seekAmt.toInt()} detik"
                                    }
                                    else -> {
                                        val wasPlaying = engine.state.value.isPlaying
                                        engine.togglePlayPause()
                                        quickFeedbackText = if (wasPlaying) "Dijeda" else "Memutar"
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked) return@detectTapGestures
                                preBoostSpeed = engine.state.value.speed
                                engine.setSpeed(2.0)
                                isLongPressBoost = true
                            },
                            onPress = {
                                tryAwaitRelease()
                                if (isLongPressBoost) {
                                    engine.setSpeed(preBoostSpeed)
                                    isLongPressBoost = false
                                }
                            }
                        )
                    }
                    .pointerInput(isLocked, playlist, currentIndex) {
                        var startBrightness = 0.5f
                        var startVolume = 100
                        var totalDragX = 0f
                        var totalDragY = 0f

                        detectDragGestures(
                            onDragStart = {
                                if (isLocked || activeSheet != ActivePlayerSheet.NONE) return@detectDragGestures
                                totalDragX = 0f
                                totalDragY = 0f
                                swipeDeltaX = 0f
                                swipeReadyToTrigger = false
                                startBrightness = getBrightness()
                                startVolume = engine.state.value.volume
                                gestureMode = GestureMode.NONE
                            },
                            onDrag = { change, dragAmount ->
                                if (isLocked || activeSheet != ActivePlayerSheet.NONE) return@detectDragGestures
                                change.consume()
                                totalDragX += dragAmount.x
                                totalDragY += dragAmount.y

                                val w = containerSize.width.coerceAtLeast(1).toFloat()
                                val h = containerSize.height.coerceAtLeast(1).toFloat()

                                if (gestureMode == GestureMode.NONE && (abs(totalDragX) > 24f || abs(totalDragY) > 24f)) {
                                    gestureMode = if (abs(totalDragX) > abs(totalDragY) * 1.15f) {
                                        GestureMode.SWITCH_VIDEO
                                    } else if (change.position.x < w / 2f) {
                                        GestureMode.BRIGHTNESS
                                    } else {
                                        GestureMode.VOLUME
                                    }
                                }

                                when (gestureMode) {
                                    GestureMode.BRIGHTNESS -> {
                                        val delta = -totalDragY / (h * 0.65f)
                                        val next = (startBrightness + delta).coerceIn(0.02f, 1.0f)
                                        onSetBrightness(next)
                                        gestureLabel = "Kecerahan ${(next * 100).roundToInt()}%"
                                    }
                                    GestureMode.VOLUME -> {
                                        val delta = (-totalDragY / (h * 0.65f)) * 200f
                                        val nextVol = (startVolume + delta).roundToInt().coerceIn(0, 200)
                                        engine.setVolume(nextVol)
                                        gestureLabel = if (nextVol > 100) "Volume $nextVol% (Boost)" else "Volume $nextVol%"
                                    }
                                    GestureMode.SWITCH_VIDEO -> {
                                        swipeDeltaX = totalDragX
                                        val threshold = (w * 0.16f).coerceIn(110f, 240f)
                                        swipeReadyToTrigger = abs(totalDragX) >= threshold
                                        gestureLabel = if (totalDragX < 0) {
                                            val nextItem = playlist.getOrNull(currentIndex + 1)
                                            if (nextItem != null) {
                                                if (swipeReadyToTrigger) "Lepas → ${nextItem.title}" else "Berikutnya: ${nextItem.title}"
                                            } else {
                                                "Video terakhir"
                                            }
                                        } else {
                                            val prevItem = playlist.getOrNull(currentIndex - 1)
                                            if (prevItem != null) {
                                                if (swipeReadyToTrigger) "Lepas ← ${prevItem.title}" else "Sebelumnya: ${prevItem.title}"
                                            } else {
                                                "Video pertama"
                                            }
                                        }
                                    }
                                    GestureMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                if (gestureMode == GestureMode.SWITCH_VIDEO) {
                                    val w = containerSize.width.coerceAtLeast(1).toFloat()
                                    val threshold = (w * 0.16f).coerceIn(110f, 240f)
                                    if (abs(totalDragX) >= threshold) {
                                        if (totalDragX < 0) {
                                            goNextVideo()
                                        } else {
                                            goPrevVideo()
                                        }
                                    }
                                }
                                gestureMode = GestureMode.NONE
                                swipeDeltaX = 0f
                                swipeReadyToTrigger = false
                            },
                            onDragCancel = {
                                gestureMode = GestureMode.NONE
                                swipeDeltaX = 0f
                                swipeReadyToTrigger = false
                            }
                        )
                    }
            )
        }

        // 3. Media Info Overlay (when enabled)
        if (showTelemetry && !isInPip) {
            CodecTelemetryHud(
                stats = state.telemetry,
                decoderMode = state.decoderMode,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = if (controlsVisible) 64.dp else 16.dp)
            )
        }

        // 4. Calm Gesture / Feedback Pill
        if (!isInPip) {
            val pillText = when {
                isLongPressBoost -> "Kecepatan 2.0x"
                gestureMode != GestureMode.NONE -> gestureLabel
                quickFeedbackText != null -> quickFeedbackText!!
                else -> null
            }
            if (pillText != null) {
                val accentTint = when {
                    isLongPressBoost || gestureLabel.contains("Boost") -> VortexAmber
                    gestureMode == GestureMode.SWITCH_VIDEO && swipeReadyToTrigger -> VortexCyan
                    else -> VortexTextPrimary
                }
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 66.dp, start = 24.dp, end = 24.dp),
                    shape = RoundedCornerShape(20.dp),
                    color = VortexObsidian.copy(alpha = 0.84f),
                    border = BorderStroke(
                        0.8.dp,
                        if (swipeReadyToTrigger || isLongPressBoost) accentTint.copy(alpha = 0.6f) else VortexOutline
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val icon = when {
                            isLongPressBoost -> Icons.Rounded.FastForward
                            gestureMode == GestureMode.BRIGHTNESS -> Icons.Rounded.Brightness6
                            gestureMode == GestureMode.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
                            gestureMode == GestureMode.SWITCH_VIDEO && swipeDeltaX < 0 -> Icons.Rounded.SkipNext
                            gestureMode == GestureMode.SWITCH_VIDEO && swipeDeltaX >= 0 -> Icons.Rounded.SkipPrevious
                            else -> Icons.Rounded.Speed
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = accentTint,
                            modifier = Modifier.size(17.dp)
                        )
                        Text(
                            text = pillText,
                            color = VortexTextPrimary,
                            fontWeight = FontWeight.Normal,
                            fontSize = 13.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 5. Buffering Indicator
        if (state.isBuffering && state.errorMessage == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(42.dp),
                color = VortexCyan,
                strokeWidth = 2.5.dp
            )
        }

        // 6. Error Recovery Card
        state.errorMessage?.let { err ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(16.dp),
                color = VortexSurface.copy(alpha = 0.95f),
                border = BorderStroke(0.8.dp, VortexOutline)
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Tidak dapat memutar video", color = VortexRed, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(err, color = VortexTextSecondary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                engine.setDecoderMode(DecoderMode.SW)
                                engine.loadMedia(state.uriString, state.title, state.extension, state.isStream)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Text("Coba Decoder SW", fontWeight = FontWeight.Medium)
                        }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = VortexObsidian)
                        ) {
                            Text("Tutup", color = VortexTextPrimary)
                        }
                    }
                }
            }
        }

        // 7. Calm Player Controls Overlay
        AnimatedVisibility(
            visible = controlsVisible && !isInPip && activeSheet == ActivePlayerSheet.NONE,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (isLocked) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(20.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Surface(
                        modifier = Modifier
                            .clip(CircleShape)
                            .clickable { isLocked = false },
                        color = VortexObsidian.copy(alpha = 0.82f),
                        border = BorderStroke(0.8.dp, VortexOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Buka kunci", tint = VortexCyan, modifier = Modifier.size(18.dp))
                            Text("Layar terkunci • Ketuk untuk buka", color = VortexTextPrimary, fontSize = 12.sp)
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Bar
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Kembali", tint = VortexTextPrimary)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.title.ifBlank { "Vortex" },
                                color = VortexTextPrimary,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (playlist.size > 1) {
                                    Text(
                                        text = "${currentIndex + 1}/${playlist.size}",
                                        color = VortexTextSecondary,
                                        fontSize = 11.sp
                                    )
                                }
                                SubtleBadge(state.extension.uppercase(Locale.US))
                                SubtleBadge(state.decoderMode.label)
                                if (state.speed != 1.0) {
                                    SubtleBadge(String.format(Locale.US, "%.2fx", state.speed), VortexAmber)
                                }
                                if (state.abLoopA != null) {
                                    SubtleBadge("A-B", VortexEmerald)
                                }
                                sleepTimerMins?.let {
                                    SubtleBadge("${it}m", VortexAmber)
                                }
                            }
                        }

                        // Quick Decoder Toggle
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable {
                                    val modes = DecoderMode.entries
                                    val next = modes[(modes.indexOf(state.decoderMode) + 1) % modes.size]
                                    engine.setDecoderMode(next)
                                    quickFeedbackText = "Decoder: ${next.label}"
                                },
                            color = VortexObsidian.copy(alpha = 0.65f),
                            border = BorderStroke(0.6.dp, VortexOutline)
                        ) {
                            Text(
                                text = state.decoderMode.label,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                color = VortexCyan,
                                fontWeight = FontWeight.Medium,
                                fontSize = 11.sp
                            )
                        }

                        IconButton(onClick = {
                            onShareCurrent(state.uriString, state.title, state.isStream)
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Bagikan", tint = VortexTextPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { showTelemetry = !showTelemetry }) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = "Info Media",
                                tint = if (showTelemetry) VortexCyan else VortexTextPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val saved = engine.captureScreenshot()
                                onShowToast(if (saved != null) "Tangkapan layar disimpan: $saved" else "Gagal mengambil tangkapan layar")
                            }
                        }) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Tangkapan layar", tint = VortexTextPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = VortexTextPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = onToggleOrientation) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Putar layar", tint = VortexTextPrimary, modifier = Modifier.size(20.dp))
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = "Kunci layar", tint = VortexTextPrimary, modifier = Modifier.size(20.dp))
                        }
                    }

                    // Center Transport Controls: [Prev] [-10s] [Play/Pause] [+10s] [Next]
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        if (playlist.size > 1) {
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasPrev) { goPrevVideo() },
                                color = Color.Black.copy(alpha = 0.45f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.SkipPrevious,
                                        contentDescription = "Video sebelumnya",
                                        tint = if (hasPrev) VortexTextPrimary else VortexTextSecondary.copy(alpha = 0.4f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    engine.seekRelative(-settings.doubleTapSeekSec.toDouble())
                                    quickFeedbackText = "-${settings.doubleTapSeekSec} detik"
                                },
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Mundur", tint = VortexTextPrimary, modifier = Modifier.size(26.dp))
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .clickable { engine.togglePlayPause() },
                            color = VortexObsidian.copy(alpha = 0.78f),
                            border = BorderStroke(1.dp, VortexCyan.copy(alpha = 0.55f))
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        state.isEnded -> Icons.Rounded.Replay
                                        state.isPlaying -> Icons.Rounded.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (state.isEnded) "Putar ulang" else "Putar / Jeda",
                                    tint = VortexTextPrimary,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable {
                                    engine.seekRelative(settings.doubleTapSeekSec.toDouble())
                                    quickFeedbackText = "+${settings.doubleTapSeekSec} detik"
                                },
                            color = Color.Black.copy(alpha = 0.45f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Maju", tint = VortexTextPrimary, modifier = Modifier.size(26.dp))
                            }
                        }

                        if (playlist.size > 1) {
                            Surface(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                                    .clickable(enabled = hasNext) { goNextVideo() },
                                color = Color.Black.copy(alpha = 0.45f)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        Icons.Rounded.SkipNext,
                                        contentDescription = "Video berikutnya",
                                        tint = if (hasNext) VortexTextPrimary else VortexTextSecondary.copy(alpha = 0.4f),
                                        modifier = Modifier.size(26.dp)
                                    )
                                }
                            }
                        }
                    }

                    // Bottom Bar: Seekbar + Action Dock
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        val effectiveDuration = state.durationSec.coerceAtLeast(1.0)
                        val displayPos = if (isUserScrubbing) sliderPos.toDouble() else state.positionSec

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatTimeSec(displayPos),
                                color = VortexTextPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Normal
                            )
                            Slider(
                                modifier = Modifier.weight(1f).padding(horizontal = 8.dp),
                                value = displayPos.toFloat().coerceIn(0f, effectiveDuration.toFloat()),
                                valueRange = 0f..effectiveDuration.toFloat(),
                                onValueChange = {
                                    isUserScrubbing = true
                                    sliderPos = it
                                },
                                onValueChangeFinished = {
                                    engine.seekTo(sliderPos.toDouble())
                                    isUserScrubbing = false
                                },
                                colors = SliderDefaults.colors(
                                    thumbColor = VortexCyan,
                                    activeTrackColor = VortexCyan,
                                    inactiveTrackColor = Color.White.copy(alpha = 0.22f)
                                )
                            )
                            Text(
                                text = formatTimeSec(state.durationSec),
                                color = VortexTextSecondary,
                                fontSize = 12.sp
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            PlayerDockButton(
                                icon = Icons.Rounded.Equalizer,
                                label = "Audio & EQ",
                                highlighted = state.volume > 100 || state.eqPreset != EqPreset.FLAT
                            ) { activeSheet = ActivePlayerSheet.AUDIO_EQ }

                            PlayerDockButton(
                                icon = Icons.Rounded.Subtitles,
                                label = if (state.secondarySubId > 0) "Dual Sub" else "Subtitle",
                                highlighted = state.selectedSubId > 0
                            ) { activeSheet = ActivePlayerSheet.SUBTITLES }

                            PlayerDockButton(
                                icon = Icons.Rounded.Tune,
                                label = "Gambar",
                                highlighted = state.colorSettings.brightness != 0 ||
                                    state.colorSettings.contrast != 0 ||
                                    state.colorSettings.saturation != 0 ||
                                    state.colorSettings.deband
                            ) { activeSheet = ActivePlayerSheet.VIDEO_LAB }

                            PlayerDockButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = "${String.format(Locale.US, "%.1fx", state.speed)} • ${state.aspectMode.label}",
                                highlighted = state.speed != 1.0 || state.aspectMode != AspectMode.FIT
                            ) { activeSheet = ActivePlayerSheet.SPEED_ASPECT }

                            PlayerDockButton(
                                icon = Icons.Rounded.Bookmarks,
                                label = "Alat & A-B",
                                highlighted = state.abLoopA != null || state.chapters.isNotEmpty()
                            ) { activeSheet = ActivePlayerSheet.CHAPTERS_TOOLS }

                            PlayerDockButton(
                                icon = Icons.Rounded.Timer,
                                label = sleepTimerMins?.let { "${it}m" } ?: "Timer",
                                highlighted = sleepTimerMins != null
                            ) { activeSheet = ActivePlayerSheet.SLEEP_TIMER }

                            PlayerDockButton(
                                icon = Icons.Rounded.Share,
                                label = "Bagikan",
                                highlighted = false
                            ) {
                                onShareCurrent(state.uriString, state.title, state.isStream)
                            }

                            PlayerDockButton(
                                icon = Icons.Rounded.Headphones,
                                label = if (state.backgroundAudioEnabled) "Audio Latar ON" else "Audio Latar",
                                highlighted = state.backgroundAudioEnabled
                            ) {
                                val next = !state.backgroundAudioEnabled
                                engine.setBackgroundAudioEnabled(next)
                                quickFeedbackText = if (next) "Audio latar aktif" else "Audio latar mati"
                            }
                        }
                    }
                }
            }
        }

        // 8. Active Bottom Sheet
        if (!isInPip && activeSheet != ActivePlayerSheet.NONE) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                when (activeSheet) {
                    ActivePlayerSheet.AUDIO_EQ -> PlayerProSheetContainer(
                        title = "Audio & Equalizer",
                        subtitle = "Track audio, boost hingga 200%, dan equalizer 10-band",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { AudioEqSheetContent(state, engine) }

                    ActivePlayerSheet.SUBTITLES -> PlayerProSheetContainer(
                        title = "Subtitle & Sinkronisasi",
                        subtitle = "Mendukung ASS, SSA, SRT, VTT, dan subtitle ganda",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        SubtitlesSheetContent(
                            state = state,
                            engine = engine,
                            onPickExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) }
                        )
                    }

                    ActivePlayerSheet.VIDEO_LAB -> PlayerProSheetContainer(
                        title = "Pengaturan Gambar",
                        subtitle = "Warna, HDR tone-mapping, deband, dan decoder",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { VideoLabSheetContent(state, engine) }

                    ActivePlayerSheet.SPEED_ASPECT -> PlayerProSheetContainer(
                        title = "Kecepatan & Rasio Layar",
                        subtitle = "Atur tempo pemutaran dan tampilan layar",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { SpeedAspectSheetContent(state, engine) }

                    ActivePlayerSheet.CHAPTERS_TOOLS -> PlayerProSheetContainer(
                        title = "Alat Pemutaran & Chapter",
                        subtitle = "A-B Loop, geser frame, tangkapan layar, dan chapter",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        ChaptersToolsSheetContent(
                            state = state,
                            engine = engine,
                            onTakeScreenshot = {
                                scope.launch {
                                    val saved = engine.captureScreenshot()
                                    onShowToast(if (saved != null) "Tangkapan layar disimpan: $saved" else "Gagal mengambil tangkapan layar")
                                }
                            },
                            onToggleTelemetry = { showTelemetry = !showTelemetry },
                            showTelemetry = showTelemetry
                        )
                    }

                    ActivePlayerSheet.SLEEP_TIMER -> PlayerProSheetContainer(
                        title = "Sleep Timer",
                        subtitle = "Jeda otomatis setelah waktu berakhir",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        SleepTimerSheetContent(
                            remainingMinutes = sleepTimerMins,
                            onSelectMinutes = { mins ->
                                sleepTimerMins = mins
                                activeSheet = ActivePlayerSheet.NONE
                                quickFeedbackText = mins?.let { "Sleep timer: ${it} menit" } ?: "Sleep timer dimatikan"
                            }
                        )
                    }

                    ActivePlayerSheet.NONE -> Unit
                }
            }
        }
    }
}

@Composable
private fun SubtleBadge(text: String, accent: Color = VortexTextSecondary) {
    Surface(
        shape = RoundedCornerShape(5.dp),
        color = Color.Black.copy(alpha = 0.4f)
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
            color = accent,
            fontWeight = FontWeight.Normal,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun PlayerDockButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        color = if (highlighted) VortexCyan.copy(alpha = 0.18f) else VortexSurface.copy(alpha = 0.68f),
        border = BorderStroke(
            width = 0.6.dp,
            color = if (highlighted) VortexCyan.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.12f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) VortexCyan else VortexTextPrimary,
                modifier = Modifier.size(15.dp)
            )
            Text(
                text = label,
                color = if (highlighted) VortexCyan else VortexTextPrimary,
                fontSize = 12.sp,
                fontWeight = FontWeight.Normal
            )
        }
    }
}
