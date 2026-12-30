package com.vortex.player.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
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
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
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
import androidx.compose.material.icons.rounded.FastRewind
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.MediaScanner
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.VortexPreferences
import com.vortex.player.data.formatDeltaSec
import com.vortex.player.data.formatTimeSec
import com.vortex.player.engine.VortexMpvEngine
import com.vortex.player.ui.theme.VortexAmber
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexEmerald
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexPlayerTheme
import com.vortex.player.ui.theme.VortexRed
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.ui.theme.VortexViolet
import com.vortex.player.utils.ShareHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private enum class GestureMode { NONE, BRIGHTNESS, VOLUME, SEEK }

class PlayerActivity : ComponentActivity() {

    private lateinit var prefs: VortexPreferences
    private lateinit var engine: VortexMpvEngine
    private val inPipModeState = mutableStateOf(false)
    private var isLandscapeLocked = false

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
                VortexPlayerScreen(
                    engine = engine,
                    prefs = prefs,
                    isInPip = inPipModeState.value,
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
        val extraUri = intent.getStringExtra(EXTRA_URI)
        val dataUri = intent.data
        val rawUri = extraUri ?: dataUri?.toString() ?: return

        val isStream = intent.getBooleanExtra(
            EXTRA_IS_STREAM,
            rawUri.startsWith("http", true) ||
                rawUri.startsWith("rtsp", true) ||
                rawUri.startsWith("rtmp", true) ||
                rawUri.startsWith("mms", true) ||
                rawUri.startsWith("udp", true) ||
                rawUri.startsWith("rtp", true) ||
                rawUri.startsWith("smb", true) ||
                rawUri.startsWith("ftp", true)
        )

        val resolvedName = intent.getStringExtra(EXTRA_TITLE)
            ?: dataUri?.let { MediaScanner.resolveDisplayName(this, it) }
            ?: rawUri.substringAfterLast('/').substringBefore('?').ifBlank { "Vortex Media" }

        val ext = intent.getStringExtra(EXTRA_EXTENSION)
            ?: if (isStream) SupportedFormats.detectProtocol(rawUri)
            else SupportedFormats.extractExtension(resolvedName)

        val resumePos = prefs.getResumePositionSec(rawUri)

        engine.loadMedia(
            uriString = rawUri,
            title = resolvedName.substringBeforeLast('.', resolvedName),
            extension = ext,
            isStream = isStream,
            startPositionSec = resumePos
        )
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
            // Clamp aspect ratio within Android PiP bounds (1:2.39 to 2.39:1)
            val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.45f, 2.35f)
            val rational = Rational((ratio * 100).roundToInt(), 100)
            val params = PictureInPictureParams.Builder()
                .setAspectRatio(rational)
                .build()
            runCatching { enterPictureInPictureMode(params) }
        } else {
            Toast.makeText(this, "Picture-in-Picture requires Android 8.0+", Toast.LENGTH_SHORT).show()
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
    }
}

@Composable
private fun VortexPlayerScreen(
    engine: VortexMpvEngine,
    prefs: VortexPreferences,
    isInPip: Boolean,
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
    var gestureProgress by remember { mutableFloatStateOf(0f) }
    var isLongPressBoost by remember { mutableStateOf(false) }
    var preBoostSpeed by remember { mutableStateOf(1.0) }
    var seekPreviewSec by remember { mutableStateOf<Double?>(null) }
    var quickFeedbackText by remember { mutableStateOf<String?>(null) }
    var isUserScrubbing by remember { mutableStateOf(false) }
    var sliderPos by remember { mutableFloatStateOf(0f) }

    val subtitlePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val ok = engine.loadExternalSubtitle(uri)
                onShowToast(if (ok) "External subtitle loaded!" else "Could not load subtitle file")
            }
        }
    }

    // Show controls automatically when video finishes so user can 1-tap Replay
    LaunchedEffect(state.isEnded) {
        if (state.isEnded) {
            controlsVisible = true
        }
    }

    // Auto-hide HUD after 4 seconds of inactivity
    LaunchedEffect(controlsVisible, state.isPlaying, activeSheet, isLocked) {
        if (controlsVisible && state.isPlaying && activeSheet == ActivePlayerSheet.NONE && !isLocked) {
            delay(4000)
            controlsVisible = false
        }
    }

    // Auto-clear brief toast pill
    LaunchedEffect(quickFeedbackText) {
        if (quickFeedbackText != null) {
            delay(1300)
            quickFeedbackText = null
        }
    }

    // Sleep timer countdown
    LaunchedEffect(sleepTimerMins) {
        val mins = sleepTimerMins ?: return@LaunchedEffect
        delay(mins * 60_000L)
        engine.pause()
        sleepTimerMins = null
        onShowToast("Sleep timer reached — playback paused")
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

        // 2. Pro Touch & Gesture Layer (disabled in PiP)
        if (!isInPip) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(isLocked, settings.doubleTapSeekSec, state.durationSec) {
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
                                        quickFeedbackText = "⏪ -${seekAmt.toInt()}s"
                                    }
                                    offset.x > width * 0.65f -> {
                                        engine.seekRelative(seekAmt)
                                        quickFeedbackText = "⏩ +${seekAmt.toInt()}s"
                                    }
                                    else -> {
                                        engine.togglePlayPause()
                                        quickFeedbackText = if (state.isPlaying) "⏸ Paused" else "▶ Playing"
                                    }
                                }
                            },
                            onLongPress = {
                                if (isLocked) return@detectTapGestures
                                preBoostSpeed = state.speed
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
                    .pointerInput(isLocked) {
                        var startBrightness = 0.5f
                        var startVolume = 100
                        var startPosSec = 0.0
                        var totalDragX = 0f
                        var totalDragY = 0f

                        detectDragGestures(
                            onDragStart = { startOffset ->
                                if (isLocked || activeSheet != ActivePlayerSheet.NONE) return@detectDragGestures
                                totalDragX = 0f
                                totalDragY = 0f
                                startBrightness = getBrightness()
                                startVolume = state.volume
                                startPosSec = state.positionSec
                                gestureMode = GestureMode.NONE
                            },
                            onDrag = { change, dragAmount ->
                                if (isLocked || activeSheet != ActivePlayerSheet.NONE) return@detectDragGestures
                                change.consume()
                                totalDragX += dragAmount.x
                                totalDragY += dragAmount.y

                                val w = containerSize.width.coerceAtLeast(1).toFloat()
                                val h = containerSize.height.coerceAtLeast(1).toFloat()

                                if (gestureMode == GestureMode.NONE && (abs(totalDragX) > 22f || abs(totalDragY) > 22f)) {
                                    gestureMode = if (abs(totalDragX) > abs(totalDragY)) {
                                        GestureMode.SEEK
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
                                        gestureProgress = next
                                        gestureLabel = "Brightness ${(next * 100).roundToInt()}%"
                                    }
                                    GestureMode.VOLUME -> {
                                        val delta = (-totalDragY / (h * 0.65f)) * 200f
                                        val nextVol = (startVolume + delta).roundToInt().coerceIn(0, 200)
                                        engine.setVolume(nextVol)
                                        gestureProgress = nextVol / 200f
                                        gestureLabel = if (nextVol > 100) "Volume $nextVol% (BOOST)" else "Volume $nextVol%"
                                    }
                                    GestureMode.SEEK -> {
                                        val secPerScreen = if (state.durationSec > 300) 120.0 else 60.0
                                        val deltaSec = (totalDragX / w) * secPerScreen
                                        val target = (startPosSec + deltaSec).coerceIn(0.0, state.durationSec.coerceAtLeast(1.0))
                                        seekPreviewSec = target
                                        gestureLabel = "${formatTimeSec(target)} (${formatDeltaSec(deltaSec)})"
                                    }
                                    GestureMode.NONE -> Unit
                                }
                            },
                            onDragEnd = {
                                if (gestureMode == GestureMode.SEEK) {
                                    seekPreviewSec?.let { engine.seekTo(it) }
                                }
                                gestureMode = GestureMode.NONE
                                seekPreviewSec = null
                            },
                            onDragCancel = {
                                gestureMode = GestureMode.NONE
                                seekPreviewSec = null
                            }
                        )
                    }
            )
        }

        // 3. Telemetry HUD (Top-Left overlay when enabled)
        if (showTelemetry && !isInPip) {
            CodecTelemetryHud(
                stats = state.telemetry,
                decoderMode = state.decoderMode,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .statusBarsPadding()
                    .padding(start = 16.dp, top = if (controlsVisible) 66.dp else 16.dp)
            )
        }

        // 4. Live Gesture / Boost / Feedback Pill
        if (!isInPip) {
            val pillText = when {
                isLongPressBoost -> "⚡ 2.0x Boost Speed"
                gestureMode != GestureMode.NONE -> gestureLabel
                quickFeedbackText != null -> quickFeedbackText!!
                else -> null
            }
            if (pillText != null) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(top = 68.dp),
                    shape = RoundedCornerShape(24.dp),
                    color = VortexObsidian.copy(alpha = 0.85f),
                    border = androidx.compose.foundation.BorderStroke(
                        1.dp,
                        if (isLongPressBoost || gestureLabel.contains("BOOST")) VortexAmber else VortexCyan
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val icon = when {
                            isLongPressBoost -> Icons.Rounded.FastForward
                            gestureMode == GestureMode.BRIGHTNESS -> Icons.Rounded.Brightness6
                            gestureMode == GestureMode.VOLUME -> Icons.AutoMirrored.Rounded.VolumeUp
                            else -> Icons.Rounded.Speed
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = if (isLongPressBoost || gestureLabel.contains("BOOST")) VortexAmber else VortexCyan,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = pillText,
                            color = VortexTextPrimary,
                            fontWeight = FontWeight.SemiBold,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // 5. Buffering Indicator
        if (state.isBuffering && state.errorMessage == null) {
            CircularProgressIndicator(
                modifier = Modifier.align(Alignment.Center).size(48.dp),
                color = VortexCyan,
                strokeWidth = 3.5.dp
            )
        }

        // 6. Error Recovery Card (with 1-tap SW FFmpeg fallback!)
        state.errorMessage?.let { err ->
            Surface(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(24.dp),
                shape = RoundedCornerShape(20.dp),
                color = VortexSurface.copy(alpha = 0.95f),
                border = androidx.compose.foundation.BorderStroke(1.dp, VortexRed.copy(alpha = 0.6f))
            ) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("Playback Notice", color = VortexRed, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(err, color = VortexTextPrimary, fontSize = 13.sp)
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                engine.setDecoderMode(DecoderMode.SW)
                                engine.loadMedia(state.uriString, state.title, state.extension, state.isStream)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Text("Retry with SW FFmpeg", fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onBack,
                            colors = ButtonDefaults.buttonColors(containerColor = VortexSurface)
                        ) {
                            Text("Close", color = VortexTextPrimary)
                        }
                    }
                }
            }
        }

        // 7. Main Cinema Controls Overlay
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
                        color = VortexObsidian.copy(alpha = 0.8f),
                        border = androidx.compose.foundation.BorderStroke(1.dp, VortexCyan)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(Icons.Rounded.Lock, contentDescription = "Unlock", tint = VortexCyan)
                            Text("Locked • Tap to Unlock", color = VortexTextPrimary, fontSize = 13.sp)
                        }
                    }
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    // Top Bar Gradient
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.TopCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Black.copy(alpha = 0.82f), Color.Transparent)
                                )
                            )
                            .statusBarsPadding()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(onClick = onBack) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back", tint = Color.White)
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = state.title.ifBlank { "VortexPlayer" },
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 15.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                BadgeTag(state.extension.uppercase(Locale.US), VortexCyan)
                                BadgeTag(state.decoderMode.label, VortexViolet)
                                if (state.speed != 1.0) {
                                    BadgeTag(String.format(Locale.US, "%.2fx", state.speed), VortexAmber)
                                }
                                if (state.abLoopA != null) {
                                    BadgeTag("A-B", VortexEmerald)
                                }
                                sleepTimerMins?.let {
                                    BadgeTag("💤 ${it}m", VortexAmber)
                                }
                            }
                        }

                        // Quick Decoder Cycle Pill
                        Surface(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    val modes = DecoderMode.entries
                                    val next = modes[(modes.indexOf(state.decoderMode) + 1) % modes.size]
                                    engine.setDecoderMode(next)
                                    quickFeedbackText = "Decoder: ${next.label}"
                                },
                            color = VortexObsidian.copy(alpha = 0.7f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, VortexCyan.copy(alpha = 0.6f))
                        ) {
                            Text(
                                text = state.decoderMode.label,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                color = VortexCyan,
                                fontWeight = FontWeight.Bold,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }

                        IconButton(onClick = {
                            onShareCurrent(state.uriString, state.title, state.isStream)
                        }) {
                            Icon(Icons.Rounded.Share, contentDescription = "Share", tint = Color.White)
                        }
                        IconButton(onClick = { showTelemetry = !showTelemetry }) {
                            Icon(
                                Icons.Rounded.Info,
                                contentDescription = "Telemetry HUD",
                                tint = if (showTelemetry) VortexCyan else Color.White
                            )
                        }
                        IconButton(onClick = {
                            scope.launch {
                                val saved = engine.captureScreenshot()
                                onShowToast(if (saved != null) "Screenshot saved: $saved" else "Screenshot failed")
                            }
                        }) {
                            Icon(Icons.Rounded.CameraAlt, contentDescription = "Screenshot", tint = Color.White)
                        }
                        IconButton(onClick = onEnterPip) {
                            Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = "PiP", tint = Color.White)
                        }
                        IconButton(onClick = onToggleOrientation) {
                            Icon(Icons.Rounded.ScreenRotation, contentDescription = "Rotate", tint = Color.White)
                        }
                        IconButton(onClick = { isLocked = true }) {
                            Icon(Icons.Rounded.LockOpen, contentDescription = "Lock Screen", tint = Color.White)
                        }
                    }

                    // Center Transport Controls
                    Row(
                        modifier = Modifier.align(Alignment.Center),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(28.dp)
                    ) {
                        Surface(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .clickable {
                                    engine.seekRelative(-settings.doubleTapSeekSec.toDouble())
                                    quickFeedbackText = "-${settings.doubleTapSeekSec}s"
                                },
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Replay10, contentDescription = "Rewind", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(70.dp)
                                .clip(CircleShape)
                                .clickable { engine.togglePlayPause() }
                                .border(2.dp, VortexCyan.copy(alpha = 0.85f), CircleShape),
                            color = VortexObsidian.copy(alpha = 0.72f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = when {
                                        state.isEnded -> Icons.Rounded.Replay
                                        state.isPlaying -> Icons.Rounded.Pause
                                        else -> Icons.Rounded.PlayArrow
                                    },
                                    contentDescription = if (state.isEnded) "Replay" else "Play/Pause",
                                    tint = VortexCyan,
                                    modifier = Modifier.size(40.dp)
                                )
                            }
                        }

                        Surface(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(CircleShape)
                                .clickable {
                                    engine.seekRelative(settings.doubleTapSeekSec.toDouble())
                                    quickFeedbackText = "+${settings.doubleTapSeekSec}s"
                                },
                            color = Color.Black.copy(alpha = 0.55f)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(Icons.Rounded.Forward10, contentDescription = "Forward", tint = Color.White, modifier = Modifier.size(30.dp))
                            }
                        }
                    }

                    // Bottom Bar Gradient: Timeline + Pro Action Bar
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter)
                            .background(
                                Brush.verticalGradient(
                                    listOf(Color.Transparent, Color.Black.copy(alpha = 0.88f))
                                )
                            )
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 10.dp)
                    ) {
                        val effectiveDuration = state.durationSec.coerceAtLeast(1.0)
                        val displayPos = if (isUserScrubbing) sliderPos.toDouble() else (seekPreviewSec ?: state.positionSec)

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = formatTimeSec(displayPos),
                                color = VortexCyan,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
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
                                    inactiveTrackColor = Color.White.copy(alpha = 0.25f)
                                )
                            )
                            Text(
                                text = formatTimeSec(state.durationSec),
                                color = VortexTextSecondary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 12.sp
                            )
                        }

                        // Scrollable Pro Control Dock
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ProDockButton(
                                icon = Icons.Rounded.Equalizer,
                                label = "Audio & EQ",
                                highlighted = state.volume > 100 || state.eqPreset != com.vortex.player.data.EqPreset.FLAT
                            ) { activeSheet = ActivePlayerSheet.AUDIO_EQ }

                            ProDockButton(
                                icon = Icons.Rounded.Subtitles,
                                label = if (state.secondarySubId > 0) "Dual Sub" else "Subtitles",
                                highlighted = state.selectedSubId > 0
                            ) { activeSheet = ActivePlayerSheet.SUBTITLES }

                            ProDockButton(
                                icon = Icons.Rounded.Tune,
                                label = "Video Lab",
                                highlighted = state.colorSettings.brightness != 0 ||
                                    state.colorSettings.contrast != 0 ||
                                    state.colorSettings.saturation != 0 ||
                                    state.colorSettings.deband
                            ) { activeSheet = ActivePlayerSheet.VIDEO_LAB }

                            ProDockButton(
                                icon = Icons.Rounded.AspectRatio,
                                label = "${String.format(Locale.US, "%.1fx", state.speed)} • ${state.aspectMode.label}",
                                highlighted = state.speed != 1.0 || state.aspectMode != com.vortex.player.data.AspectMode.FIT
                            ) { activeSheet = ActivePlayerSheet.SPEED_ASPECT }

                            ProDockButton(
                                icon = Icons.Rounded.Bookmarks,
                                label = "Tools & A-B",
                                highlighted = state.abLoopA != null || state.chapters.isNotEmpty()
                            ) { activeSheet = ActivePlayerSheet.CHAPTERS_TOOLS }

                            ProDockButton(
                                icon = Icons.Rounded.Timer,
                                label = sleepTimerMins?.let { "${it}m" } ?: "Sleep",
                                highlighted = sleepTimerMins != null
                            ) { activeSheet = ActivePlayerSheet.SLEEP_TIMER }

                            ProDockButton(
                                icon = Icons.Rounded.Share,
                                label = "Share",
                                highlighted = false
                            ) {
                                onShareCurrent(state.uriString, state.title, state.isStream)
                            }

                            ProDockButton(
                                icon = Icons.Rounded.Headphones,
                                label = if (state.backgroundAudioEnabled) "BG Audio ON" else "BG Audio",
                                highlighted = state.backgroundAudioEnabled
                            ) {
                                val next = !state.backgroundAudioEnabled
                                engine.setBackgroundAudioEnabled(next)
                                quickFeedbackText = if (next) "Background Audio Enabled" else "Background Audio Off"
                            }
                        }
                    }
                }
            }
        }

        // 8. Active Pro Bottom Sheet
        if (!isInPip && activeSheet != ActivePlayerSheet.NONE) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.BottomCenter) {
                when (activeSheet) {
                    ActivePlayerSheet.AUDIO_EQ -> PlayerProSheetContainer(
                        title = "Audio & 10-Band Equalizer",
                        subtitle = "FFmpeg DSP • Software Boost up to 200%",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { AudioEqSheetContent(state, engine) }

                    ActivePlayerSheet.SUBTITLES -> PlayerProSheetContainer(
                        title = "Dual Subtitles & Sync",
                        subtitle = "ASS / SSA / SRT / VTT / PGS Engine",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        SubtitlesSheetContent(
                            state = state,
                            engine = engine,
                            onPickExternalSubtitle = { subtitlePicker.launch(arrayOf("*/*")) }
                        )
                    }

                    ActivePlayerSheet.VIDEO_LAB -> PlayerProSheetContainer(
                        title = "Video Lab & HDR Pipeline",
                        subtitle = "Real-time Color, Deband, Tone-Mapping & Decoder",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { VideoLabSheetContent(state, engine) }

                    ActivePlayerSheet.SPEED_ASPECT -> PlayerProSheetContainer(
                        title = "Speed & Aspect Framing",
                        subtitle = "0.25x – 4.0x Pitch-Corrected Playback",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) { SpeedAspectSheetContent(state, engine) }

                    ActivePlayerSheet.CHAPTERS_TOOLS -> PlayerProSheetContainer(
                        title = "Pro Tools, A-B Loop & Chapters",
                        subtitle = "Frame Stepping • Screenshots • Chapters",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        ChaptersToolsSheetContent(
                            state = state,
                            engine = engine,
                            onTakeScreenshot = {
                                scope.launch {
                                    val saved = engine.captureScreenshot()
                                    onShowToast(if (saved != null) "Screenshot saved: $saved" else "Screenshot failed")
                                }
                            },
                            onToggleTelemetry = { showTelemetry = !showTelemetry },
                            showTelemetry = showTelemetry
                        )
                    }

                    ActivePlayerSheet.SLEEP_TIMER -> PlayerProSheetContainer(
                        title = "Sleep Timer",
                        subtitle = "Automatically pause playback after timer expires",
                        onDismiss = { activeSheet = ActivePlayerSheet.NONE }
                    ) {
                        SleepTimerSheetContent(
                            remainingMinutes = sleepTimerMins,
                            onSelectMinutes = { mins ->
                                sleepTimerMins = mins
                                activeSheet = ActivePlayerSheet.NONE
                                quickFeedbackText = mins?.let { "Sleep Timer: ${it}m" } ?: "Sleep Timer Off"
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
private fun BadgeTag(text: String, accent: Color) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = accent.copy(alpha = 0.2f),
        border = androidx.compose.foundation.BorderStroke(0.8.dp, accent.copy(alpha = 0.55f))
    ) {
        Text(
            text = text,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
            color = accent,
            fontFamily = FontFamily.Monospace,
            fontWeight = FontWeight.Bold,
            fontSize = 10.sp
        )
    }
}

@Composable
private fun ProDockButton(
    icon: ImageVector,
    label: String,
    highlighted: Boolean,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        color = if (highlighted) VortexCyan.copy(alpha = 0.2f) else VortexSurface.copy(alpha = 0.72f),
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = if (highlighted) VortexCyan else Color.White.copy(alpha = 0.16f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) VortexCyan else Color.White,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = label,
                color = if (highlighted) VortexCyan else Color.White,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium
            )
        }
    }
}
