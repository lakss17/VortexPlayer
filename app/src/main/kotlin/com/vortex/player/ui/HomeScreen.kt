package com.vortex.player.ui

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoLibrary
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.player.BuildConfig
import com.vortex.player.data.AppSettings
import com.vortex.player.data.DecoderMode
import com.vortex.player.data.PlaylistEntry
import com.vortex.player.data.SavedStream
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.UserProfile
import com.vortex.player.data.VideoFolder
import com.vortex.player.data.VideoItem
import com.vortex.player.data.VideoThumbnailLoader
import com.vortex.player.data.VortexPreferences
import com.vortex.player.data.WatchHistoryEntry
import com.vortex.player.data.formatFileSize
import com.vortex.player.data.formatTimeSec
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexOutline
import com.vortex.player.ui.theme.VortexRed
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexSurfaceElevated
import com.vortex.player.ui.theme.VortexSurfaceHighlight
import com.vortex.player.ui.theme.VortexTextMuted
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.utils.ShareHelper
import java.util.Locale
import kotlin.math.roundToInt

private enum class HomeTab(val label: String) {
    LIBRARY("Video"),
    STREAMS("Stream"),
    HISTORY("Riwayat"),
    SETTINGS("Pengaturan")
}

private enum class SortOption(val label: String) {
    DATE_DESC("Terbaru"),
    NAME_ASC("Nama (A–Z)"),
    SIZE_DESC("Ukuran terbesar"),
    DURATION_DESC("Durasi terlama")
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
    onPlayPlaylist: (playlist: List<PlaylistEntry>, startIndex: Int) -> Unit
) {
    var activeTab by remember { mutableStateOf(HomeTab.LIBRARY) }
    val history by prefs.history.collectAsState()
    val streams by prefs.streams.collectAsState()
    val settings by prefs.settings.collectAsState()
    val profile by prefs.userProfile.collectAsState()

    val historyByUri = remember(history) { history.associateBy { it.uriString } }

    Scaffold(
        containerColor = VortexObsidian,
        floatingActionButton = {
            if (activeTab == HomeTab.LIBRARY) {
                ExtendedFloatingActionButton(
                    onClick = onPickAnyFile,
                    containerColor = VortexSurfaceElevated,
                    contentColor = VortexCyan,
                    icon = { Icon(Icons.Rounded.FolderOpen, contentDescription = null, modifier = Modifier.size(20.dp)) },
                    text = { Text("Buka File", fontWeight = FontWeight.Medium, fontSize = 13.sp) }
                )
            }
        },
        bottomBar = {
            Column {
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)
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
                            icon = { Icon(icon, contentDescription = tab.label, modifier = Modifier.size(21.dp)) },
                            label = { Text(tab.label, fontSize = 11.sp, fontWeight = FontWeight.Normal) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = VortexCyan,
                                selectedTextColor = VortexCyan,
                                indicatorColor = VortexCyan.copy(alpha = 0.12f),
                                unselectedIconColor = VortexTextSecondary,
                                unselectedTextColor = VortexTextSecondary
                            )
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            CalmTopHeader(
                videoCount = videos.size,
                activeTab = activeTab,
                profile = profile,
                onRefresh = onRefreshLibrary,
                onOpenSettings = { activeTab = HomeTab.SETTINGS }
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
                    onPlayPlaylist = onPlayPlaylist
                )

                HomeTab.STREAMS -> StreamsTabContent(
                    streams = streams,
                    onPlayStream = { playlist, index -> onPlayPlaylist(playlist, index) },
                    onSaveStream = { name, url -> prefs.addStream(name, url) },
                    onDeleteStream = { id -> prefs.deleteStream(id) }
                )

                HomeTab.HISTORY -> HistoryTabContent(
                    history = history,
                    onResumeAt = { list, index -> onPlayPlaylist(list, index) },
                    onRemove = { uri -> prefs.removeHistoryEntry(uri) },
                    onClearAll = { prefs.clearHistory() }
                )

                HomeTab.SETTINGS -> SettingsTabContent(
                    settings = settings,
                    profile = profile,
                    onUpdate = { transform -> prefs.updateSettings(transform) },
                    onSignOut = { prefs.signOutProfile() }
                )
            }
        }
    }
}

@Composable
private fun CalmTopHeader(
    videoCount: Int,
    activeTab: HomeTab,
    profile: UserProfile,
    onRefresh: () -> Unit,
    onOpenSettings: () -> Unit
) {
    Column {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(VortexObsidian)
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "Vortex",
                    color = VortexTextPrimary,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium
                )
                val subtitle = when (activeTab) {
                    HomeTab.LIBRARY -> if (videoCount > 0) "$videoCount video tersimpan" else "Pemutar video"
                    HomeTab.STREAMS -> "Tautan jaringan & siaran"
                    HomeTab.HISTORY -> "Terakhir ditonton"
                    HomeTab.SETTINGS -> "Preferensi & profil"
                }
                Text(
                    text = subtitle,
                    color = VortexTextSecondary,
                    fontSize = 12.sp
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (activeTab == HomeTab.LIBRARY) {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            Icons.Rounded.Refresh,
                            contentDescription = "Muat ulang",
                            tint = VortexTextSecondary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
                Surface(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .clickable(onClick = onOpenSettings),
                    shape = CircleShape,
                    color = VortexSurfaceElevated,
                    border = BorderStroke(0.5.dp, VortexOutline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        val initial = profile.displayName.trim().firstOrNull()?.uppercaseChar()
                        if (initial != null) {
                            Text(
                                text = initial.toString(),
                                color = VortexCyan,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        } else {
                            Icon(
                                Icons.Rounded.Person,
                                contentDescription = "Profil",
                                tint = VortexTextSecondary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }
        HorizontalDivider(thickness = 0.5.dp, color = VortexOutline.copy(alpha = 0.6f))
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
    onPlayPlaylist: (List<PlaylistEntry>, Int) -> Unit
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

    val currentPlaylist = remember(filteredVideos) {
        filteredVideos.map {
            PlaylistEntry(
                uriString = it.uriString,
                title = it.title,
                extension = it.extension,
                isStream = false
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        if (!hasStoragePermission) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                shape = RoundedCornerShape(14.dp),
                color = VortexSurface,
                border = BorderStroke(0.5.dp, VortexOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Izinkan akses media",
                        color = VortexTextPrimary,
                        fontWeight = FontWeight.Medium,
                        fontSize = 15.sp
                    )
                    Text(
                        text = "Diperlukan untuk menampilkan daftar video di perangkat secara otomatis, atau gunakan tombol Buka File.",
                        color = VortexTextSecondary,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = onRequestPermission,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Text("Izinkan", fontWeight = FontWeight.Medium)
                        }
                        OutlinedButton(
                            onClick = onPickAnyFile,
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.6.dp, VortexOutline)
                        ) {
                            Text("Buka File", color = VortexTextPrimary)
                        }
                    }
                }
            }
        }

        // Search & Sort Row
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier.weight(1f),
                placeholder = { Text("Cari video...", fontSize = 13.sp, color = VortexTextMuted) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = VortexTextSecondary, modifier = Modifier.size(19.dp)) },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Hapus", tint = VortexTextSecondary, modifier = Modifier.size(18.dp))
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = VortexCyan.copy(alpha = 0.6f),
                    unfocusedBorderColor = VortexOutline,
                    focusedContainerColor = VortexSurface,
                    unfocusedContainerColor = VortexSurface
                )
            )

            Box {
                Surface(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { sortMenuExpanded = true },
                    shape = RoundedCornerShape(12.dp),
                    color = VortexSurface,
                    border = BorderStroke(0.5.dp, VortexOutline)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.AutoMirrored.Rounded.Sort, contentDescription = "Urutkan", tint = VortexTextSecondary, modifier = Modifier.size(20.dp))
                    }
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
                                    fontWeight = if (sortOption == opt) FontWeight.Medium else FontWeight.Normal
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

        // Filter Chips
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
                    label = { Text(selectedFolder!!.name, fontWeight = FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexCyan.copy(alpha = 0.14f),
                        selectedLabelColor = VortexCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = true,
                        borderColor = VortexOutline,
                        selectedBorderColor = VortexCyan.copy(alpha = 0.4f)
                    )
                )
            } else {
                FilterChip(
                    selected = !showFolders,
                    onClick = { showFolders = false },
                    label = { Text("Semua (${videos.size})", fontWeight = FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexCyan.copy(alpha = 0.14f),
                        selectedLabelColor = VortexCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = !showFolders,
                        borderColor = VortexOutline,
                        selectedBorderColor = VortexCyan.copy(alpha = 0.4f)
                    )
                )
                FilterChip(
                    selected = showFolders,
                    onClick = { showFolders = true },
                    label = { Text("Folder (${folders.size})", fontWeight = FontWeight.Normal) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = VortexCyan.copy(alpha = 0.14f),
                        selectedLabelColor = VortexCyan
                    ),
                    border = FilterChipDefaults.filterChipBorder(
                        enabled = true,
                        selected = showFolders,
                        borderColor = VortexOutline,
                        selectedBorderColor = VortexCyan.copy(alpha = 0.4f)
                    )
                )
            }
        }

        if (isScanning) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    CircularProgressIndicator(color = VortexCyan, strokeWidth = 2.5.dp, modifier = Modifier.size(32.dp))
                    Text("Memuat daftar video...", color = VortexTextSecondary, fontSize = 13.sp)
                }
            }
        } else if (showFolders && selectedFolder == null) {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(folders, key = { _, f -> f.path }) { _, folder ->
                    FolderCard(folder = folder, onClick = { selectedFolder = folder })
                }
            }
        } else if (filteredVideos.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(Icons.Rounded.Movie, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(44.dp))
                    Text("Belum ada video", color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(
                        text = "Tekan Buka File untuk memilih video dari penyimpanan, atau buka tab Stream.",
                        color = VortexTextSecondary,
                        fontSize = 13.sp
                    )
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 88.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                itemsIndexed(filteredVideos, key = { _, item -> "${item.id}_${item.uriString}" }) { index, item ->
                    VideoItemCard(
                        item = item,
                        history = historyByUri[item.uriString],
                        onClick = { onPlayPlaylist(currentPlaylist, index) }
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = VortexSurface,
        border = BorderStroke(0.5.dp, VortexOutline.copy(alpha = 0.7f))
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(VortexSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Rounded.Folder, contentDescription = null, tint = VortexCyan, modifier = Modifier.size(22.dp))
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(folder.name, color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(
                    text = "${folder.videoCount} video • ${formatFileSize(folder.totalSizeBytes)}",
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
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
        color = VortexSurface,
        border = BorderStroke(0.5.dp, VortexOutline.copy(alpha = 0.65f))
    ) {
        Row(
            modifier = Modifier.padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .width(116.dp)
                    .height(68.dp)
                    .clip(RoundedCornerShape(9.dp))
                    .background(VortexSurfaceElevated)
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
                        imageVector = Icons.Rounded.PlayCircleOutline,
                        contentDescription = null,
                        tint = VortexTextMuted,
                        modifier = Modifier.align(Alignment.Center).size(28.dp)
                    )
                }

                if (item.durationMs > 0L) {
                    Surface(
                        modifier = Modifier.align(Alignment.BottomEnd).padding(4.dp),
                        shape = RoundedCornerShape(4.dp),
                        color = Color.Black.copy(alpha = 0.7f)
                    ) {
                        Text(
                            text = formatTimeSec(item.durationMs / 1000.0),
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                            color = VortexTextPrimary,
                            fontSize = 10.sp
                        )
                    }
                }

                if (history != null && history.progress > 0.02f) {
                    LinearProgressIndicator(
                        progress = { history.progress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                            .align(Alignment.BottomCenter),
                        color = VortexCyan,
                        trackColor = Color.White.copy(alpha = 0.2f)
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
                    fontWeight = FontWeight.Normal,
                    fontSize = 14.sp,
                    lineHeight = 19.sp,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        append(item.extension.uppercase(Locale.US))
                        if (item.resolutionLabel.isNotBlank()) {
                            append(" • ")
                            append(item.resolutionLabel)
                        }
                        val size = formatFileSize(item.sizeBytes)
                        if (size.isNotBlank()) {
                            append(" • ")
                            append(size)
                        }
                    },
                    color = VortexTextSecondary,
                    fontSize = 11.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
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
                    contentDescription = "Bagikan",
                    tint = VortexTextSecondary,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun StreamsTabContent(
    streams: List<SavedStream>,
    onPlayStream: (List<PlaylistEntry>, Int) -> Unit,
    onSaveStream: (name: String, url: String) -> Unit,
    onDeleteStream: (id: String) -> Unit
) {
    var streamUrl by remember { mutableStateOf("") }
    var streamName by remember { mutableStateOf("") }
    val context = LocalContext.current

    val streamPlaylist = remember(streams) {
        streams.map {
            PlaylistEntry(
                uriString = it.url,
                title = it.name,
                extension = it.protocol,
                isStream = true
            )
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = VortexSurface,
                border = BorderStroke(0.5.dp, VortexOutline)
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Putar Tautan Stream", color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(
                        text = "Mendukung HLS (.m3u8), DASH (.mpd), RTSP, RTMP, dan tautan video langsung.",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = streamUrl,
                        onValueChange = { streamUrl = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("https://...m3u8 atau rtsp://...", fontSize = 13.sp, color = VortexTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VortexCyan.copy(alpha = 0.65f),
                            unfocusedBorderColor = VortexOutline
                        )
                    )
                    OutlinedTextField(
                        value = streamName,
                        onValueChange = { streamName = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Nama stream (opsional)", fontSize = 13.sp, color = VortexTextMuted) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = VortexCyan.copy(alpha = 0.65f),
                            unfocusedBorderColor = VortexOutline
                        )
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            modifier = Modifier.weight(1f),
                            enabled = streamUrl.trim().isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            onClick = {
                                val u = streamUrl.trim()
                                val n = streamName.trim().ifBlank { "Stream" }
                                onSaveStream(n, u)
                                val entry = PlaylistEntry(u, n, SupportedFormats.detectProtocol(u), isStream = true)
                                onPlayStream(listOf(entry), 0)
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = VortexCyan, contentColor = VortexObsidian)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Putar", fontWeight = FontWeight.Medium)
                        }
                        OutlinedButton(
                            enabled = streamUrl.trim().isNotEmpty(),
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(0.6.dp, VortexOutline),
                            onClick = {
                                onSaveStream(streamName, streamUrl)
                                streamUrl = ""
                                streamName = ""
                            }
                        ) {
                            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(17.dp), tint = VortexTextPrimary)
                            Spacer(Modifier.width(4.dp))
                            Text("Simpan", color = VortexTextPrimary)
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = "Tersimpan",
                color = VortexTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        itemsIndexed(streams, key = { _, s -> s.id }) { index, stream ->
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onPlayStream(streamPlaylist, index) },
                shape = RoundedCornerShape(12.dp),
                color = VortexSurface,
                border = BorderStroke(0.5.dp, VortexOutline.copy(alpha = 0.7f))
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = VortexSurfaceElevated
                    ) {
                        Text(
                            text = stream.protocol,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                            color = VortexCyan,
                            fontSize = 11.sp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(stream.name, color = VortexTextPrimary, fontWeight = FontWeight.Normal, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(stream.url, color = VortexTextSecondary, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    IconButton(onClick = {
                        ShareHelper.shareMedia(context, stream.url, stream.name, isStream = true)
                    }) {
                        Icon(Icons.Rounded.Share, contentDescription = "Bagikan", tint = VortexTextSecondary, modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = { onDeleteStream(stream.id) }) {
                        Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryTabContent(
    history: List<WatchHistoryEntry>,
    onResumeAt: (List<PlaylistEntry>, Int) -> Unit,
    onRemove: (String) -> Unit,
    onClearAll: () -> Unit
) {
    if (history.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.History, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(44.dp))
                Text("Belum ada riwayat tontonan", color = VortexTextPrimary, fontWeight = FontWeight.Medium)
                Text("Posisi pemutaran tersimpan otomatis agar bisa dilanjutkan kapan saja.", color = VortexTextSecondary, fontSize = 12.sp)
            }
        }
        return
    }

    val context = LocalContext.current
    val historyPlaylist = remember(history) {
        history.map {
            PlaylistEntry(
                uriString = it.uriString,
                title = it.title,
                extension = it.extension,
                isStream = it.isStream
            )
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Lanjutkan Menonton (${history.size})", color = VortexTextSecondary, fontSize = 13.sp)
            Text(
                text = "Hapus semua",
                color = VortexRed,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable(onClick = onClearAll)
                    .padding(horizontal = 6.dp, vertical = 4.dp)
            )
        }

        LazyColumn(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(history, key = { _, e -> e.uriString }) { index, entry ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onResumeAt(historyPlaylist, index) },
                    shape = RoundedCornerShape(12.dp),
                    color = VortexSurface,
                    border = BorderStroke(0.5.dp, VortexOutline.copy(alpha = 0.7f))
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, color = VortexTextPrimary, fontWeight = FontWeight.Normal, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    text = "${entry.extension.uppercase(Locale.US)} • ${formatTimeSec(entry.positionSec)} / ${formatTimeSec(entry.durationSec)}",
                                    color = VortexTextSecondary,
                                    fontSize = 11.sp
                                )
                            }
                            IconButton(onClick = {
                                ShareHelper.shareMedia(context, entry.uriString, entry.title, entry.isStream)
                            }) {
                                Icon(Icons.Rounded.Share, contentDescription = "Bagikan", tint = VortexTextSecondary, modifier = Modifier.size(18.dp))
                            }
                            IconButton(onClick = { onRemove(entry.uriString) }) {
                                Icon(Icons.Rounded.Delete, contentDescription = "Hapus", tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                            }
                        }
                        LinearProgressIndicator(
                            progress = { entry.progress },
                            modifier = Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(3.dp)),
                            color = VortexCyan,
                            trackColor = VortexSurfaceHighlight
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTabContent(
    settings: AppSettings,
    profile: UserProfile,
    onUpdate: ((AppSettings) -> AppSettings) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Account Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Akun", color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                    Text(
                        text = "Keluar",
                        color = VortexRed,
                        fontSize = 13.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(onClick = onSignOut)
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                    )
                }
                if (profile.displayName.isNotBlank()) {
                    Text(profile.displayName, color = VortexTextPrimary, fontSize = 14.sp)
                }
                if (profile.email.isNotBlank()) {
                    val badge = if (profile.authProvider == "google") "Google" else "Email"
                    Text("${profile.email} • $badge", color = VortexTextSecondary, fontSize = 12.sp)
                }
                if (profile.location.isNotBlank()) {
                    Text("Wilayah: ${profile.location}", color = VortexTextMuted, fontSize = 11.sp)
                }
            }
        }

        // Default Decoder
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Decoder Video", color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 15.sp)
                DecoderMode.entries.forEach { mode ->
                    val selected = settings.defaultDecoder == mode
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onUpdate { it.copy(defaultDecoder = mode) } },
                        shape = RoundedCornerShape(10.dp),
                        color = if (selected) VortexCyan.copy(alpha = 0.14f) else VortexSurfaceElevated.copy(alpha = 0.5f),
                        border = BorderStroke(
                            width = if (selected) 0.8.dp else 0.5.dp,
                            color = if (selected) VortexCyan.copy(alpha = 0.55f) else Color.Transparent
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(mode.label, color = if (selected) VortexCyan else VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                            Text(mode.description, color = VortexTextSecondary, fontSize = 11.sp)
                        }
                    }
                }
            }
        }

        // Playback Toggles
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SettingSwitchRow(
                    title = "Lanjutkan otomatis",
                    subtitle = "Mulai dari posisi terakhir yang ditonton",
                    checked = settings.autoResume,
                    onCheckedChange = { v -> onUpdate { it.copy(autoResume = v) } }
                )
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)
                SettingSwitchRow(
                    title = "Picture-in-Picture otomatis",
                    subtitle = "Kecilkan video saat keluar ke layar utama",
                    checked = settings.autoEnterPip,
                    onCheckedChange = { v -> onUpdate { it.copy(autoEnterPip = v) } }
                )
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)
                SettingSwitchRow(
                    title = "Audio latar belakang",
                    subtitle = "Tetap putar suara saat layar dimatikan",
                    checked = settings.defaultBackgroundAudio,
                    onCheckedChange = { v -> onUpdate { it.copy(defaultBackgroundAudio = v) } }
                )
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)
                SettingSwitchRow(
                    title = "Haluskan gradasi warna (Deband)",
                    subtitle = "Mengurangi garis banding pada video terkompresi",
                    checked = settings.hardwareDeband,
                    onCheckedChange = { v -> onUpdate { it.copy(hardwareDeband = v) } }
                )
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)

                Text(
                    text = "Loncatan ketuk ganda: ${settings.doubleTapSeekSec} detik",
                    color = VortexTextPrimary,
                    fontSize = 13.sp
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(5, 10, 15, 30).forEach { sec ->
                        FilterChip(
                            selected = settings.doubleTapSeekSec == sec,
                            onClick = { onUpdate { it.copy(doubleTapSeekSec = sec) } },
                            label = { Text("${sec}s", fontWeight = FontWeight.Normal) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = VortexCyan.copy(alpha = 0.14f),
                                selectedLabelColor = VortexCyan
                            )
                        )
                    }
                }

                Text(
                    text = "Ukuran subtitle bawaan: ${(settings.defaultSubScale * 100).roundToInt()}%",
                    color = VortexTextPrimary,
                    fontSize = 13.sp
                )
                Slider(
                    value = settings.defaultSubScale,
                    onValueChange = { v -> onUpdate { it.copy(defaultSubScale = v) } },
                    valueRange = 0.6f..2.0f,
                    colors = SliderDefaults.colors(thumbColor = VortexCyan, activeTrackColor = VortexCyan)
                )
            }
        }

        // Support & About Card
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Bantuan & Dukungan", color = VortexTextPrimary, fontWeight = FontWeight.Medium, fontSize = 14.sp)
                Text(
                    text = "Ada kendala atau masukan? Hubungi tim kami melalui email support resmi aplikasi.",
                    color = VortexTextSecondary,
                    fontSize = 12.sp,
                    lineHeight = 18.sp
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(VortexSurfaceElevated.copy(alpha = 0.6f))
                        .clickable { openSupportEmail(context) }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(BuildConfig.SUPPORT_EMAIL, color = VortexCyan, fontSize = 13.sp)
                    Text("Kirim email", color = VortexTextSecondary, fontSize = 12.sp)
                }
                HorizontalDivider(thickness = 0.5.dp, color = VortexOutline)
                Text(
                    text = "Vortex v${BuildConfig.VERSION_NAME} • Mendukung ${SupportedFormats.VIDEO_EXTENSIONS.size}+ format video. Geser kiri/kanan di pemutar untuk pindah video.",
                    color = VortexTextMuted,
                    fontSize = 11.sp,
                    lineHeight = 16.sp
                )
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
            Text(title, color = VortexTextPrimary, fontWeight = FontWeight.Normal, fontSize = 14.sp)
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
