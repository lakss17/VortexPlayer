package com.vortex.player.player

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.RotateRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.player.data.AspectMode
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.EQ_FREQUENCIES
import com.vortex.player.data.EqPreset
import com.vortex.player.data.TelemetryStats
import com.vortex.player.data.ToneMappingMode
import com.vortex.player.data.formatTimeSec
import com.vortex.player.engine.VortexMpvEngine
import com.vortex.player.engine.VortexPlayerState
import com.vortex.player.ui.theme.VortexAmber
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexEmerald
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexOutline
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexSurfaceElevated
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.ui.theme.VortexViolet
import java.util.Locale
import kotlin.math.roundToInt

enum class ActivePlayerSheet {
    NONE,
    AUDIO_EQ,
    SUBTITLES,
    VIDEO_LAB,
    SPEED_ASPECT,
    CHAPTERS_TOOLS,
    SLEEP_TIMER
}

@Composable
fun PlayerProSheetContainer(
    title: String,
    subtitle: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.Black.copy(alpha = 0.45f))
            .clickable(onClick = onDismiss),
        contentAlignment = Alignment.BottomCenter
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp)
                .clickable(enabled = false) {},
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
            color = VortexSurface.copy(alpha = 0.96f),
            tonalElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 16.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = VortexTextPrimary,
                            fontWeight = FontWeight.Medium
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = VortexTextSecondary
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Rounded.Close, contentDescription = "Close", tint = VortexTextSecondary)
                    }
                }
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 10.dp),
                    color = VortexOutline
                )
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    content()
                    Spacer(Modifier.height(12.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioEqSheetContent(
    state: VortexPlayerState,
    engine: VortexMpvEngine
) {
    // Audio Track Selector
    SectionTitle(Icons.Rounded.Audiotrack, "Audio Tracks (${state.audioTracks.size})")
    if (state.audioTracks.isEmpty()) {
        Text("No embedded audio tracks detected", color = VortexTextSecondary, fontSize = 13.sp)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TrackOptionRow(
                label = "Disable Audio (Mute Track)",
                selected = state.selectedAudioId <= 0,
                onClick = { engine.selectAudioTrack(-1) }
            )
            state.audioTracks.forEach { track ->
                TrackOptionRow(
                    label = track.displayLabel,
                    selected = track.id == state.selectedAudioId,
                    onClick = { engine.selectAudioTrack(track.id) }
                )
            }
        }
    }

    HorizontalDivider(color = VortexOutline)

    // Volume Boost up to 200%
    SectionTitle(Icons.Rounded.GraphicEq, "Software Volume Boost (${state.volume}%)")
    Slider(
        value = state.volume.toFloat(),
        onValueChange = { engine.setVolume(it.roundToInt()) },
        valueRange = 0f..200f,
        colors = SliderDefaults.colors(
            thumbColor = if (state.volume > 100) VortexAmber else VortexCyan,
            activeTrackColor = if (state.volume > 100) VortexAmber else VortexCyan
        )
    )
    Text(
        text = if (state.volume > 100) "BOOST ACTIVE (+${state.volume - 100}% software gain)" else "Standard range (slide above 100% for boost)",
        color = if (state.volume > 100) VortexAmber else VortexTextSecondary,
        fontSize = 12.sp
    )

    // Audio Sync Delay
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Audio Sync Delay: ${String.format(Locale.US, "%+.2fs", state.audioDelaySec)}",
            color = VortexTextPrimary,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallChipButton("-0.1s") { engine.setAudioDelay(state.audioDelaySec - 0.1) }
            SmallChipButton("0") { engine.setAudioDelay(0.0) }
            SmallChipButton("+0.1s") { engine.setAudioDelay(state.audioDelaySec + 0.1) }
        }
    }

    HorizontalDivider(color = VortexOutline)

    // 10-Band Parametric Equalizer
    SectionTitle(Icons.Rounded.Equalizer, "10-Band Parametric Equalizer (FFmpeg DSP)")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        EqPreset.entries.forEach { preset ->
            FilterChip(
                selected = state.eqPreset == preset,
                onClick = { engine.applyEqPreset(preset) },
                label = { Text(preset.label, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VortexCyan.copy(alpha = 0.22f),
                    selectedLabelColor = VortexCyan
                )
            )
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        EQ_FREQUENCIES.forEachIndexed { idx, freq ->
            val gain = state.eqBands.getOrElse(idx) { 0f }
            val label = if (freq >= 1000) "${freq / 1000}kHz" else "${freq}Hz"
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    modifier = Modifier.width(54.dp),
                    color = VortexTextSecondary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
                Slider(
                    modifier = Modifier.weight(1f),
                    value = gain,
                    onValueChange = { engine.setEqBand(idx, it) },
                    valueRange = -12f..12f,
                    colors = SliderDefaults.colors(
                        thumbColor = VortexViolet,
                        activeTrackColor = VortexViolet
                    )
                )
                Text(
                    text = String.format(Locale.US, "%+.0fdB", gain),
                    modifier = Modifier.width(46.dp),
                    color = VortexTextPrimary,
                    fontFamily = FontFamily.Monospace,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
fun SubtitlesSheetContent(
    state: VortexPlayerState,
    engine: VortexMpvEngine,
    onPickExternalSubtitle: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(Icons.Rounded.Subtitles, "Primary Subtitle")
        OutlinedButton(
            onClick = onPickExternalSubtitle,
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("Load SRT / ASS / VTT", fontSize = 12.sp)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        TrackOptionRow(
            label = "Off (No Primary Subtitle)",
            selected = state.selectedSubId <= 0,
            onClick = { engine.selectPrimarySubtitle(-1) }
        )
        state.subtitleTracks.forEach { track ->
            TrackOptionRow(
                label = track.displayLabel,
                selected = track.id == state.selectedSubId,
                onClick = { engine.selectPrimarySubtitle(track.id) }
            )
        }
    }

    if (state.subtitleTracks.size >= 2) {
        HorizontalDivider(color = VortexOutline)
        SectionTitle(Icons.Rounded.Subtitles, "Dual Subtitle (Secondary Top Track)")
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            TrackOptionRow(
                label = "Off (Single Subtitle Mode)",
                selected = state.secondarySubId <= 0,
                onClick = { engine.selectSecondarySubtitle(-1) }
            )
            state.subtitleTracks.forEach { track ->
                if (track.id != state.selectedSubId) {
                    TrackOptionRow(
                        label = track.displayLabel,
                        selected = track.id == state.secondarySubId,
                        onClick = { engine.selectSecondarySubtitle(track.id) }
                    )
                }
            }
        }
    }

    HorizontalDivider(color = VortexOutline)

    // Subtitle Sync Delay
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Subtitle Delay: ${String.format(Locale.US, "%+.2fs", state.subDelaySec)}",
            color = VortexTextPrimary,
            fontWeight = FontWeight.Medium
        )
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            SmallChipButton("-0.25s") { engine.setSubtitleDelay(state.subDelaySec - 0.25) }
            SmallChipButton("0") { engine.setSubtitleDelay(0.0) }
            SmallChipButton("+0.25s") { engine.setSubtitleDelay(state.subDelaySec + 0.25) }
        }
    }

    // Subtitle Scale
    LabeledSliderRow(
        label = "Subtitle Size",
        valueText = "${(state.subScale * 100).roundToInt()}%",
        value = state.subScale.toFloat(),
        range = 0.5f..2.5f,
        onValueChange = { engine.setSubtitleScale(it.toDouble()) }
    )

    // Subtitle Vertical Position
    LabeledSliderRow(
        label = "Vertical Position",
        valueText = "${state.subPos}%",
        value = state.subPos.toFloat(),
        range = 20f..100f,
        onValueChange = { engine.setSubtitlePosition(it.roundToInt()) }
    )

    // Override ASS/SSA Styling
    ToggleRow(
        title = "Override ASS / SSA Styles",
        subtitle = "Apply Vortex scaling to styled anime/karaoke subtitles",
        checked = state.subAssOverride,
        onCheckedChange = { engine.toggleSubAssOverride(it) }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun VideoLabSheetContent(
    state: VortexPlayerState,
    engine: VortexMpvEngine
) {
    val c = state.colorSettings

    // Decoder Engine Switcher
    SectionTitle(Icons.Rounded.Memory, "Decoding Pipeline (HW+ / HW / SW FFmpeg)")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        DecoderMode.entries.forEach { mode ->
            val selected = state.decoderMode == mode
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { engine.setDecoderMode(mode) }
                    .border(
                        width = 1.dp,
                        color = if (selected) VortexCyan else VortexOutline,
                        shape = RoundedCornerShape(12.dp)
                    ),
                color = if (selected) VortexCyan.copy(alpha = 0.18f) else VortexSurfaceElevated
            ) {
                Column(
                    modifier = Modifier.padding(10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = mode.label,
                        color = if (selected) VortexCyan else VortexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = when (mode) {
                            DecoderMode.HW_PLUS -> "Zero-Copy"
                            DecoderMode.HW_COPY -> "HW+Filters"
                            DecoderMode.SW -> "Full FFmpeg"
                        },
                        color = VortexTextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
        }
    }

    HorizontalDivider(color = VortexOutline)

    // Real-Time Color Grading
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(Icons.Rounded.Tune, "Real-Time Color & Picture")
        SmallChipButton("Reset All") { engine.resetColorSettings() }
    }

    LabeledSliderRow("Brightness", "${c.brightness}", c.brightness.toFloat(), -100f..100f) { v ->
        engine.updateColorSettings { it.copy(brightness = v.roundToInt()) }
    }
    LabeledSliderRow("Contrast", "${c.contrast}", c.contrast.toFloat(), -100f..100f) { v ->
        engine.updateColorSettings { it.copy(contrast = v.roundToInt()) }
    }
    LabeledSliderRow("Saturation", "${c.saturation}", c.saturation.toFloat(), -100f..100f) { v ->
        engine.updateColorSettings { it.copy(saturation = v.roundToInt()) }
    }
    LabeledSliderRow("Gamma", "${c.gamma}", c.gamma.toFloat(), -100f..100f) { v ->
        engine.updateColorSettings { it.copy(gamma = v.roundToInt()) }
    }
    LabeledSliderRow("Hue", "${c.hue}", c.hue.toFloat(), -100f..100f) { v ->
        engine.updateColorSettings { it.copy(hue = v.roundToInt()) }
    }

    HorizontalDivider(color = VortexOutline)

    // HDR Tone Mapping
    SectionTitle(Icons.Rounded.AutoAwesome, "HDR Tone-Mapping Algorithm")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        ToneMappingMode.entries.forEach { tm ->
            FilterChip(
                selected = c.toneMapping == tm,
                onClick = { engine.updateColorSettings { it.copy(toneMapping = tm) } },
                label = { Text(tm.label, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VortexViolet.copy(alpha = 0.25f),
                    selectedLabelColor = VortexViolet
                )
            )
        }
    }

    HorizontalDivider(color = VortexOutline)

    // Post-Processing & Geometry
    SectionTitle(Icons.Rounded.HighQuality, "Post-Processing & Geometry")
    ToggleRow(
        title = "GPU Debanding",
        subtitle = "Eliminates color banding artifacts in 8-bit anime & compressed videos",
        checked = c.deband,
        onCheckedChange = { enabled -> engine.updateColorSettings { it.copy(deband = enabled) } }
    )
    ToggleRow(
        title = "Deinterlacing",
        subtitle = "Smooths interlaced broadcast TV / DVD (.ts, .vob, .m2ts)",
        checked = c.deinterlace,
        onCheckedChange = { enabled -> engine.updateColorSettings { it.copy(deinterlace = enabled) } }
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(
            modifier = Modifier.weight(1f),
            onClick = { engine.updateColorSettings { it.copy(mirrorH = !it.mirrorH) } }
        ) {
            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (c.mirrorH) "Mirror ON" else "Mirror H", fontSize = 12.sp)
        }
        OutlinedButton(
            modifier = Modifier.weight(1f),
            onClick = { engine.updateColorSettings { it.copy(flipV = !it.flipV) } }
        ) {
            Icon(Icons.Rounded.Flip, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text(if (c.flipV) "Flip V ON" else "Flip V", fontSize = 12.sp)
        }
        OutlinedButton(
            modifier = Modifier.weight(1f),
            onClick = { engine.updateColorSettings { it.copy(rotationDeg = (it.rotationDeg + 90) % 360) } }
        ) {
            Icon(Icons.AutoMirrored.Rounded.RotateRight, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(4.dp))
            Text("${c.rotationDeg}°", fontSize = 12.sp)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SpeedAspectSheetContent(
    state: VortexPlayerState,
    engine: VortexMpvEngine
) {
    SectionTitle(Icons.Rounded.Speed, "Playback Speed (${String.format(Locale.US, "%.2fx", state.speed)})")
    Slider(
        value = state.speed.toFloat(),
        onValueChange = { engine.setSpeed((it * 20).roundToInt() / 20.0) },
        valueRange = 0.25f..4.0f,
        colors = SliderDefaults.colors(thumbColor = VortexCyan, activeTrackColor = VortexCyan)
    )
    val speedPresets = listOf(0.25, 0.5, 0.75, 1.0, 1.25, 1.5, 1.75, 2.0, 3.0, 4.0)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        speedPresets.forEach { sp ->
            FilterChip(
                selected = kotlin.math.abs(state.speed - sp) < 0.03,
                onClick = { engine.setSpeed(sp) },
                label = { Text("${sp}x", fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VortexCyan.copy(alpha = 0.22f),
                    selectedLabelColor = VortexCyan
                )
            )
        }
    }

    HorizontalDivider(color = VortexOutline)

    SectionTitle(Icons.Rounded.HighQuality, "Aspect Ratio & Framing")
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        AspectMode.entries.forEach { mode ->
            FilterChip(
                selected = state.aspectMode == mode,
                onClick = { engine.setAspectMode(mode) },
                label = { Text(mode.label, fontSize = 12.sp) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = VortexViolet.copy(alpha = 0.25f),
                    selectedLabelColor = VortexViolet
                )
            )
        }
    }

    LabeledSliderRow(
        label = "Digital Zoom",
        valueText = String.format(Locale.US, "%+.0f%%", state.zoomLevel * 100),
        value = state.zoomLevel.toFloat(),
        range = -0.5f..2.0f,
        onValueChange = { engine.setZoom(it.toDouble()) }
    )
}

@Composable
fun ChaptersToolsSheetContent(
    state: VortexPlayerState,
    engine: VortexMpvEngine,
    onTakeScreenshot: () -> Unit,
    onToggleTelemetry: () -> Unit,
    showTelemetry: Boolean
) {
    // Precision A-B Loop
    SectionTitle(Icons.Rounded.Refresh, "Precision A-B Loop & Frame Step")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Button(
            modifier = Modifier.weight(1f),
            onClick = { engine.toggleAbLoop() },
            colors = ButtonDefaults.buttonColors(
                containerColor = if (state.abLoopA != null) VortexAmber else VortexCyan,
                contentColor = VortexObsidian
            )
        ) {
            val label = when {
                state.abLoopA == null -> "Set Point A"
                state.abLoopB == null -> "Set Point B (A=${formatTimeSec(state.abLoopA)})"
                else -> "Clear Loop (${formatTimeSec(state.abLoopA)}-${formatTimeSec(state.abLoopB)})"
            }
            Text(label, fontSize = 12.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(modifier = Modifier.weight(1f), onClick = { engine.frameStepBackward() }) {
            Text("◀ Frame -1", fontSize = 12.sp)
        }
        OutlinedButton(modifier = Modifier.weight(1f), onClick = { engine.frameStepForward() }) {
            Text("Frame +1 ▶", fontSize = 12.sp)
        }
        OutlinedButton(modifier = Modifier.weight(1f), onClick = onTakeScreenshot) {
            Text("Screenshot", fontSize = 12.sp)
        }
    }

    ToggleRow(
        title = "Live Codec & Telemetry HUD",
        subtitle = "Show real-time bitrate, FPS, pixel format, hwdec & A/V sync overlay",
        checked = showTelemetry,
        onCheckedChange = { onToggleTelemetry() }
    )

    ToggleRow(
        title = "Background Audio Playback",
        subtitle = "Keep audio running when app is minimized or screen turns off",
        checked = state.backgroundAudioEnabled,
        onCheckedChange = { engine.setBackgroundAudioEnabled(it) }
    )

    HorizontalDivider(color = VortexOutline)

    // Embedded Chapters
    SectionTitle(Icons.Rounded.Bookmarks, "Embedded Chapters (${state.chapters.size})")
    if (state.chapters.isEmpty()) {
        Text("No embedded MKV/MP4 chapters found in this media.", color = VortexTextSecondary, fontSize = 13.sp)
    } else {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            state.chapters.forEach { chapter ->
                TrackOptionRow(
                    label = "${formatTimeSec(chapter.timeSec)}  •  ${chapter.title}",
                    selected = chapter.index == state.currentChapterIndex,
                    onClick = { engine.jumpToChapter(chapter.index) }
                )
            }
        }
    }
}

@Composable
fun SleepTimerSheetContent(
    remainingMinutes: Int?,
    onSelectMinutes: (Int?) -> Unit
) {
    SectionTitle(Icons.Rounded.Timer, "Auto-Pause Sleep Timer")
    val options = listOf(null to "Off", 10 to "10 Minutes", 15 to "15 Minutes", 30 to "30 Minutes", 45 to "45 Minutes", 60 to "1 Hour", 90 to "1.5 Hours")
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEach { (mins, label) ->
            TrackOptionRow(
                label = label,
                selected = remainingMinutes == mins,
                onClick = { onSelectMinutes(mins) }
            )
        }
    }
}

@Composable
fun CodecTelemetryHud(
    stats: TelemetryStats,
    decoderMode: DecoderMode,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = VortexObsidian.copy(alpha = 0.84f),
        border = androidx.compose.foundation.BorderStroke(0.6.dp, VortexOutline)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = "Info Media",
                color = VortexCyan,
                fontWeight = FontWeight.Medium,
                fontSize = 11.sp
            )
            HudLine("Container", stats.container.uppercase(Locale.US))
            HudLine("Video", "${stats.videoCodec} (${stats.width}x${stats.height} @ ${String.format(Locale.US, "%.2f", stats.fps)} fps)")
            HudLine("Decoder", "${decoderMode.label} → ${stats.hwdecCurrent} • ${stats.pixelFormat}")
            HudLine("Bitrate", if (stats.videoBitrateKbps > 0) String.format(Locale.US, "%.0f kbps", stats.videoBitrateKbps) else "N/A")
            HudLine("Audio", "${stats.audioCodec.uppercase(Locale.US)} • ${stats.audioChannels} • ${stats.audioSampleRate} Hz")
            HudLine("Sync/Drop", String.format(Locale.US, "A/V %+.1fms • Drop %d • Cache %.1fs", stats.avSyncMs, stats.droppedFrames, stats.cacheDurationSec))
        }
    }
}

@Composable
private fun HudLine(label: String, value: String) {
    Row {
        Text(
            text = "$label: ",
            color = VortexTextSecondary,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp
        )
        Text(
            text = value,
            color = VortexEmerald,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun SectionTitle(icon: androidx.compose.ui.graphics.vector.ImageVector, text: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, contentDescription = null, tint = VortexCyan, modifier = Modifier.size(17.dp))
        Text(text = text, color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
    }
}

@Composable
private fun TrackOptionRow(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) VortexCyan.copy(alpha = 0.14f) else VortexSurfaceElevated.copy(alpha = 0.55f))
            .border(
                width = 0.6.dp,
                color = if (selected) VortexCyan.copy(alpha = 0.55f) else Color.Transparent,
                shape = RoundedCornerShape(10.dp)
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            color = if (selected) VortexCyan else VortexTextPrimary,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.Medium else FontWeight.Normal,
            modifier = Modifier.weight(1f),
            maxLines = 2,
            overflow = TextOverflow.Ellipsis
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = VortexCyan, modifier = Modifier.size(18.dp))
        }
    }
}

@Composable
private fun LabeledSliderRow(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit
) {
    Column {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(label, color = VortexTextPrimary, fontSize = 13.sp)
            Text(valueText, color = VortexCyan, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
        }
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = range,
            colors = SliderDefaults.colors(thumbColor = VortexCyan, activeTrackColor = VortexCyan)
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(VortexSurfaceElevated)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = VortexTextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            Text(subtitle, color = VortexTextSecondary, fontSize = 11.sp)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = VortexObsidian,
                checkedTrackColor = VortexCyan
            )
        )
    }
}

@Composable
private fun SmallChipButton(label: String, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .clickable(onClick = onClick),
        color = VortexSurfaceElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
    ) {
        Text(
            text = label,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            color = VortexTextPrimary,
            fontSize = 12.sp,
            fontFamily = FontFamily.Monospace
        )
    }
}
