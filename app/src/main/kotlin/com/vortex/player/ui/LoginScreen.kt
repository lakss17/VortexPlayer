package com.vortex.player.ui

import android.Manifest
import android.app.Activity
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.LocationOn
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.vortex.player.data.UserGender
import com.vortex.player.data.UserProfile
import com.vortex.player.ui.theme.VortexCyan
import com.vortex.player.ui.theme.VortexEmerald
import com.vortex.player.ui.theme.VortexObsidian
import com.vortex.player.ui.theme.VortexOutline
import com.vortex.player.ui.theme.VortexRed
import com.vortex.player.ui.theme.VortexSurface
import com.vortex.player.ui.theme.VortexSurfaceElevated
import com.vortex.player.ui.theme.VortexTextMuted
import com.vortex.player.ui.theme.VortexTextPrimary
import com.vortex.player.ui.theme.VortexTextSecondary
import com.vortex.player.utils.GoogleAuthHelper
import com.vortex.player.utils.GoogleSignInOutcome
import com.vortex.player.utils.LocationHelper
import kotlinx.coroutines.launch

@Composable
fun VortexLoginScreen(
    initialProfile: UserProfile,
    isEditMode: Boolean = false,
    onSubmit: (UserProfile) -> Unit,
    onCancel: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var displayName by remember { mutableStateOf(initialProfile.displayName) }
    var googleEmail by remember { mutableStateOf(initialProfile.email) }
    var authProvider by remember { mutableStateOf(initialProfile.authProvider) }
    var googleIdToken by remember { mutableStateOf(initialProfile.googleIdToken) }
    var selectedGender by remember { mutableStateOf(initialProfile.gender) }
    var ageText by remember { mutableStateOf(initialProfile.age?.toString().orEmpty()) }
    var locationText by remember { mutableStateOf(initialProfile.location) }
    var detectedLat by remember { mutableStateOf(initialProfile.latitude) }
    var detectedLon by remember { mutableStateOf(initialProfile.longitude) }

    var isSigningInGoogle by remember { mutableStateOf(false) }
    var googleStatusHint by remember { mutableStateOf<String?>(null) }
    var isDetectingLocation by remember { mutableStateOf(false) }
    var locationHint by remember { mutableStateOf<String?>(null) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val googlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        isSigningInGoogle = false
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val parsed = GoogleAuthHelper.extractAccountFromPickerResult(activityResult.data)
            if (parsed != null) {
                googleEmail = parsed.email
                authProvider = "google"
                googleIdToken = parsed.idToken
                if (displayName.isBlank()) {
                    displayName = parsed.displayName
                }
                googleStatusHint = null
                validationError = null
            } else {
                googleStatusHint = "Akun Google tidak terbaca. Silakan coba lagi."
            }
        }
    }

    fun launchGoogleSignIn() {
        scope.launch {
            isSigningInGoogle = true
            googleStatusHint = null
            when (val outcome = GoogleAuthHelper.signInWithCredentialManager(context)) {
                is GoogleSignInOutcome.Success -> {
                    isSigningInGoogle = false
                    googleEmail = outcome.result.email
                    authProvider = "google"
                    googleIdToken = outcome.result.idToken
                    if (displayName.isBlank()) {
                        displayName = outcome.result.displayName
                    }
                    validationError = null
                }
                is GoogleSignInOutcome.NeedsAccountPickerFallback -> {
                    runCatching {
                        googlePickerLauncher.launch(GoogleAuthHelper.createGoogleAccountPickerIntent())
                    }.onFailure {
                        isSigningInGoogle = false
                        googleStatusHint = "Tidak ditemukan layanan akun Google di perangkat ini."
                    }
                }
                is GoogleSignInOutcome.Cancelled -> {
                    isSigningInGoogle = false
                }
                is GoogleSignInOutcome.Error -> {
                    isSigningInGoogle = false
                    googleStatusHint = outcome.message
                }
            }
        }
    }

    fun triggerLocationDetection() {
        scope.launch {
            isDetectingLocation = true
            locationHint = null
            val detected = LocationHelper.detectCityLocation(context)
            isDetectingLocation = false
            if (detected != null) {
                locationText = detected.label
                detectedLat = detected.latitude
                detectedLon = detected.longitude
                locationHint = "Lokasi terdeteksi otomatis"
                validationError = null
            } else {
                locationHint = "Lokasi belum terbaca. Pastikan GPS/jaringan aktif atau ketik nama kota."
            }
        }
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            triggerLocationDetection()
        } else {
            locationHint = "Izin lokasi ditolak. Anda bisa mengisi nama kota secara manual."
        }
    }

    fun requestOrDetectLocation() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            triggerLocationDetection()
        } else {
            locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VortexCyan.copy(alpha = 0.75f),
        unfocusedBorderColor = VortexOutline,
        focusedContainerColor = VortexSurfaceElevated.copy(alpha = 0.55f),
        unfocusedContainerColor = VortexSurfaceElevated.copy(alpha = 0.35f),
        focusedTextColor = VortexTextPrimary,
        unfocusedTextColor = VortexTextPrimary,
        cursorColor = VortexCyan
    )

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(VortexObsidian)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Minimal calm brand header
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(VortexSurfaceElevated),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = VortexCyan,
                    modifier = Modifier.size(24.dp)
                )
            }
            Text(
                text = if (isEditMode) "Profil Pengguna" else "Selamat datang di Vortex",
                color = VortexTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = if (isEditMode) {
                    "Perbarui akun Google, lokasi, jenis kelamin, atau umur Anda."
                } else {
                    "Masuk dengan Google atau lengkapi profil singkat sebelum mulai menonton."
                },
                color = VortexTextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }

        // Google Sign-In Section (calm native button or connected account pill)
        if (googleEmail.isNotBlank() && authProvider == "google") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = VortexSurface,
                border = BorderStroke(0.6.dp, VortexEmerald.copy(alpha = 0.45f))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = VortexEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Terhubung dengan Google",
                            color = VortexTextSecondary,
                            fontSize = 11.sp
                        )
                        Text(
                            text = googleEmail,
                            color = VortexTextPrimary,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = "Ganti",
                        color = VortexCyan,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Medium,
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable(enabled = !isSigningInGoogle) { launchGoogleSignIn() }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    )
                }
            }
        } else {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isSigningInGoogle) { launchGoogleSignIn() },
                shape = RoundedCornerShape(12.dp),
                color = VortexSurface,
                border = BorderStroke(0.8.dp, VortexOutline)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    if (isSigningInGoogle) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VortexCyan
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(VortexSurfaceElevated),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "G",
                                color = VortexTextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = if (isSigningInGoogle) "Menghubungkan akun Google..." else "Lanjutkan dengan Google",
                        color = VortexTextPrimary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        googleStatusHint?.let { hint ->
            Text(
                text = hint,
                color = VortexTextSecondary,
                fontSize = 12.sp
            )
        }

        // Subtle divider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
            Text(
                text = if (googleEmail.isNotBlank()) "lengkapi profil" else "data profil",
                color = VortexTextMuted,
                fontSize = 11.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
        }

        // Main clean form surface
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(15.dp)
            ) {
                // Name
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Nama (opsional)",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Nama panggilan", color = VortexTextMuted, fontSize = 14.sp)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors
                    )
                }

                // Gender selection
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Jenis kelamin",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        UserGender.entries.forEach { gender ->
                            val isSelected = selectedGender == gender
                            Surface(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable {
                                        selectedGender = gender
                                        validationError = null
                                    },
                                shape = RoundedCornerShape(10.dp),
                                color = if (isSelected) VortexCyan.copy(alpha = 0.16f) else VortexSurfaceElevated.copy(alpha = 0.5f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.dp else 0.5.dp,
                                    color = if (isSelected) VortexCyan.copy(alpha = 0.7f) else VortexOutline
                                )
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 11.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = gender.label,
                                        color = if (isSelected) VortexCyan else VortexTextPrimary,
                                        fontSize = 13.sp,
                                        fontWeight = if (isSelected) FontWeight.Medium else FontWeight.Normal
                                    )
                                }
                            }
                        }
                    }
                }

                // Age input
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Umur",
                        color = VortexTextSecondary,
                        fontSize = 12.sp
                    )
                    OutlinedTextField(
                        value = ageText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            ageText = digits
                            validationError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Contoh: 25", color = VortexTextMuted, fontSize = 14.sp)
                        },
                        suffix = {
                            Text("tahun", color = VortexTextMuted, fontSize = 13.sp)
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors
                    )
                }

                // Location input + Auto-detect button
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Lokasi (Kota / Wilayah)",
                            color = VortexTextSecondary,
                            fontSize = 12.sp
                        )
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(enabled = !isDetectingLocation) { requestOrDetectLocation() }
                                .padding(horizontal = 6.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            if (isDetectingLocation) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 1.8.dp,
                                    color = VortexCyan
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.MyLocation,
                                    contentDescription = "Deteksi lokasi",
                                    tint = VortexCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                            Text(
                                text = if (isDetectingLocation) "Mendeteksi..." else "Deteksi otomatis",
                                color = VortexCyan,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }

                    OutlinedTextField(
                        value = locationText,
                        onValueChange = {
                            locationText = it
                            validationError = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = {
                            Text("Contoh: Jakarta, Surabaya, Bandung", color = VortexTextMuted, fontSize = 14.sp)
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.LocationOn,
                                contentDescription = null,
                                tint = VortexTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors
                    )

                    locationHint?.let { hint ->
                        Text(
                            text = hint,
                            color = VortexTextSecondary,
                            fontSize = 11.sp,
                            lineHeight = 15.sp
                        )
                    }
                }

                validationError?.let { err ->
                    Text(
                        text = err,
                        color = VortexRed,
                        fontSize = 12.sp
                    )
                }
            }
        }

        // Actions
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Button(
                onClick = {
                    val parsedAge = ageText.toIntOrNull()
                    when {
                        selectedGender == null -> {
                            validationError = "Pilih jenis kelamin terlebih dahulu."
                        }
                        parsedAge == null || parsedAge !in 13..99 -> {
                            validationError = "Masukkan umur yang valid (13–99 tahun)."
                        }
                        locationText.trim().length < 2 -> {
                            validationError = "Isi lokasi kota Anda atau gunakan Deteksi otomatis."
                        }
                        else -> {
                            onSubmit(
                                UserProfile(
                                    displayName = displayName.trim(),
                                    email = googleEmail.trim(),
                                    authProvider = if (googleEmail.isNotBlank()) "google" else "manual",
                                    googleIdToken = googleIdToken,
                                    gender = selectedGender,
                                    age = parsedAge,
                                    location = locationText.trim(),
                                    latitude = detectedLat,
                                    longitude = detectedLon,
                                    isLoggedIn = true,
                                    updatedAtMs = System.currentTimeMillis()
                                )
                            )
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = VortexCyan,
                    contentColor = VortexObsidian
                )
            ) {
                Text(
                    text = if (isEditMode) "Simpan Profil" else "Masuk",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            if (isEditMode && onCancel != null) {
                OutlinedButton(
                    onClick = onCancel,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(46.dp),
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(0.8.dp, VortexOutline)
                ) {
                    Text(
                        text = "Kembali",
                        color = VortexTextSecondary,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Normal
                    )
                }
            }

            Spacer(Modifier.height(2.dp))
            Text(
                text = "Data lokasi, jenis kelamin, dan umur disimpan di perangkat untuk membantu penyesuaian iklan yang relevan ke depannya.",
                color = VortexTextMuted,
                fontSize = 11.sp,
                lineHeight = 16.sp
            )
        }
    }
}
