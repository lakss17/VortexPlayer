package com.vortex.player.utils

import android.accounts.AccountManager
import android.content.Context
import android.content.Intent
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.vortex.player.BuildConfig

data class GoogleSignInResult(
    val email: String,
    val displayName: String,
    val idToken: String = ""
)

sealed interface GoogleSignInOutcome {
    data class Success(val result: GoogleSignInResult) : GoogleSignInOutcome
    data object NeedsAccountPickerFallback : GoogleSignInOutcome
    data object Cancelled : GoogleSignInOutcome
    data class Error(val message: String) : GoogleSignInOutcome
}

object GoogleAuthHelper {

    fun hasOAuthWebClientId(): Boolean = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank()

    suspend fun signInWithCredentialManager(context: Context): GoogleSignInOutcome {
        val webClientId = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (webClientId.isBlank()) {
            return GoogleSignInOutcome.NeedsAccountPickerFallback
        }

        return try {
            val credentialManager = CredentialManager.create(context)
            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val response = credentialManager.getCredential(
                request = request,
                context = context
            )
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val email = googleCred.id
                val name = googleCred.displayName?.takeIf { it.isNotBlank() }
                    ?: deriveNameFromEmail(email)
                GoogleSignInOutcome.Success(
                    GoogleSignInResult(
                        email = email,
                        displayName = name,
                        idToken = googleCred.idToken
                    )
                )
            } else {
                GoogleSignInOutcome.NeedsAccountPickerFallback
            }
        } catch (_: GetCredentialCancellationException) {
            GoogleSignInOutcome.Cancelled
        } catch (_: Throwable) {
            // Gracefully fall back to native Android Google account picker
            GoogleSignInOutcome.NeedsAccountPickerFallback
        }
    }

    fun createGoogleAccountPickerIntent(): Intent {
        return AccountManager.newChooseAccountIntent(
            null,
            null,
            arrayOf("com.google"),
            null,
            null,
            null,
            null
        )
    }

    fun extractAccountFromPickerResult(data: Intent?): GoogleSignInResult? {
        val email = data?.getStringExtra(AccountManager.KEY_ACCOUNT_NAME)?.trim()
            ?.takeIf { it.isNotBlank() } ?: return null
        return GoogleSignInResult(
            email = email,
            displayName = deriveNameFromEmail(email),
            idToken = ""
        )
    }

    fun deriveNameFromEmail(email: String): String {
        val local = email.substringBefore('@')
            .replace('.', ' ')
            .replace('_', ' ')
            .replace('-', ' ')
            .trim()
        if (local.isBlank()) return ""
        return local.split(Regex("\\s+"))
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch -> ch.uppercaseChar() }
            }
    }
}
