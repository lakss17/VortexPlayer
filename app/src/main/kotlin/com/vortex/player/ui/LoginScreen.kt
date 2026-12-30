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
import androidx.compose.material.icons.rounded.Key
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
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vortex.player.BuildConfig
import com.vortex.player.data.UserProfile
import com.vortex.player.data.VortexPreferences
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
import com.vortex.player.utils.VortexApiClient
import kotlinx.coroutines.launch

private enum class AuthMode {
    LOGIN,
    REGISTER,
    RESET_PASSWORD
}

@Composable
fun VortexLoginScreen(
    initialProfile: UserProfile,
    onSignedIn: (UserProfile) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var authMode by remember { mutableStateOf(AuthMode.LOGIN) }
    var nameInput by remember { mutableStateOf(initialProfile.displayName) }
    var emailInput by remember { mutableStateOf(initialProfile.email) }
    var passwordInput by remember { mutableStateOf("") }
    var passwordVisible by remember { mutableStateOf(false) }

    // Reset password state
    var resetCodeSent by remember { mutableStateOf(false) }
    var resetCodeInput by remember { mutableStateOf("") }
    var newPasswordInput by remember { mutableStateOf("") }

    var isBusy by remember { mutableStateOf(false) }
    var isSigningInGoogle by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }

    fun completeGoogleSignIn(email: String, displayName: String, idToken: String) {
        scope.launch {
            isSigningInGoogle = true
            val apiRes = VortexApiClient.googleAuth(email = email, displayName = displayName)
            isSigningInGoogle = false
            if (apiRes.welcomeEmailSent) {
                Toast.makeText(context, "Email selamat datang dikirim ke $email", Toast.LENGTH_SHORT).show()
            }
            val remote = apiRes.user
            onSignedIn(
                initialProfile.copy(
                    displayName = remote?.displayName?.ifBlank { displayName } ?: displayName,
                    email = remote?.email?.ifBlank { email } ?: email,
                    authProvider = "google",
                    googleIdToken = idToken,
                    location = remote?.location?.ifBlank { initialProfile.location } ?: initialProfile.location,
                    latitude = remote?.latitude ?: initialProfile.latitude,
                    longitude = remote?.longitude ?: initialProfile.longitude,
                    isLoggedIn = true,
                    updatedAtMs = System.currentTimeMillis()
                )
            )
        }
    }

    val googlePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { activityResult ->
        if (activityResult.resultCode == Activity.RESULT_OK) {
            val parsed = GoogleAuthHelper.extractAccountFromPickerResult(activityResult.data)
            if (parsed != null) {
                completeGoogleSignIn(parsed.email, parsed.displayName, parsed.idToken)
            } else {
                isSigningInGoogle = false
                errorMessage = "Akun Google tidak terbaca. Silakan coba lagi."
            }
        } else {
            isSigningInGoogle = false
        }
    }

    fun launchGoogleSignIn() {
        scope.launch {
            isSigningInGoogle = true
            errorMessage = null
            successMessage = null
            when (val outcome = GoogleAuthHelper.signInWithCredentialManager(context)) {
                is GoogleSignInOutcome.Success -> {
                    completeGoogleSignIn(
                        outcome.result.email,
                        outcome.result.displayName,
                        outcome.result.idToken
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

    fun submitEmailAuth() {
        val trimmedEmail = emailInput.trim().lowercase()
        val validEmail = trimmedEmail.contains("@") &&
            trimmedEmail.substringAfter("@").contains(".") &&
            trimmedEmail.length >= 6
        if (!validEmail) {
            errorMessage = "Masukkan alamat email yang valid."
            return
        }
        if (passwordInput.length < 6) {
            errorMessage = "Kata sandi minimal 6 karakter."
            return
        }

        scope.launch {
            isBusy = true
            errorMessage = null
            successMessage = null

            val resolvedName = nameInput.trim().ifBlank { GoogleAuthHelper.deriveNameFromEmail(trimmedEmail) }
            val result = if (authMode == AuthMode.REGISTER) {
                VortexApiClient.register(trimmedEmail, passwordInput, resolvedName)
            } else {
                VortexApiClient.login(trimmedEmail, passwordInput)
            }
            isBusy = false

            if (result.success) {
                if (result.welcomeEmailSent) {
                    Toast.makeText(context, "Email selamat datang dikirim ke $trimmedEmail", Toast.LENGTH_SHORT).show()
                }
                val remote = result.user
                onSignedIn(
                    initialProfile.copy(
                        displayName = remote?.displayName?.ifBlank { resolvedName } ?: resolvedName,
                        email = remote?.email?.ifBlank { trimmedEmail } ?: trimmedEmail,
                        authProvider = "email",
                        passwordHash = VortexPreferences.hashPassword(passwordInput),
                        location = remote?.location?.ifBlank { initialProfile.location } ?: initialProfile.location,
                        latitude = remote?.latitude ?: initialProfile.latitude,
                        longitude = remote?.longitude ?: initialProfile.longitude,
                        isLoggedIn = true,
                        updatedAtMs = System.currentTimeMillis()
                    )
                )
            } else {
                errorMessage = result.errorMessage ?: "Gagal memproses akun."
            }
        }
    }

    fun requestResetCode() {
        val trimmedEmail = emailInput.trim().lowercase()
        val validEmail = trimmedEmail.contains("@") && trimmedEmail.substringAfter("@").contains(".")
        if (!validEmail) {
            errorMessage = "Masukkan alamat email akun Anda."
            return
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            successMessage = null
            val res = VortexApiClient.forgotPassword(trimmedEmail)
            isBusy = false
            if (res.success) {
                resetCodeSent = true
                successMessage = res.message ?: "Kode reset 6 digit telah dikirim ke email Anda."
            } else {
                errorMessage = res.errorMessage ?: "Gagal mengirim kode reset."
            }
        }
    }

    fun confirmResetPassword() {
        val trimmedEmail = emailInput.trim().lowercase()
        val trimmedCode = resetCodeInput.trim()
        if (trimmedCode.length != 6 || !trimmedCode.all { it.isDigit() }) {
            errorMessage = "Masukkan kode verifikasi 6 digit dari email Anda."
            return
        }
        if (newPasswordInput.length < 6) {
            errorMessage = "Kata sandi baru minimal 6 karakter."
            return
        }
        scope.launch {
            isBusy = true
            errorMessage = null
            successMessage = null
            val res = VortexApiClient.resetPassword(trimmedEmail, trimmedCode, newPasswordInput)
            isBusy = false
            if (res.success) {
                passwordInput = ""
                resetCodeInput = ""
                newPasswordInput = ""
                resetCodeSent = false
                authMode = AuthMode.LOGIN
                successMessage = res.message ?: "Kata sandi berhasil diperbarui. Silakan masuk."
            } else {
                errorMessage = res.errorMessage ?: "Gagal mengatur ulang kata sandi."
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
            .padding(horizontal = 24.dp, vertical = 30.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Spacer(Modifier.height(6.dp))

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
                text = when (authMode) {
                    AuthMode.LOGIN -> "Masuk ke Vortex"
                    AuthMode.REGISTER -> "Buat akun Vortex"
                    AuthMode.RESET_PASSWORD -> "Reset kata sandi"
                },
                color = VortexTextPrimary,
                fontSize = 22.sp,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = when (authMode) {
                    AuthMode.LOGIN -> "Gunakan akun Google atau email untuk mulai memutar video."
                    AuthMode.REGISTER -> "Daftar dengan email untuk menerima konfirmasi akun Anda."
                    AuthMode.RESET_PASSWORD -> "Kami akan mengirim kode verifikasi 6 digit ke email Anda."
                },
                color = VortexTextSecondary,
                fontSize = 13.sp,
                lineHeight = 19.sp
            )
        }

        if (authMode != AuthMode.RESET_PASSWORD) {
            // 1-tap Google Sign-In button
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(enabled = !isSigningInGoogle && !isBusy) { launchGoogleSignIn() },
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

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
                Text(text = "atau dengan email", color = VortexTextMuted, fontSize = 11.sp)
                HorizontalDivider(modifier = Modifier.weight(1f), thickness = 0.5.dp, color = VortexOutline)
            }
        }

        // Main Auth / Reset Card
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
                if (authMode == AuthMode.REGISTER) {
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

                if (authMode != AuthMode.RESET_PASSWORD) {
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

                    if (authMode == AuthMode.LOGIN) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Text(
                                text = "Lupa kata sandi?",
                                color = VortexCyan,
                                fontSize = 12.sp,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable {
                                        authMode = AuthMode.RESET_PASSWORD
                                        resetCodeSent = false
                                        errorMessage = null
                                        successMessage = null
                                    }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                } else if (resetCodeSent) {
                    OutlinedTextField(
                        value = resetCodeInput,
                        onValueChange = { raw ->
                            resetCodeInput = raw.filter { it.isDigit() }.take(6)
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Kode 6 digit dari email", color = VortexTextMuted, fontSize = 14.sp) },
                        leadingIcon = {
                            Icon(Icons.Rounded.Key, contentDescription = null, tint = VortexTextMuted, modifier = Modifier.size(18.dp))
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        colors = fieldColors
                    )

                    OutlinedTextField(
                        value = newPasswordInput,
                        onValueChange = {
                            newPasswordInput = it
                            errorMessage = null
                        },
                        modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Kata sandi baru (min. 6 karakter)", color = VortexTextMuted, fontSize = 14.sp) },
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
                }

                successMessage?.let { msg ->
                    Text(text = msg, color = VortexEmerald, fontSize = 12.sp, lineHeight = 17.sp)
                }
                errorMessage?.let { err ->
                    Text(text = err, color = VortexRed, fontSize = 12.sp, lineHeight = 17.sp)
                }

                Button(
                    onClick = {
                        when (authMode) {
                            AuthMode.LOGIN, AuthMode.REGISTER -> submitEmailAuth()
                            AuthMode.RESET_PASSWORD -> {
                                if (!resetCodeSent) requestResetCode() else confirmResetPassword()
                            }
                        }
                    },
                    enabled = !isBusy && !isSigningInGoogle,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VortexCyan,
                        contentColor = VortexObsidian
                    )
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = VortexObsidian
                        )
                    } else {
                        Text(
                            text = when (authMode) {
                                AuthMode.LOGIN -> "Masuk"
                                AuthMode.REGISTER -> "Daftar"
                                AuthMode.RESET_PASSWORD -> if (resetCodeSent) "Simpan Kata Sandi Baru" else "Kirim Kode Reset"
                            },
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }

                if (authMode == AuthMode.RESET_PASSWORD) {
                    if (resetCodeSent) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Kirim ulang kode",
                                color = VortexCyan,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable(enabled = !isBusy) { requestResetCode() }
                            )
                            Text(
                                text = "Kembali ke Masuk",
                                color = VortexTextSecondary,
                                fontSize = 12.sp,
                                modifier = Modifier.clickable {
                                    authMode = AuthMode.LOGIN
                                    resetCodeSent = false
                                    errorMessage = null
                                    successMessage = null
                                }
                            )
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                authMode = AuthMode.LOGIN
                                errorMessage = null
                                successMessage = null
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(44.dp),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(0.6.dp, VortexOutline)
                        ) {
                            Text("Kembali ke Masuk", color = VortexTextSecondary, fontSize = 13.sp)
                        }
                    }
                }
            }
        }

        // Toggle Login / Register
        if (authMode != AuthMode.RESET_PASSWORD) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (authMode == AuthMode.REGISTER) "Sudah punya akun? " else "Belum punya akun? ",
                    color = VortexTextSecondary,
                    fontSize = 13.sp
                )
                Text(
                    text = if (authMode == AuthMode.REGISTER) "Masuk" else "Daftar",
                    color = VortexCyan,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable {
                            authMode = if (authMode == AuthMode.REGISTER) AuthMode.LOGIN else AuthMode.REGISTER
                            errorMessage = null
                            successMessage = null
                        }
                        .padding(horizontal = 4.dp, vertical = 2.dp)
                )
            }
        }

        Spacer(Modifier.height(6.dp))

        // Quiet support contact link
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Butuh bantuan? ", color = VortexTextMuted, fontSize = 12.sp)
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
