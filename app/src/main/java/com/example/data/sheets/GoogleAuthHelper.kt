package com.example.data.sheets

import android.app.Activity
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

sealed class GoogleAuthOutcome {
    data class Authorized(val accessToken: String, val accountHint: String? = null) : GoogleAuthOutcome()
    data class NeedsResolution(val intentSender: android.content.IntentSender) : GoogleAuthOutcome()
    data class Error(val message: String) : GoogleAuthOutcome()
}

/**
 * Handles Google Identity Services OAuth 2.0 authorization for Google Sheets & Drive metadata.
 * Requests least-privilege scopes configured via set_up_oauth:
 *   - https://www.googleapis.com/auth/spreadsheets
 *   - https://www.googleapis.com/auth/drive.metadata.readonly
 */
object GoogleAuthHelper {
    val SHEETS_SCOPES = listOf(
        Scope("https://www.googleapis.com/auth/spreadsheets"),
        Scope("https://www.googleapis.com/auth/drive.metadata.readonly"),
    )

    suspend fun requestAuthorization(activity: Activity): GoogleAuthOutcome =
        suspendCancellableCoroutine { cont ->
            val request = AuthorizationRequest.builder()
                .setRequestedScopes(SHEETS_SCOPES)
                .build()

            Identity.getAuthorizationClient(activity)
                .authorize(request)
                .addOnSuccessListener { result ->
                    if (result.hasResolution()) {
                        val pending = result.pendingIntent
                        if (pending != null) {
                            cont.resume(GoogleAuthOutcome.NeedsResolution(pending.intentSender))
                        } else {
                            cont.resume(GoogleAuthOutcome.Error("Google sign-in resolution was unavailable."))
                        }
                    } else {
                        val token = result.accessToken
                        if (!token.isNullOrBlank()) {
                            cont.resume(GoogleAuthOutcome.Authorized(token, result.toGoogleSignInAccount()?.email))
                        } else {
                            cont.resume(GoogleAuthOutcome.Error("No OAuth access token was returned by Google Play Services."))
                        }
                    }
                }
                .addOnFailureListener { exc ->
                    cont.resume(
                        GoogleAuthOutcome.Error(
                            exc.localizedMessage
                                ?: "Google authorization requires an Android OAuth client or a valid OAuth access token.",
                        ),
                    )
                }
        }

    fun parseAuthorizationResult(activity: Activity, data: Intent?): GoogleAuthOutcome {
        return runCatching {
            val result: AuthorizationResult = Identity.getAuthorizationClient(activity)
                .getAuthorizationResultFromIntent(data)
            val token = result.accessToken
            if (!token.isNullOrBlank()) {
                GoogleAuthOutcome.Authorized(token, result.toGoogleSignInAccount()?.email)
            } else {
                GoogleAuthOutcome.Error("Authorization completed without an access token.")
            }
        }.getOrElse { exc ->
            GoogleAuthOutcome.Error(exc.localizedMessage ?: "Failed to read Google authorization result.")
        }
    }
}
