package com.vortex.player.ui

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.player.BuildConfig
import com.vortex.player.data.UserProfile
import com.vortex.player.data.VortexPreferences
import com.vortex.player.ui.theme.VortexCyan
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
import kotlinx.coroutines.launch

@Composable
fun VortexLoginScreen(
    initialProfile: UserProfile,
    onSignedIn: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var isRegisterMode by remember { mutableStateOf(false) }
    var nameInput by remember { mutableStateOf(initialProfile.displayName) }
    var emailInput by remember { mutableStateOf(initialProfile.email) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    var isSigningInGoogle by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val googlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        isSigningInGoogle = false
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val parsed = GoogleAuthHelper.extractAccountFromPickerResult(activityResult.data)
            if (parsed != null) {
                onSignedIn(
                    initialProfile.copy(
                        displayName = parsed.displayName,
                        email = parsed.email,
                        authProvider = "google",
                        googleIdToken = parsed.idToken,
                        isLoggedIn = true,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            } else {
                errorMessage = "Akun Google tidak terbaca. Silakan coba lagi."
            }
        }
    }

    fun launchGoogleSignIn() {
        scope.launch {
            isSigningInGoogle = true
            errorMessage = null
            when (val outcome = GoogleAuthHelper.signInWithCredentialManager(context)) {
                is GoogleSignInOutcome.Success -> {
                    isSigningInGoogle = false
                    onSignedIn(
                        initialProfile.copy(
                            displayName = outcome.result.displayName,
                            email = outcome.result.email,
                            authProvider = "google",
                            googleIdToken = outcome.result.idToken,
                            isLoggedIn = true,
                            updatedAtMs = System.currentTimeMillis()
                        )
                    )
                }
                is GoogleSignInOutcome.NeedsAccountPickerFallback -> {
                    runCatching {
                        googlePickerLauncher.launch(GoogleAuthHelper.createGoogleAccountPickerIntent())
                    }.onFailure {
                        isSigningInGoogle = false
                        errorMessage = "Layanan akun Google tidak tersedia di perangkat ini."
                    }
                }
                is GoogleSignInOutcome.Cancelled -> {
                    isSigningInGoogle = false
                }
                is GoogleSignInOutcome.Error -> {
                    isSigningInGoogle = false
                    errorMessage = outcome.message
                }
            }
        }
    }

    val fieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = VortexCyan.copy(alpha = 0.7f),
        unfocusedBorderColor = VortexOutline,
        focusedContainerColor = VortexSurfaceElevated.copy(alpha = 0.5f),
        unfocusedContainerColor = VortexSurfaceElevated.copy(alpha = 0.3f),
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
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Spacer(Modifier.height(8.dp))

        // Calm minimalist header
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
                text = if (isRegisterMode) "Buat akun Vortex" else "Masuk ke Vortex",
                color = VortexTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = "Gunakan akun Google atau email untuk mulai memutar video.",
                color = VortexTextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }

        // Primary 1-tap Google Sign-In button (automatically pulls Gmail + display name)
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
                    .padding(horizontal = 16.dp, vertical = 14.dp),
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

        // Clean divider
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
            Text(
                text = "atau dengan email",
                color = VortexTextMuted,
                fontSize = 11.sp
            )
            HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
        }

        // Clean Email Login / Sign-up Form
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = VortexSurface,
            border = BorderStroke(0.5.dp, VortexOutline)
        ) {
            Column(
                modifier = Modifier.padding(18.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                if (isRegisterMode) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = {
                            nameInput = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Nama lengkap", color = VortexTextMuted, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Person, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Words),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors
                    )
                }

                OutlinedTextField(
                    value = emailInput,
                    onValueChange = {
                        emailInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Alamat email", color = VortexTextMuted, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Email, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors
                )

                OutlinedTextField(
                    value = passwordInput,
                    onValueChange = {
                        passwordInput = it
                        errorMessage = null
                    },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Kata sandi", color = VortexTextMuted, fontSize = 14.sp) },
                    leadingIcon = {
                        Icon(Icons.Rounded.Lock, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        IconButton(onClick = { passwordVisible = !passwordVisible }) {
                            Icon(
                                imageVector = if (passwordVisible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = "Tampilkan sandi",
                                tint = VortexTextMuted,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    },
                    singleLine = true,
                    visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                    shape = RoundedCornerShape(12.dp),
                    colors = fieldColors
                )

                errorMessage?.let { err ->
                    Text(
                        text = err,
                        color = VortexRed,
                        fontSize = 12.sp
                    )
                }

                Button(
                    onClick = {
                        val trimmedEmail = emailInput.trim().lowercase()
                        val validEmail = trimmedEmail.contains("@") &&
                            trimmedEmail.substringAfter("@").contains(".") &&
                            trimmedEmail.length >= 6
                        when {
                            !validEmail -> {
                                errorMessage = "Masukkan alamat email yang valid."
                            }
                            passwordInput.length < 6 -> {
                                errorMessage = "Kata sandi minimal 6 karakter."
                            }
                            else -> {
                                val hashed = VortexPreferences.hashPassword(passwordInput)
                                if (!isRegisterMode &&
                                    initialProfile.email.equals(trimmedEmail, ignoreCase = true) &&
                                    initialProfile.passwordHash.isNotBlank() &&
                                    initialProfile.passwordHash != hashed
                                ) {
                                    errorMessage = "Kata sandi tidak cocok dengan akun yang tersimpan."
                                } else {
                                    val resolvedName = nameInput.trim()
                                        .ifBlank { GoogleAuthHelper.deriveNameFromEmail(trimmedEmail) }
                                    onSignedIn(
                                        initialProfile.copy(
                                            displayName = resolvedName,
                                            email = trimmedEmail,
                                            authProvider = "email",
                                            passwordHash = hashed,
                                            isLoggedIn = true,
                                            updatedAtMs = System.currentTimeMillis()
                                        )
                                    )
                                }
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
                        text = if (isRegisterMode) "Daftar" else "Masuk",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
        }

        // Toggle Login / Register
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = if (isRegisterMode) "Sudah punya akun? " else "Belum punya akun? ",
                color = VortexTextSecondary,
                fontSize = 13.sp
            )
            Text(
                text = if (isRegisterMode) "Masuk" else "Daftar",
                color = VortexCyan,
                fontSize = 13.sp,
                fontWeight = FontWeight.Medium,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable {
                        isRegisterMode = !isRegisterMode
                        errorMessage = null
                    }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        Spacer(Modifier.height(8.dp))

        // Quiet support contact link
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Butuh bantuan? ",
                color = VortexTextMuted,
                fontSize = 12.sp
            )
            Text(
                text = BuildConfig.SUPPORT_EMAIL,
                color = VortexTextSecondary,
                fontSize = 12.sp,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { openSupportEmail(context) }
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }
    }
}

fun openSupportEmail(context: Context) {
    val subject = Uri.encode("Bantuan VortexPlayer v${BuildConfig.VERSION_NAME}")
    val body = Uri.encode("\n\n---\nPerangkat: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})\nVersi: ${BuildConfig.VERSION_NAME}")
    val mailtoUri = Uri.parse("mailto:${BuildConfig.SUPPORT_EMAIL}?subject=$subject&body=$body")
    val intent = Intent(Intent.ACTION_SENDTO, mailtoUri)
    runCatching {
        context.startActivity(Intent.createChooser(intent, "Kirim email ke Support"))
    }.onFailure {
        Toast.makeText(context, "Email support: ${BuildConfig.SUPPORT_EMAIL}", Toast.LENGTH_LONG).show()
    }
}
