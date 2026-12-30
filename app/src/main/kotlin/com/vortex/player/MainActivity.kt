package com.vortex.player

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.vortex.player.data.MediaScanner
import com.vortex.player.data.PlaylistEntry
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.VideoFolder
import com.vortex.player.data.VideoItem
import com.vortex.player.data.VortexPreferences
import com.vortex.player.player.PlayerActivity
import com.vortex.player.ui.VortexHomeScreen
import com.vortex.player.ui.VortexLoginScreen
import com.vortex.player.ui.theme.VortexPlayerTheme
import com.vortex.player.utils.LocationHelper
import com.vortex.player.utils.VortexApiClient
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    private lateinit var prefs: VortexPreferences
    private lateinit var scanner: MediaScanner

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        prefs = VortexPreferences(this)
        scanner = MediaScanner(this)

        setContent {
            VortexPlayerTheme {
                val scope = rememberCoroutineScope()
                val userProfile by prefs.userProfile.collectAsState()

                var hasPermission by remember { mutableStateOf(checkMediaPermission()) }
                var hasLocationPermission by remember { mutableStateOf(checkLocationPermission()) }
                var permissionsRequestedOnce by remember { mutableStateOf(false) }
                var videos by remember { mutableStateOf<List<VideoItem>>(emptyList()) }
                var folders by remember { mutableStateOf<List<VideoFolder>>(emptyList()) }
                var isScanning by remember { mutableStateOf(false) }

                fun scanLibrary() {
                    scope.launch {
                        isScanning = true
                        val found = scanner.scanAllVideos()
                        videos = found
                        folders = scanner.groupByFolder(found)
                        isScanning = false
                    }
                }

                fun refreshLocationSilently() {
                    if (!checkLocationPermission()) return
                    scope.launch {
                        val detected = LocationHelper.detectCityLocation(this@MainActivity)
                        if (detected != null) {
                            prefs.updateDetectedLocation(
                                locationLabel = detected.label,
                                latitude = detected.latitude,
                                longitude = detected.longitude
                            )
                            val email = prefs.userProfile.value.email
                            if (email.isNotBlank()) {
                                VortexApiClient.syncLocation(
                                    email = email,
                                    location = detected.label,
                                    latitude = detected.latitude,
                                    longitude = detected.longitude
                                )
                            }
                        }
                    }
                }

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    hasPermission = checkMediaPermission() || results.entries.any {
                        it.key != Manifest.permission.ACCESS_COARSE_LOCATION && it.value
                    }
                    hasLocationPermission = checkLocationPermission()
                    if (hasPermission) scanLibrary()
                    if (hasLocationPermission) refreshLocationSilently()
                }

                val anyFilePicker = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.OpenDocument()
                ) { uri: Uri? ->
                    if (uri != null) {
                        runCatching {
                            contentResolver.takePersistableUriPermission(
                                uri,
                                Intent.FLAG_GRANT_READ_URI_PERMISSION
                            )
                        }
                        val displayName = MediaScanner.resolveDisplayName(this, uri)
                        val ext = SupportedFormats.extractExtension(displayName)
                        val title = displayName.substringBeforeLast('.', displayName)
                        val entry = PlaylistEntry(uri.toString(), title, ext, isStream = false)
                        launchPlayer(listOf(entry), 0)
                    }
                }

                if (!userProfile.isLoggedIn) {
                    VortexLoginScreen(
                        initialProfile = userProfile,
                        onSignedIn = { saved ->
                            prefs.saveUserProfile(saved)
                        }
                    )
                } else {
                    LaunchedEffect(userProfile.isLoggedIn, hasPermission, hasLocationPermission) {
                        if (hasPermission) {
                            scanLibrary()
                        }
                        if (hasLocationPermission && userProfile.location.isBlank()) {
                            refreshLocationSilently()
                        }
                        if (!permissionsRequestedOnce && (!hasPermission || !hasLocationPermission)) {
                            permissionsRequestedOnce = true
                            permissionLauncher.launch(requiredPermissions())
                        }
                    }

                    VortexHomeScreen(
                        videos = videos,
                        folders = folders,
                        isScanning = isScanning,
                        hasStoragePermission = hasPermission,
                        prefs = prefs,
                        onRequestPermission = { permissionLauncher.launch(requiredPermissions()) },
                        onRefreshLibrary = { scanLibrary() },
                        onPickAnyFile = { anyFilePicker.launch(arrayOf("*/*")) },
                        onPlayPlaylist = { playlist, startIndex ->
                            launchPlayer(playlist, startIndex)
                        }
                    )
                }
            }
        }
    }

    private fun launchPlayer(playlist: List<PlaylistEntry>, startIndex: Int) {
        if (playlist.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, playlist.lastIndex)
        startActivity(
            PlayerActivity.createPlaylistIntent(
                context = this,
                playlist = playlist,
                startIndex = safeIndex
            )
        )
    }

    private fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
            else -> arrayOf(
                Manifest.permission.READ_EXTERNAL_STORAGE,
                Manifest.permission.ACCESS_COARSE_LOCATION
            )
        }
    }

    private fun checkMediaPermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_MEDIA_VIDEO) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            ContextCompat.checkSelfPermission(this, Manifest.permission.READ_EXTERNAL_STORAGE) ==
                PackageManager.PERMISSION_GRANTED
        }
    }

    private fun checkLocationPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            this,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
    }
}
