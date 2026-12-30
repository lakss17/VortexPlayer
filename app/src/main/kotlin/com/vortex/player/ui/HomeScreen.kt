package com.vortex.player.ui

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleFilled
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.player.data.AppSettings
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.SavedStream
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.VideoFolder
import com.vortex.player.data.VideoItem
import com.vortex.player.data.VideoThumbnailLoader
import com.vortex.player.data.VortexPreferences
import com.vortex.player.data.WatchHistoryEntry
import com.vortex.player.data.formatFileSize
import com.vortex.player.data.formatTimeSec
import com.vortex.player.ui.theme.VortexAmber
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexEmerald
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexOutline
import com.vortex.player.ui.theme.VortexRed
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexSurfaceElevated
import com.vortex.player.ui.theme.VortexSurfaceHighlight
import com.vortex.player.ui.theme.VortexTextMuted
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.ui.theme.VortexViolet
import com.vortex.player.utils.ShareHelper
import java.util.Locale
import kotlin.math.roundToInt

private enum class HomeTab(val label: String) {
    LIBRARY("Library"),
    STREAMS("Streams"),
    HISTORY("History"),
    SETTINGS("Pro Lab")
}

private enum class SortOption(val label: String) {
    DATE_DESC("Newest First"),
    NAME_ASC("Name (A-Z)"),
    SIZE_DESC("Largest Size"),
    DURATION_DESC("Longest Duration")
}

@Composable
fun VortexHomeScreen(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    prefs: VortexPreferences,
    onRequestPermission: () -> Unit,
    onRefreshLibrary: () -> Unit,
    onPickAnyFile: () -> Unit,
    onPlayVideo: (uriString: String, title: String, extension: String, isStream: Boolean) -> Unit
) {
    var activeTab by remember { mutableStateOf(HomeTab.LIBRARY) }
    val history by prefs.history.collectAsState()
    val streams by prefs.streams.collectAsState()
    val settings by prefs.settings.collectAsState()

    val historyByUri = remember(history) { history.associateBy { it.uriString } }

    Scaffold(
        containerColor = VortexObsidian,
        floatingActionButton = {
            if (activeTab == HomeTab.LIBRARY) {
                ExtendedFloatingActionButton(
                    onClick = onPickAnyFile,
                    containerColor = VortexCyan,
                    contentColor = VortexObsidian,
                    icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null) },
                    text = { Text("Open Any File", fontWeight = FontWeight.Bold) }
                )
            }
        },
        bottomBar = {
            NavigationBar(
                containerColor = VortexSurface,
                tonalElevation = 0.dp
            ) {
                val items = listOf(
                    HomeTab.LIBRARY to Icons.Rounded.VideoLibrary,
                    HomeTab.STREAMS to Icons.Rounded.LiveTv,
                    HomeTab.HISTORY to Icons.Rounded.History,
                    HomeTab.SETTINGS to Icons.Rounded.Settings
                )
                items.forEach { (tab, icon) ->
                    NavigationBarItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label, fontSize = 11.sp) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = VortexCyan,
                            selectedTextColor = VortexCyan,
                            indicatorColor = VortexCyan.copy(alpha = 0.16f),
                            unselectedIconColor = VortexTextSecondary,
                            unselectedTextColor = VortexTextSecondary
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            VortexTopBrandHeader(
                videoCount = videos.size,
                activeTab = activeTab,
                onRefresh = onRefreshLibrary
            )

            when (activeTab) {
                HomeTab.LIBRARY -> LibraryTabContent(
                    videos = videos,
                    folders = folders,
                    historyByUri = historyByUri,
                    isScanning = isScanning,
                    hasStoragePermission = hasStoragePermission,
                    onRequestPermission = onRequestPermission,
                    onPickAnyFile = onPickAnyFile,
                    onPlayVideo = onPlayVideo
                )

                HomeTab.STREAMS -> StreamsTabContent(
                    streams = streams,
                    onPlayStream = { name, url ->
                        val proto = SupportedFormats.detectProtocol(url)
                        onPlayVideo(url, name, proto, true)
                    },
                    onSaveStream = { name, url -> prefs.addStream(name, url) },
                    onDeleteStream = { id -> prefs.deleteStream(id) }
                )

                HomeTab.HISTORY -> HistoryTabContent(
                    history = history,
                    onResume = { entry ->
                        onPlayVideo(entry.uriString, entry.title, entry.extension, entry.isStream)
                    },
                    onRemove = { uri -> prefs.removeHistoryEntry(uri) },
                    onClearAll = { prefs.clearHistory() }
                )

                HomeTab.SETTINGS -> ProSettingsTabContent(
                    settings = settings,
                    onUpdate = { transform -> prefs.updateSettings(transform) }
                )
            }
        }
    }
}

@Composable
private fun VortexTopBrandHeader(
    videoCount: Int,
    activeTab: HomeTab,
    onRefresh: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.horizontalGradient(
                    listOf(VortexSurface, VortexSurfaceElevated.copy(alpha = 0.7f))
                )
            )
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(Brush.linearGradient(listOf(VortexCyan, VortexViolet))),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = VortexObsidian,
                    modifier = Modifier.size(26.dp)
                )
            }
            Column {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "VortexPlayer",
                        style = MaterialTheme.typography.titleLarge,
                        color = VortexTextPrimary,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = VortexCyan.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "PRO",
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            color = VortexCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp
                        )
                    }
                }
                Text(
                    text = "libmpv + FFmpeg • All-Format Engine • $videoCount local videos",
                    color = VortexTextSecondary,
                    fontSize = 11.sp
                )
            }
        }
        if (activeTab == HomeTab.LIBRARY) {
            IconButton(onClick = onRefresh) {
                Icon(Icons.Rounded.Refresh, contentDescription = "Rescan", tint = VortexCyan)
            }
        }
    }
}

@Composable
private fun LibraryTabContent(
    videos: List<VideoItem>,
    folders: List<VideoFolder>,
    historyByUri: Map<String, WatchHistoryEntry>,
    isScanning: Boolean,
    hasStoragePermission: Boolean,
    onRequestPermission: () -> Unit,
    onPickAnyFile: () -> Unit,
    onPlayVideo: (String, String, String, Boolean) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var showFolders by remember { mutableStateOf(false) }
    var selectedFolder by remember { mutableStateOf<VideoFolder?>(null) }
    var sortOption by remember { mutableStateOf(SortOption.DATE_DESC) }
    var sortMenuExpanded by remember { mutableStateOf(false) }

    val baseVideos = selectedFolder?.videos ?: videos
    val filteredVideos = remember(baseVideos, searchQuery, sortOption) {
        val q = searchQuery.trim().lowercase(Locale.US)
        val matched = if (q.isBlank()) baseVideos else baseVideos.filter {
            it.title.lowercase(Locale.US).contains(q) ||
                it.extension.lowercase(Locale.US).contains(q) ||
                it.folderName.lowercase(Locale.US).contains(q)
        }
        when (sortOption) {
            SortOption.DATE_DESC -> matched.sortedByDescending { it.dateAddedSec }
            SortOption.NAME_ASC -> matched.sortedBy { it.title.lowercase(Locale.US) }
            SortOption.SIZE_DESC -> matched.sortedByDescending { it.sizeBytes }
            SortOption.DURATION_DESC -> matched.sortedByDescending { it.durationMs }
        }
    }

    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasStoragePermission) {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                colors = CardDefaults.cardColors(containerColor = VortexSurfaceElevated),
                border = androidx.compose.foundation.BorderStroke(1.dp, VortexCyan.copy(alpha = 0.5f))
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Grant Media Access to Auto-Scan All Videos",
                        color = VortexTextPrimary,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Allow storage access to scan MP4, MKV, AVI, FLV, WMV, TS, RMVB, VOB, MOV & 35+ formats automatically — or tap 'Open Any File' below.",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRequestPermission,
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Text("Grant Permission", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(onClick = onPickAnyFile) {
                            Text("Browse Files")
                        }
                    }
                }
            }
        }

        // Search + View Toggle + Sort Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Search title, .mkv, .avi, .flv...", fontSize = 13.sp, color = VortexTextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VortexCyan) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear", tint = VortexTextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VortexCyan,
                    unfocusedBorderColor = VortexOutline,
                    focusedContainerColor = VortexSurface,
                    unfocusedContainerColor = VortexSurface
                )
            )

            Box {
                IconButton(
                    onClick = { sortMenuExpanded = true },
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(VortexSurfaceElevated)
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Sort", tint = VortexTextPrimary)
                }
                DropdownMenu(
                    expanded = sortMenuExpanded,
                    onDismissRequest = { sortMenuExpanded = false }
                ) {
                    SortOption.entries.forEach { opt ->
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = opt.label,
                                    color = if (sortOption == opt) VortexCyan else VortexTextPrimary,
                                    fontWeight = if (sortOption == opt) FontWeight.Bold else FontWeight.Normal
                                )
                            },
                            onClick = {
                                sortOption = opt
                                sortMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        // All Videos / Folders Filter Chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (selectedFolder != null) {
                FilterChip(
                    selected = true,
                    onClick = { selectedFolder = null },
                    leadingIcon = { Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text(selectedFolder!!.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexViolet.copy(alpha = 0.25f),
                        selectedLabelColor = VortexViolet
                    )
                )
            } else {
                FilterChip(
                    selected = !showFolders,
                    onClick = { showFolders = false },
                    label = { Text("All Videos (${videos.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexCyan.copy(alpha = 0.2f),
                        selectedLabelColor = VortexCyan
                    )
                )
                FilterChip(
                    selected = showFolders,
                    onClick = { showFolders = true },
                    label = { Text("Folders (${folders.size})") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexViolet.copy(alpha = 0.22f),
                        selectedLabelColor = VortexViolet
                    )
                )
            }
        }

        if (isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = VortexCyan)
                    Text("Scanning storage for all video extensions...", color = VortexTextSecondary, fontSize = 13.sp)
                }
            }
        } else if (showFolders && selectedFolder == null) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(folders, key = { it.path }) { folder ->
                    FolderCard(folder = folder, onClick = { selectedFolder = folder })
                }
            }
        } else if (filteredVideos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(56.dp))
                    Text("No videos found yet", color = VortexTextPrimary, fontWeight = FontWeight.SemiBold, fontSize = 16.sp)
                    Text(
                        text = "Tap 'Open Any File' to pick any MKV, MP4, AVI, FLV, RMVB, TS, WMV, MOV, VOB or switch to the Streams tab to test 4K HLS streams!",
                        color = VortexTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 92.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(filteredVideos, key = { "${it.id}_${it.uriString}" }) { item ->
                    VideoItemCard(
                        item = item,
                        history = historyByUri[item.uriString],
                        onClick = { onPlayVideo(item.uriString, item.title, item.extension, false) }
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderCard(folder: VideoFolder, onClick: () -> Unit) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = VortexSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VortexViolet.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = VortexViolet, modifier = Modifier.size(28.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(folder.name, color = VortexTextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${folder.videoCount} videos • ${formatFileSize(folder.totalSizeBytes)}",
                    color = VortexTextSecondary,
                    fontSize = 12.sp
                )
            }
        }
    }
}

@Composable
private fun VideoItemCard(
    item: VideoItem,
    history: WatchHistoryEntry?,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    var thumbnail by remember(item.uriString) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(item.uriString) {
        thumbnail = VideoThumbnailLoader.loadThumbnail(context, item.uriString, item.filePath)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        color = VortexSurface,
        border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Thumbnail + Extension Badge + Duration
            Box(
                modifier = Modifier
                    .width(124.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(VortexSurfaceElevated, VortexSurfaceHighlight)
                        )
                    )
            ) {
                if (thumbnail != null) {
                    Image(
                        bitmap = thumbnail!!.asImageBitmap(),
                        contentDescription = item.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.PlayCircleFilled,
                        contentDescription = null,
                        tint = VortexCyan.copy(alpha = 0.65f),
                        modifier = Modifier.align(Alignment.Center).size(32.dp)
                    )
                }

                // Extension Pill top-left
                Surface(
                    modifier = Modifier.align(Alignment.TopStart).padding(5.dp),
                    shape = RoundedCornerShape(5.dp),
                    color = VortexObsidian.copy(alpha = 0.85f)
                ) {
                    Text(
                        text = item.extension.uppercase(Locale.US),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                        color = VortexCyan,
                        fontFamily = FontFamily.Monospace,
                        fontWeight = FontWeight.Bold,
                        fontSize = 9.sp
                    )
                }

                // Duration Pill bottom-right
                if (item.durationMs > 0L) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(5.dp),
                        shape = RoundedCornerShape(5.dp),
                        color = Color.Black.copy(alpha = 0.8f)
                    ) {
                        Text(
                            text = formatTimeSec(item.durationMs / 1000.0),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            color = Color.White,
                            fontFamily = FontFamily.Monospace,
                            fontSize = 10.sp
                        )
                    }
                }

                // Resume Progress Bar
                if (history != null && history.progress > 0.02f) {
                    LinearProgressIndicator(
                        progress = { history.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.dp)
                            .align(Alignment.BottomCenter),
                        color = VortexCyan,
                        trackColor = Color.White.copy(alpha = 0.25f)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.title,
                    color = VortexTextPrimary,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 14.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.resolutionLabel.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(5.dp),
                            color = VortexViolet.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = item.resolutionLabel,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                color = VortexViolet,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    Text(
                        text = buildString {
                            append(formatFileSize(item.sizeBytes))
                            if (item.folderName.isNotBlank()) {
                                if (isNotEmpty()) append(" • ")
                                append(item.folderName)
                            }
                        },
                        color = VortexTextSecondary,
                        fontSize = 11.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(
                onClick = {
                    ShareHelper.shareMedia(
                        context = context,
                        uriString = item.uriString,
                        title = item.title,
                        isStream = false
                    )
                }
            ) {
                Icon(
                    imageVector = Icons.Rounded.Share,
                    contentDescription = "Share video",
                    tint = VortexCyan,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}

@Composable
private fun StreamsTabContent(
    streams: List<SavedStream>,
    onPlayStream: (name: String, url: String) -> Unit,
    onSaveStream: (name: String, url: String) -> Unit,
    onDeleteStream: (id: String) -> Unit
) {
    var streamUrl by remember { mutableStateOf("") }
    var streamName by remember { mutableStateOf("") }
    val context = LocalContext.current

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = VortexSurface),
                border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline),
                shape = RoundedCornerShape(18.dp)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Network Stream & IPTV Player", color = VortexTextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(
                        text = "Supports HLS (.m3u8), DASH (.mpd), RTSP, RTMP, HTTP/HTTPS, UDP, RTP, SMB & FTP streams.",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("https://...m3u8  or  rtsp://...", fontSize = 13.sp, color = VortexTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    OutlinedTextField(
                        value = streamName,
                        onValueChange = { streamName = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Optional stream label (e.g. Cinema 4K)", fontSize = 13.sp, color = VortexTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = streamUrl.trim().isNotEmpty(),
                            onClick = {
                                val u = streamUrl.trim()
                                val n = streamName.trim().ifBlank { "Network Stream" }
                                onSaveStream(n, u)
                                onPlayStream(n, u)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Play Stream", fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            enabled = streamUrl.trim().isNotEmpty(),
                            onClick = {
                                onSaveStream(streamName, streamUrl)
                                streamUrl = ""
                                streamName = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Save")
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Saved & Demo Streams",
                color = VortexTextSecondary,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        items(streams, key = { it.id }) { stream ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable { onPlayStream(stream.name, stream.url) },
                color = VortexSurface,
                border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = VortexCyan.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = stream.protocol,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            color = VortexCyan,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stream.name, color = VortexTextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stream.url, color = VortexTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        ShareHelper.shareMedia(context, stream.url, stream.name, isStream = true)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share stream", tint = VortexCyan, modifier = Modifier.size(19.dp))
                    }
                    IconButton(onClick = { onDeleteStream(stream.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = VortexTextMuted)
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    history: List<WatchHistoryEntry>,
    onResume: (WatchHistoryEntry) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit
) {
    if (history.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(52.dp))
                Text("No watch history yet", color = VortexTextPrimary, fontWeight = FontWeight.SemiBold)
                Text("Your playback positions are saved automatically so you can resume anytime.", color = VortexTextSecondary, fontSize = 12.sp)
            }
        }
        return
    }

    val context = LocalContext.current
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Continue Watching (${history.size})", color = VortexTextPrimary, fontWeight = FontWeight.Bold)
            OutlinedButton(onClick = onClearAll) {
                Text("Clear All", color = VortexRed, fontSize = 12.sp)
            }
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(history, key = { it.uriString }) { entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onResume(entry) },
                    color = VortexSurface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, color = VortexTextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${entry.extension.uppercase(Locale.US)} • Resume at ${formatTimeSec(entry.positionSec)} / ${formatTimeSec(entry.durationSec)}",
                                    color = VortexCyan,
                                    fontFamily = FontFamily.Monospace,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = {
                                ShareHelper.shareMedia(context, entry.uriString, entry.title, entry.isStream)
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Share", tint = VortexCyan, modifier = Modifier.size(19.dp))
                            }
                            IconButton(onClick = { onRemove(entry.uriString) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Remove", tint = VortexTextMuted)
                            }
                        }
                        LinearProgressIndicator(
                            progress = { entry.progress },
                            modifier = Modifier.fillMaxWidth().height(4.dp).clip(RoundedCornerShape(4.dp)),
                            color = VortexCyan,
                            trackColor = VortexSurfaceHighlight
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProSettingsTabContent(
    settings: AppSettings,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text("Vortex Engine Preferences", color = VortexTextPrimary, fontWeight = FontWeight.Bold, fontSize = 17.sp)

        // Default Decoder
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VortexSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Default Video Decoder", color = VortexTextPrimary, fontWeight = FontWeight.SemiBold)
                DecoderMode.entries.forEach { mode ->
                    val selected = settings.defaultDecoder == mode
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (selected) VortexCyan.copy(alpha = 0.16f) else VortexSurfaceElevated)
                            .border(1.dp, if (selected) VortexCyan else Color.Transparent, RoundedCornerShape(12.dp))
                            .clickable { onUpdate { it.copy(defaultDecoder = mode) } }
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(mode.label, color = if (selected) VortexCyan else VortexTextPrimary, fontWeight = FontWeight.Bold)
                            Text(mode.description, color = VortexTextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Playback Toggles
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VortexSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Auto-Resume Playback",
                    subtitle = "Continue from exact last watched timestamp",
                    checked = settings.autoResume,
                    onCheckedChange = { v -> onUpdate { it.copy(autoResume = v) } }
                )
                HorizontalDivider(color = VortexOutline)
                SettingSwitchRow(
                    title = "Auto Picture-in-Picture (PiP)",
                    subtitle = "Automatically shrink video into floating window on Home press",
                    checked = settings.autoEnterPip,
                    onCheckedChange = { v -> onUpdate { it.copy(autoEnterPip = v) } }
                )
                HorizontalDivider(color = VortexOutline)
                SettingSwitchRow(
                    title = "Background Audio Mode by Default",
                    subtitle = "Keep audio running when screen turns off",
                    checked = settings.defaultBackgroundAudio,
                    onCheckedChange = { v -> onUpdate { it.copy(defaultBackgroundAudio = v) } }
                )
                HorizontalDivider(color = VortexOutline)
                SettingSwitchRow(
                    title = "GPU Debanding by Default",
                    subtitle = "Smooths 8-bit gradient banding automatically",
                    checked = settings.hardwareDeband,
                    onCheckedChange = { v -> onUpdate { it.copy(hardwareDeband = v) } }
                )
                HorizontalDivider(color = VortexOutline)

                Text(
                    text = "Double-Tap Seek Step: ${settings.doubleTapSeekSec} seconds",
                    color = VortexTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                        FilterChip(
                            selected = settings.doubleTapSeekSec == sec,
                            onClick = { onUpdate { it.copy(doubleTapSeekSec = sec) } },
                            label = { Text("${sec}s") },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VortexCyan.copy(alpha = 0.2f),
                                selectedLabelColor = VortexCyan
                            )
                        )
                    }
                }

                Text(
                    text = "Default Subtitle Scale: ${(settings.defaultSubScale * 100).roundToInt()}%",
                    color = VortexTextPrimary,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium
                )
                Slider(
                    value = settings.defaultSubScale,
                    onValueChange = { v -> onUpdate { it.copy(defaultSubScale = v) } },
                    valueRange = 0.6f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = VortexCyan, activeTrackColor = VortexCyan)
                )
            }
        }

        // Supported Formats Showcase
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = VortexSurface,
            border = androidx.compose.foundation.BorderStroke(1.dp, VortexCyan.copy(alpha = 0.35f))
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Universal Format Matrix (libmpv + FFmpeg)", color = VortexCyan, fontWeight = FontWeight.Bold)
                Text("Video Containers (${SupportedFormats.VIDEO_EXTENSIONS.size}+)", color = VortexTextSecondary, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SupportedFormats.VIDEO_EXTENSIONS.sorted().forEach { ext ->
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = VortexSurfaceElevated
                        ) {
                            Text(
                                text = ".${ext.uppercase(Locale.US)}",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                color = VortexTextPrimary,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
                Text("Subtitles & Streaming Protocols", color = VortexTextSecondary, fontSize = 12.sp)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    SupportedFormats.SUBTITLE_EXTENSIONS.sorted().forEach { ext ->
                        Surface(shape = RoundedCornerShape(6.dp), color = VortexViolet.copy(alpha = 0.2f)) {
                            Text(
                                text = ".${ext.uppercase(Locale.US)}",
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                color = VortexViolet,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                    SupportedFormats.STREAM_PROTOCOLS.forEach { proto ->
                        Surface(shape = RoundedCornerShape(6.dp), color = VortexEmerald.copy(alpha = 0.16f)) {
                            Text(
                                text = proto,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                color = VortexEmerald,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingSwitchRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
            Text(title, color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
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
