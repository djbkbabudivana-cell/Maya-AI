package com.babudivana.maya.auth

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
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

private const val TAG = "MayaAuth"

// Recursive ContextWrapper unwrapping so Credential Manager works inside any Compose container
tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

data class MayaAuthUser(
    val uid: String,
    val displayName: String,
    val email: String,
    val photoUrl: String?
)

fun FirebaseUser.toMayaAuthUser(): MayaAuthUser = MayaAuthUser(
    uid = uid,
    displayName = displayName.orEmpty().ifBlank { email.orEmpty().substringBefore("@").ifBlank { "Maya User" } },
    email = email.orEmpty(),
    photoUrl = photoUrl?.toString()
)

class MayaAuthManager(private val appContext: Context) {

    private val auth = Firebase.auth
    private val firestore: FirebaseFirestore by lazy {
        FirebaseFirestore.getInstance(
            appContext.getString(R.string.firestore_database_id)
        )
    }

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    // 1. Silent auto sign-in exclusively using GetGoogleIdOption (one option per request)
    fun attemptAutoSignIn(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onUnauthenticated: () -> Unit
    ) {
        auth.currentUser?.let { onAuthSuccess(it); return }
        val activity = context.findActivity() ?: run { onUnauthenticated(); return }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onUnauthenticated()
            return
        }
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(clientId)
            .setAutoSelectEnabled(true)
            .build()
        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        scope.launch {
            try {
                val cred = credentialManager.getCredential(activity, request).credential
                if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                    val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                    val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = result.user
                    if (user != null) {
                        syncUserDocument(user, overrideName = null, privacyAccepted = true)
                        onAuthSuccess(user)
                    } else onUnauthenticated()
                } else {
                    onUnauthenticated()
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                onUnauthenticated()
            }
        }
    }

    // 2. Interactive Google Sign-In exclusively using GetSignInWithGoogleOption (one option per request)
    fun signInWithGoogle(
        context: Context,
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        overrideDisplayName: String? = null,
        privacyAccepted: Boolean = true,
        onAuthSuccess: (FirebaseUser) -> Unit,
        onAuthCancelled: () -> Unit,
        onAuthError: (String) -> Unit
    ) {
        val activity = context.findActivity() ?: run {
            onAuthError("Unable to launch Google Sign-In without an Activity context.")
            return
        }
        val clientId = try {
            context.getString(R.string.default_web_client_id)
        } catch (_: Exception) {
            onAuthError("Google Sign-In configuration missing: default_web_client_id not found.")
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
                    val result = auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                    val user = result.user
                    if (user != null) {
                        syncUserDocument(user, overrideName = overrideDisplayName, privacyAccepted = privacyAccepted)
                        onAuthSuccess(user)
                    } else {
                        onAuthError("Google authentication returned no user account.")
                    }
                } else {
                    onAuthError("Unexpected credential type received from Google.")
                }
            } catch (e: GetCredentialCancellationException) {
                Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
                onAuthCancelled()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e("Auth", "Google Sign-In failed", e)
                val msg = e.localizedMessage ?: "Sign in failed. Please check your internet connection and try again."
                onAuthError(msg)
            }
        }
    }

    // 3. Persist/sync authenticated user record in provisioned named Firestore database
    suspend fun syncUserDocument(
        user: FirebaseUser,
        overrideName: String?,
        privacyAccepted: Boolean
    ): Result<Unit> {
        val uid = user.uid
        if (uid.isBlank()) return Result.failure(IllegalStateException("Missing authenticated user UID"))
        return try {
            val docRef = firestore.collection("users").document(uid)
            val snap = docRef.get().await()
            val resolvedName = overrideName?.trim()?.takeIf { it.isNotBlank() }
                ?: user.displayName.orEmpty().ifBlank { user.email.orEmpty().substringBefore("@") }
            val photo = user.photoUrl?.toString()
            if (!snap.exists()) {
                val createPayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to resolvedName.take(120),
                    "email" to user.email.orEmpty().take(200),
                    "privacyAccepted" to privacyAccepted,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photo.isNullOrBlank()) {
                    createPayload["photoUrl"] = photo.take(1024)
                }
                docRef.set(createPayload).await()
            } else {
                val updatePayload = mutableMapOf<String, Any>(
                    "uid" to uid,
                    "displayName" to resolvedName.take(120),
                    "email" to user.email.orEmpty().take(200),
                    "privacyAccepted" to privacyAccepted,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                if (!photo.isNullOrBlank()) {
                    updatePayload["photoUrl"] = photo.take(1024)
                }
                docRef.set(updatePayload, SetOptions.merge()).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to sync user document for $uid: ${e.message}", e)
            Result.failure(e)
        }
    }

    // 4. Sign out inside NonCancellable so CredentialManager clears cleanly even during unmount
    fun signOut(
        credentialManager: CredentialManager,
        scope: CoroutineScope,
        onComplete: () -> Unit = {}
    ) {
        scope.launch {
            withContext(NonCancellable) {
                try {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                } catch (e: Exception) {
                    Log.w("Auth", "Failed to clear credential state: ${e.message}")
                } finally {
                    auth.signOut()
                    onComplete()
                }
            }
        }
    }

    // 5. Account Deletion (deletes Firestore user document + deletes Firebase Auth account)
    suspend fun deleteAccount(credentialManager: CredentialManager): Result<Unit> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No signed-in user to delete."))
        return try {
            withContext(NonCancellable) {
                val uid = user.uid
                runCatching {
                    firestore.collection("users").document(uid).delete().await()
                }
                user.delete().await()
                runCatching {
                    credentialManager.clearCredentialState(ClearCredentialStateRequest())
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Account deletion failed: ${e.message}", e)
            Result.failure(e)
        }
    }
}
