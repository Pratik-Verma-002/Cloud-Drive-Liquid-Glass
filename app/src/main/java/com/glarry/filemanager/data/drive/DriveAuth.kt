package com.glarry.filemanager.data.drive

import android.accounts.Account
import android.accounts.AccountManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.AuthorizationResult
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.ApiException
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.api.client.http.HttpResponseException
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Thrown when Google needs the user to see a consent / account chooser screen. */
class DriveConsentRequired(val pendingIntent: PendingIntent) : Exception("Google Drive permission needed")

/** Thrown when a silent refresh is impossible and the user must sign in again. */
class DriveReauthRequired(message: String) : Exception(message)

/**
 * Google Identity "Authorization" API (the modern replacement for AccountManager tokens and
 * GoogleAuthUtil). The user signs in with ONE Google dialog that also asks for Drive access.
 * After that first approval Google Play services hands back a fresh access token silently,
 * so GLARRY never stores or manages tokens by hand.
 */
object DriveAuth {
    const val DRIVE_SCOPE = "https://www.googleapis.com/auth/drive"

    private fun buildRequest(email: String?): AuthorizationRequest {
        val builder = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(DRIVE_SCOPE)))
        if (!email.isNullOrBlank()) {
            builder.setAccount(Account(email, "com.google"))
        }
        return builder.build()
    }

    /**
     * Always prompts the user with the system Google account picker (including "Add account")
     * so adding a second Drive account never silently reuses the first signed-in account.
     */
    fun accountChooserIntent(): Intent = AccountManager.newChooseAccountIntent(
        /* selectedAccount = */ null,
        /* allowableAccounts = */ null,
        /* allowableAccountTypes = */ arrayOf("com.google"),
        /* descriptionOverrideText = */ null,
        /* addAccountAuthTokenType = */ null,
        /* addAccountRequiredFeatures = */ null,
        /* addAccountOptions = */ null
    )

    /** [email] = null shows Google's default flow; passing a chosen email authorizes that exact account. */
    suspend fun authorize(context: Context, email: String?): AuthorizationResult =
        Identity.getAuthorizationClient(context).authorize(buildRequest(email)).await()

    fun resultFromIntent(context: Context, data: Intent): AuthorizationResult =
        Identity.getAuthorizationClient(context).getAuthorizationResultFromIntent(data)

    /** Turns any auth / network / API error into something a person can act on. */
    fun friendlyMessage(t: Throwable): String = when (t) {
        is ApiException -> when (t.statusCode) {
            10 -> "Google sign-in isn't set up for this build yet. Add your OAuth client + SHA-1 (see SETUP_DRIVE.md)."
            12501, 16, 12500 -> "Sign-in was cancelled."
            7 -> "No internet connection. Please try again."
            else -> "Google sign-in failed (code ${t.statusCode})."
        }
        is HttpResponseException -> when (t.statusCode) {
            401 -> "Your Google session expired. Tap Reconnect."
            403 -> "Google Drive refused access. Make sure the Drive API is enabled for your project."
            404 -> "That file no longer exists in Drive."
            429 -> "Google is rate-limiting requests. Wait a moment and retry."
            else -> "Drive error ${t.statusCode}."
        }
        is DriveReauthRequired -> t.message ?: "Please reconnect Google Drive."
        is java.net.UnknownHostException, is java.net.SocketTimeoutException ->
            "No internet connection. Please try again."
        else -> t.message ?: "Something went wrong."
    }
}

private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { if (cont.isActive) cont.resume(it) }
    addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
    addOnCanceledListener { cont.cancel() }
}
