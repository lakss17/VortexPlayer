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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import com.vortex.player.data.MediaScanner
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.VideoFolder
import com.vortex.player.data.VideoItem
import com.vortex.player.data.VortexPreferences
import com.vortex.player.player.PlayerActivity
import com.vortex.player.ui.VortexHomeScreen
import com.vortex.player.ui.theme.VortexPlayerTheme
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
                var hasPermission by remember { mutableStateOf(checkMediaPermission()) }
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

                val permissionLauncher = rememberLauncherForActivityResult(
                    contract = ActivityResultContracts.RequestMultiplePermissions()
                ) { results ->
                    hasPermission = results.values.any { it } || checkMediaPermission()
                    if (hasPermission) scanLibrary()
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
                        launchPlayer(uri.toString(), title, ext, isStream = false)
                    }
                }

                LaunchedEffect(hasPermission) {
                    if (hasPermission) {
                        scanLibrary()
                    } else {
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
                    onPlayVideo = { uriString, title, ext, isStream ->
                        launchPlayer(uriString, title, ext, isStream)
                    }
                )
            }
        }
    }

    private fun launchPlayer(uriString: String, title: String, extension: String, isStream: Boolean) {
        startActivity(
            PlayerActivity.createIntent(
                context = this,
                uriString = uriString,
                title = title,
                extension = extension,
                isStream = isStream
            )
        )
    }

    private fun requiredPermissions(): Array<String> {
        return when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_AUDIO,
                Manifest.permission.POST_NOTIFICATIONS
            )
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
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
}
