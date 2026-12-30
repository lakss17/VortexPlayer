package com.vortex.player

import com.vortex.player.data.EQ_FREQUENCIES
import com.vortex.player.data.EqPreset
import com.vortex.player.data.SupportedFormats
import com.vortex.player.data.UserGender
import com.vortex.player.data.UserProfile
import com.vortex.player.data.VortexPreferences
import com.vortex.player.data.WatchHistoryEntry
import com.vortex.player.data.formatDeltaSec
import com.vortex.player.data.formatFileSize
import com.vortex.player.data.formatTimeSec
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VortexPlayerUnitTest {

    @Test
    fun universalExtensions_containsCommonAndExoticFormats() {
        val mustSupport = listOf(
            "mp4", "mkv", "avi", "flv", "wmv", "mov", "webm",
            "ts", "m2ts", "rmvb", "vob", "3gp", "ogv", "mpg",
            "mpeg", "asf", "divx", "f4v", "mxf", "wtv", "iso", "m3u8", "mpd"
        )
        mustSupport.forEach { ext ->
            assertTrue("Missing extension $ext", ext in SupportedFormats.VIDEO_EXTENSIONS)
        }
    }

    @Test
    fun extractExtension_handlesQueryParamsAndPaths() {
        assertEquals("mkv", SupportedFormats.extractExtension("/storage/emulated/0/Movies/Anime.10bit.MKV"))
        assertEquals("m3u8", SupportedFormats.extractExtension("https://cdn.example.com/live/stream.m3u8?token=123"))
        assertEquals("rmvb", SupportedFormats.extractExtension("classic_movie.rmvb"))
    }

    @Test
    fun detectProtocol_identifiesStreamTypes() {
        assertEquals("HLS", SupportedFormats.detectProtocol("https://example.com/master.m3u8"))
        assertEquals("DASH", SupportedFormats.detectProtocol("https://example.com/manifest.mpd"))
        assertEquals("RTSP", SupportedFormats.detectProtocol("rtsp://192.168.1.50:554/stream"))
        assertEquals("RTMP", SupportedFormats.detectProtocol("rtmp://live.example.com/app/key"))
        assertEquals("SMB", SupportedFormats.detectProtocol("smb://nas/movies/film.mkv"))
    }

    @Test
    fun formatters_renderAccurateStrings() {
        assertEquals("00:00", formatTimeSec(0.0))
        assertEquals("01:05", formatTimeSec(65.0))
        assertEquals("1:01:01", formatTimeSec(3661.0))
        assertEquals("+00:15", formatDeltaSec(15.0))
        assertEquals("-01:30", formatDeltaSec(-90.0))
        assertEquals("1.00 GB", formatFileSize(1024L * 1024L * 1024L))
    }

    @Test
    fun eqPresets_matchTenFrequencyBands() {
        assertEquals(10, EQ_FREQUENCIES.size)
        EqPreset.entries.forEach { preset ->
            assertEquals("Preset ${preset.name} must have 10 bands", 10, preset.bands.size)
        }
    }

    @Test
    fun watchHistoryProgress_isClamped() {
        val entry = WatchHistoryEntry(
            uriString = "content://test/1",
            title = "Test",
            extension = "mkv",
            positionSec = 50.0,
            durationSec = 200.0,
            timestampMs = 1L
        )
        assertEquals(0.25f, entry.progress, 0.001f)
    }

    @Test
    fun userProfile_mapsAgeBracketsAndGoogleEmailAccurately() {
        val young = UserProfile(
            displayName = "A",
            email = "user@gmail.com",
            authProvider = "google",
            gender = UserGender.MALE,
            age = 19,
            location = "Jakarta",
            isLoggedIn = true
        )
        val adult = UserProfile(displayName = "B", gender = UserGender.FEMALE, age = 31, location = "Bandung", isLoggedIn = true)
        val senior = UserProfile(displayName = "C", gender = UserGender.OTHER, age = 60, location = "Surabaya", isLoggedIn = true)
        assertEquals("18_24", young.ageBracket)
        assertEquals("25_34", adult.ageBracket)
        assertEquals("55_plus", senior.ageBracket)
        assertEquals("male", young.gender?.adCode)
        assertEquals("google", young.authProvider)
        assertEquals("user@gmail.com", young.email)
        val hash1 = VortexPreferences.hashPassword("secret123")
        val hash2 = VortexPreferences.hashPassword("secret123")
        assertEquals(64, hash1.length)
        assertEquals(hash1, hash2)
    }
}
