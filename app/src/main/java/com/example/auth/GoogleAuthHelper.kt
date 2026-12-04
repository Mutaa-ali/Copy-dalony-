package com.example.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.util.Log
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import com.example.R
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "Auth"

/**
 * Persists whether the user currently has an active login session so that
 * closing or restarting the app keeps them signed in until they explicitly sign out.
 */
object AuthSessionStore {
    private const val PREFS_NAME = "dalony_auth_session_prefs"
    private const val KEY_ACTIVE_LOGIN = "active_login"
    private const val KEY_USER_UID = "last_user_uid"
    private const val KEY_USER_EMAIL = "last_user_email"
    private const val KEY_USER_NAME = "last_user_name"

    fun isLoginActive(context: Context): Boolean {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_ACTIVE_LOGIN, false)
    }

    fun getLastUserEmail(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_EMAIL, "")
            .orEmpty()
    }

    fun getLastUserName(context: Context): String {
        return context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_USER_NAME, "")
            .orEmpty()
    }

    fun saveActiveSession(context: Context, user: FirebaseUser?) {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACTIVE_LOGIN, true)
        if (user != null) {
            editor
                .putString(KEY_USER_UID, user.uid)
                .putString(KEY_USER_EMAIL, user.email.orEmpty())
                .putString(KEY_USER_NAME, user.displayName.orEmpty())
        }
        editor.commit()
    }

    fun setLoginActive(context: Context, active: Boolean) {
        val editor = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_ACTIVE_LOGIN, active)
        if (!active) {
            editor
                .remove(KEY_USER_UID)
                .remove(KEY_USER_EMAIL)
                .remove(KEY_USER_NAME)
        }
        editor.commit()
    }
}

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    Firebase.auth.currentUser?.let { existingUser ->
        AuthSessionStore.saveActiveSession(context, existingUser)
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }

    val activity = context.findActivity()
    val credentialContext = activity ?: context
    val wasLoginActive = AuthSessionStore.isLoginActive(context)

    scope.launch {
        val authorizedSuccess = trySilentGoogleSignIn(
            credentialContext = credentialContext,
            credentialManager = credentialManager,
            clientId = clientId,
            filterByAuthorizedAccounts = true
        )
        if (authorizedSuccess || Firebase.auth.currentUser != null) {
            AuthSessionStore.saveActiveSession(context, Firebase.auth.currentUser)
            onAuthSuccess()
            return@launch
        }

        if (wasLoginActive) {
            val restoredSuccess = trySilentGoogleSignIn(
                credentialContext = credentialContext,
                credentialManager = credentialManager,
                clientId = clientId,
                filterByAuthorizedAccounts = false
            )
            if (restoredSuccess || Firebase.auth.currentUser != null) {
                AuthSessionStore.saveActiveSession(context, Firebase.auth.currentUser)
                onAuthSuccess()
                return@launch
            }

            if (activity != null) {
                val interactiveRestored = tryRestoreWithSignInButtonOption(
                    activity = activity,
                    credentialManager = credentialManager,
                    clientId = clientId
                )
                if (interactiveRestored || Firebase.auth.currentUser != null) {
                    AuthSessionStore.saveActiveSession(context, Firebase.auth.currentUser)
                    onAuthSuccess()
                    return@launch
                }
            }
        }

        onUnauthenticated()
    }
}

private suspend fun trySilentGoogleSignIn(
    credentialContext: Context,
    credentialManager: CredentialManager,
    clientId: String,
    filterByAuthorizedAccounts: Boolean
): Boolean {
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(filterByAuthorizedAccounts)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()

    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()

    return try {
        val cred = credentialManager.getCredential(credentialContext, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            true
        } else {
            false
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.d(TAG, "Silent sign-in (authorizedOnly=$filterByAuthorizedAccounts) did not complete: ${e.message}")
        false
    }
}

private suspend fun tryRestoreWithSignInButtonOption(
    activity: Activity,
    credentialManager: CredentialManager,
    clientId: String
): Boolean {
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    return try {
        val cred = credentialManager.getCredential(activity, request).credential
        if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
            Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
            true
        } else {
            false
        }
    } catch (e: GetCredentialCancellationException) {
        Log.w(TAG, "Google Sign-In session restore cancelled or dismissed: ${e.message}", e)
        false
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Log.d(TAG, "Session restore via Sign-In option did not complete: ${e.message}")
        false
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError(context.getString(R.string.auth_error_missing_client_id))
        return
    }

    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()

    scope.launch {
        try {
            val activity = context.findActivity()
                ?: throw IllegalStateException(context.getString(R.string.auth_error_activity_required))
            val cred = credentialManager.getCredential(activity, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                AuthSessionStore.saveActiveSession(context, Firebase.auth.currentUser)
                onAuthSuccess()
            } else {
                onAuthError(context.getString(R.string.auth_error_unexpected_credential))
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w(TAG, "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: context.getString(R.string.auth_error_sign_in_failed))
        }
    }
}

fun signOutUser(
    context: Context,
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            AuthSessionStore.setLoginActive(context, false)
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w(TAG, "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
