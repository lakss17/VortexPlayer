package com.vortex.player.utils

import com.vortex.player.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL

@Serializable
data class RemoteUserDto(
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val authProvider: String = "email",
    val location: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null
)

@Serializable
private data class AuthResponseDto(
    val ok: Boolean = false,
    val error: String? = null,
    val message: String? = null,
    val welcomeEmailSent: Boolean = false,
    val user: RemoteUserDto? = null
)

@Serializable
private data class RegisterPayload(
    val email: String,
    val password: String,
    val displayName: String
)

@Serializable
private data class LoginPayload(
    val email: String,
    val password: String
)

@Serializable
private data class GooglePayload(
    val email: String,
    val displayName: String
)

@Serializable
private data class ForgotPayload(
    val email: String
)

@Serializable
private data class ResetPayload(
    val email: String,
    val code: String,
    val newPassword: String
)

@Serializable
private data class LocationPayload(
    val email: String,
    val location: String,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class ApiAuthResult(
    val success: Boolean,
    val user: RemoteUserDto? = null,
    val welcomeEmailSent: Boolean = false,
    val errorMessage: String? = null,
    val isNetworkError: Boolean = false
)

data class ApiSimpleResult(
    val success: Boolean,
    val message: String? = null,
    val errorMessage: String? = null
)

object VortexApiClient {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    suspend fun register(
        email: String,
        password: String,
        displayName: String
    ): ApiAuthResult = postAuth(
        path = "/api/auth/register",
        bodyJson = json.encodeToString(RegisterPayload(email, password, displayName))
    )

    suspend fun login(
        email: String,
        password: String
    ): ApiAuthResult = postAuth(
        path = "/api/auth/login",
        bodyJson = json.encodeToString(LoginPayload(email, password))
    )

    suspend fun googleAuth(
        email: String,
        displayName: String
    ): ApiAuthResult = postAuth(
        path = "/api/auth/google",
        bodyJson = json.encodeToString(GooglePayload(email, displayName))
    )

    suspend fun forgotPassword(email: String): ApiSimpleResult = postSimple(
        path = "/api/auth/forgot-password",
        bodyJson = json.encodeToString(ForgotPayload(email))
    )

    suspend fun resetPassword(
        email: String,
        code: String,
        newPassword: String
    ): ApiSimpleResult = postSimple(
        path = "/api/auth/reset-password",
        bodyJson = json.encodeToString(ResetPayload(email, code, newPassword))
    )

    suspend fun syncLocation(
        email: String,
        location: String,
        latitude: Double?,
        longitude: Double?
    ): Boolean = withContext(Dispatchers.IO) {
        if (email.isBlank() || location.isBlank()) return@withContext false
        runCatching {
            val res = executePost(
                path = "/api/profile/location",
                bodyJson = json.encodeToString(LocationPayload(email, location, latitude, longitude))
            )
            res.statusCode in 200..299
        }.getOrDefault(false)
    }

    private suspend fun postAuth(path: String, bodyJson: String): ApiAuthResult = withContext(Dispatchers.IO) {
        try {
            val http = executePost(path, bodyJson)
            val parsed = runCatching { json.decodeFromString<AuthResponseDto>(http.body) }.getOrNull()
            if (http.statusCode in 200..299 && parsed?.ok == true) {
                ApiAuthResult(
                    success = true,
                    user = parsed.user,
                    welcomeEmailSent = parsed.welcomeEmailSent
                )
            } else {
                ApiAuthResult(
                    success = false,
                    errorMessage = parsed?.error ?: "Gagal menghubungi server (${http.statusCode})."
                )
            }
        } catch (_: Throwable) {
            ApiAuthResult(
                success = false,
                errorMessage = "Tidak ada koneksi internet. Periksa jaringan Anda.",
                isNetworkError = true
            )
        }
    }

    private suspend fun postSimple(path: String, bodyJson: String): ApiSimpleResult = withContext(Dispatchers.IO) {
        try {
            val http = executePost(path, bodyJson)
            val parsed = runCatching { json.decodeFromString<AuthResponseDto>(http.body) }.getOrNull()
            if (http.statusCode in 200..299 && parsed?.ok == true) {
                ApiSimpleResult(success = true, message = parsed.message)
            } else {
                ApiSimpleResult(
                    success = false,
                    errorMessage = parsed?.error ?: "Permintaan gagal (${http.statusCode})."
                )
            }
        } catch (_: Throwable) {
            ApiSimpleResult(
                success = false,
                errorMessage = "Tidak dapat terhubung ke server. Periksa koneksi internet Anda."
            )
        }
    }

    private data class HttpResult(val statusCode: Int, val body: String)

    private fun executePost(path: String, bodyJson: String): HttpResult {
        val base = BuildConfig.API_BASE_URL.trimEnd('/')
        val conn = (URL("$base$path").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 12_000
            readTimeout = 15_000
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=utf-8")
            setRequestProperty("Accept", "application/json")
        }
        try {
            OutputStreamWriter(conn.outputStream, Charsets.UTF_8).use { writer ->
                writer.write(bodyJson)
            }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else (conn.errorStream ?: conn.inputStream)
            val responseText = if (stream != null) {
                BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
            } else {
                ""
            }
            return HttpResult(code, responseText)
        } finally {
            conn.disconnect()
        }
    }
}
