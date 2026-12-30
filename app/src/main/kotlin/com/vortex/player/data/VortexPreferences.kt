package com.vortex.player.data

import android.content.Context
import android.content.SharedPreferences
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.security.MessageDigest
import java.util.UUID

class VortexPreferences(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("vortex_player_prefs", Context.MODE_PRIVATE)

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private val _history = MutableStateFlow(loadHistory())
    val history: StateFlow<List<WatchHistoryEntry>> = _history.asStateFlow()

    private val _streams = MutableStateFlow(loadStreams())
    val streams: StateFlow<List<SavedStream>> = _streams.asStateFlow()

    private val _settings = MutableStateFlow(loadSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    private val _userProfile = MutableStateFlow(loadUserProfile())
    val userProfile: StateFlow<UserProfile> = _userProfile.asStateFlow()

    private fun loadHistory(): List<WatchHistoryEntry> {
        val raw = prefs.getString(KEY_HISTORY, null) ?: return emptyList()
        return runCatching { json.decodeFromString<List<WatchHistoryEntry>>(raw) }
            .getOrDefault(emptyList())
            .sortedByDescending { it.timestampMs }
    }

    private fun loadStreams(): List<SavedStream> {
        val raw = prefs.getString(KEY_STREAMS, null)
        if (raw == null) {
            val defaults = defaultDemoStreams()
            prefs.edit().putString(KEY_STREAMS, json.encodeToString(defaults)).apply()
            return defaults
        }
        return runCatching { json.decodeFromString<List<SavedStream>>(raw) }
            .getOrDefault(defaultDemoStreams())
    }

    private fun loadSettings(): AppSettings {
        val raw = prefs.getString(KEY_SETTINGS, null) ?: return AppSettings()
        return runCatching { json.decodeFromString<AppSettings>(raw) }.getOrDefault(AppSettings())
    }

    private fun loadUserProfile(): UserProfile {
        val raw = prefs.getString(KEY_USER_PROFILE, null) ?: return UserProfile()
        return runCatching { json.decodeFromString<UserProfile>(raw) }.getOrDefault(UserProfile())
    }

    fun saveUserProfile(profile: UserProfile) {
        val current = _userProfile.value
        val stamped = profile.copy(
            displayName = profile.displayName.trim(),
            email = profile.email.trim().lowercase(),
            location = profile.location.trim().ifBlank { current.location },
            latitude = profile.latitude ?: current.latitude,
            longitude = profile.longitude ?: current.longitude,
            isLoggedIn = true,
            updatedAtMs = System.currentTimeMillis()
        )
        _userProfile.value = stamped
        prefs.edit().putString(KEY_USER_PROFILE, json.encodeToString(stamped)).apply()
    }

    fun updateDetectedLocation(locationLabel: String, latitude: Double, longitude: Double) {
        val current = _userProfile.value
        val updated = current.copy(
            location = locationLabel.trim(),
            latitude = latitude,
            longitude = longitude,
            updatedAtMs = System.currentTimeMillis()
        )
        _userProfile.value = updated
        prefs.edit().putString(KEY_USER_PROFILE, json.encodeToString(updated)).apply()
    }

    fun signOutProfile() {
        val cleared = _userProfile.value.copy(isLoggedIn = false)
        _userProfile.value = cleared
        prefs.edit().putString(KEY_USER_PROFILE, json.encodeToString(cleared)).apply()
    }

    fun updateWatchProgress(
        uriString: String,
        title: String,
        extension: String,
        positionSec: Double,
        durationSec: Double,
        isStream: Boolean
    ) {
        if (uriString.isBlank()) return
        val current = _history.value.toMutableList()
        current.removeAll { it.uriString == uriString }
        val entry = WatchHistoryEntry(
            uriString = uriString,
            title = title.ifBlank { "Untitled Video" },
            extension = extension.ifBlank { "vid" },
            positionSec = positionSec.coerceAtLeast(0.0),
            durationSec = durationSec.coerceAtLeast(0.0),
            timestampMs = System.currentTimeMillis(),
            isStream = isStream
        )
        current.add(0, entry)
        val trimmed = current.take(80)
        _history.value = trimmed
        prefs.edit().putString(KEY_HISTORY, json.encodeToString(trimmed)).apply()
    }

    fun getResumePositionSec(uriString: String): Double {
        if (!_settings.value.autoResume) return 0.0
        val item = _history.value.firstOrNull { it.uriString == uriString } ?: return 0.0
        if (item.durationSec > 10.0 && item.positionSec >= item.durationSec - 5.0) {
            return 0.0
        }
        return item.positionSec
    }

    fun removeHistoryEntry(uriString: String) {
        val updated = _history.value.filterNot { it.uriString == uriString }
        _history.value = updated
        prefs.edit().putString(KEY_HISTORY, json.encodeToString(updated)).apply()
    }

    fun clearHistory() {
        _history.value = emptyList()
        prefs.edit().remove(KEY_HISTORY).apply()
    }

    fun addStream(name: String, url: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isBlank()) return
        val stream = SavedStream(
            id = UUID.randomUUID().toString(),
            name = name.trim().ifBlank { trimmedUrl.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" } },
            url = trimmedUrl,
            protocol = SupportedFormats.detectProtocol(trimmedUrl),
            addedAtMs = System.currentTimeMillis()
        )
        val updated = listOf(stream) + _streams.value.filterNot { it.url == trimmedUrl }
        saveStreams(updated)
    }

    fun deleteStream(id: String) {
        saveStreams(_streams.value.filterNot { it.id == id })
    }

    private fun saveStreams(list: List<SavedStream>) {
        _streams.value = list
        prefs.edit().putString(KEY_STREAMS, json.encodeToString(list)).apply()
    }

    fun updateSettings(transform: (AppSettings) -> AppSettings) {
        val updated = transform(_settings.value)
        _settings.value = updated
        prefs.edit().putString(KEY_SETTINGS, json.encodeToString(updated)).apply()
    }

    private fun defaultDemoStreams(): List<SavedStream> {
        val now = System.currentTimeMillis()
        return listOf(
            SavedStream(
                id = "demo-bbb-hls",
                name = "Big Buck Bunny (Adaptive HLS 1080p)",
                url = "https://test-streams.mux.dev/x36xhzz/x36xhzz.m3u8",
                protocol = "HLS",
                addedAtMs = now
            ),
            SavedStream(
                id = "demo-tears-hls",
                name = "Tears of Steel (4K Cinema HLS)",
                url = "https://demo.unified-streaming.com/k8s/features/stable/video/tears-of-steel/tears-of-steel.ism/.m3u8",
                protocol = "HLS",
                addedAtMs = now - 1000
            ),
            SavedStream(
                id = "demo-sintel-mp4",
                name = "Sintel Open Movie (Direct MP4)",
                url = "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/Sintel.mp4",
                protocol = "HTTPS",
                addedAtMs = now - 2000
            )
        )
    }

    companion object {
        private const val KEY_HISTORY = "watch_history_v1"
        private const val KEY_STREAMS = "saved_streams_v1"
        private const val KEY_SETTINGS = "app_settings_v1"
        private const val KEY_USER_PROFILE = "user_profile_v1"

        fun hashPassword(raw: String): String {
            val digest = MessageDigest.getInstance("SHA-256").digest(raw.toByteArray(Charsets.UTF_8))
            return digest.joinToString("") { "%02x".format(it) }
        }
    }
}
