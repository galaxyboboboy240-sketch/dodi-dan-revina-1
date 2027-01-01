package com.example.data.remote

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

private fun friendlyAuthErrorMessage(error: Throwable): String {
    val raw = error.message.orEmpty()
    val lower = raw.lowercase()
    return when {
        error is NoCredentialException ->
            "Tidak ada akun Google aktif di perangkat ini. Pastikan sudah login akun Google di Pengaturan HP lalu coba lagi."
        lower.contains("developer") ||
            lower.contains("10:") ||
            lower.contains("code: 10") ||
            lower.contains("[10]") ||
            lower.contains("sha-1") ||
            lower.contains("signature") ||
            lower.contains("caller") ||
            lower.contains("not allowed") ||
            lower.contains("mismatch") ||
            lower.contains("12500") ||
            lower.contains("reauth") ->
            "Tanda tangan APK (SHA-1) atau konfigurasi Google Sign-In tidak cocok dengan Firebase. Pastikan memakai keystore yang terdaftar di Firebase Console dan perbarui google-services.json."
        lower.contains("network") || lower.contains("timeout") || lower.contains("unreachable") ->
            "Koneksi internet bermasalah saat masuk dengan Google. Periksa koneksi lalu coba lagi."
        lower.contains("invalid_credential") || lower.contains("invalid credential") ->
            "Kredensial Google tidak valid atau belum terhubung ke Firebase. Coba masuk ulang."
        raw.isNotBlank() ->
            "Gagal masuk dengan Google: $raw"
        else ->
            "Gagal masuk dengan Google. Coba beberapa saat lagi."
    }
}

private fun isLikelyConfigCancellation(error: GetCredentialCancellationException): Boolean {
    val lower = error.message.orEmpty().lowercase()
    return lower.contains("developer") ||
        lower.contains("reauth") ||
        lower.contains("10:") ||
        lower.contains("code: 10") ||
        lower.contains("[10]") ||
        lower.contains("16:") ||
        lower.contains("mismatch") ||
        lower.contains("signature") ||
        lower.contains("caller") ||
        lower.contains("not allowed") ||
        lower.contains("cannot find a matching") ||
        lower.contains("credential manager")
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope,
): Job? {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return null
    }
    val activity = context.findActivity() ?: run {
        onUnauthenticated()
        return null
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return null
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: NoCredentialException) {
            Log.i("Auth", "No authorized Google account for silent auto sign-in: ${e.message}")
            onUnauthenticated()
        } catch (e: Exception) {
            Log.w("Auth", "Silent auto sign-in skipped: ${e.message}", e)
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {},
) {
    val activity = context.findActivity() ?: run {
        onAuthError("Tidak dapat membuka Google Sign-In tanpa konteks layar.")
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Konfigurasi Google Sign-In belum lengkap (default_web_client_id).")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Jenis kredensial Google tidak dikenal.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            if (isLikelyConfigCancellation(e)) {
                onAuthError(friendlyAuthErrorMessage(e))
            } else {
                onAuthCancelled()
            }
        } catch (e: NoCredentialException) {
            Log.w("Auth", "No Google credentials available: ${e.message}", e)
            onAuthError(friendlyAuthErrorMessage(e))
        } catch (e: GetCredentialException) {
            Log.e("Auth", "Google Credential Manager failed: ${e.type} - ${e.message}", e)
            onAuthError(friendlyAuthErrorMessage(e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(friendlyAuthErrorMessage(e))
        }
    }
}

fun signOutGoogle(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {},
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}
