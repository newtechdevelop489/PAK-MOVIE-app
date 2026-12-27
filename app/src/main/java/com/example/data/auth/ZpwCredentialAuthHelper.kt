package com.example.data.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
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
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.OAuthProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.security.SecureRandom

sealed class CredentialAuthOutcome {
    data class Authenticated(val user: FirebaseUser, val providerId: String) : CredentialAuthOutcome()
    data object Cancelled : CredentialAuthOutcome()
    data object NoSavedCredential : CredentialAuthOutcome()
    data class Error(val message: String) : CredentialAuthOutcome()
}

sealed class SessionCheckResult {
    data class Valid(val providerId: String, val refreshed: Boolean) : SessionCheckResult()
    data class RevokedOrExpired(val reason: String) : SessionCheckResult()
    data object NoSession : SessionCheckResult()
}

tailrec fun Context?.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

class ZpwCredentialAuthHelper(
    private val auth: FirebaseAuth = FirebaseAuth.getInstance()
) {
    private fun resolveWebClientId(context: Context): String? = try {
        context.getString(R.string.default_web_client_id).takeIf { it.isNotBlank() }
    } catch (_: Exception) {
        null
    }

    /**
     * Restores the persisted Firebase Auth session first (survives restarts/updates),
     * verifies token freshness safely, and only falls back to Credential Manager
     * auto-select when no active session exists.
     */
    suspend fun attemptAutoSignIn(context: Context): CredentialAuthOutcome {
        val current = auth.currentUser
        if (current != null) {
            val check = verifyAndRefreshSession(current)
            return when (check) {
                is SessionCheckResult.Valid ->
                    CredentialAuthOutcome.Authenticated(current, check.providerId)
                is SessionCheckResult.RevokedOrExpired ->
                    CredentialAuthOutcome.Error(check.reason)
                SessionCheckResult.NoSession ->
                    CredentialAuthOutcome.NoSavedCredential
            }
        }
        val activity = context.findActivity() ?: return CredentialAuthOutcome.NoSavedCredential
        val serverClientId = resolveWebClientId(context) ?: return CredentialAuthOutcome.NoSavedCredential

        val credentialManager = CredentialManager.create(activity)
        val googleIdOption = GetGoogleIdOption.Builder()
            .setFilterByAuthorizedAccounts(true)
            .setServerClientId(serverClientId)
            .setAutoSelectEnabled(true)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        return try {
            val response = credentialManager.getCredential(activity, request)
            handleGoogleCredential(response.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            CredentialAuthOutcome.Cancelled
        } catch (_: NoCredentialException) {
            CredentialAuthOutcome.NoSavedCredential
        } catch (_: GetCredentialException) {
            CredentialAuthOutcome.NoSavedCredential
        }
    }

    /**
     * Checks cached ID token first; if expired or invalid, forces a single refresh.
     * Detects revoked credentials honestly without faking a connected state.
     */
    suspend fun verifyAndRefreshSession(user: FirebaseUser): SessionCheckResult {
        val provider = resolvePrimaryProvider(user.providerData.map { it.providerId })
        return try {
            user.getIdToken(false).await()
            SessionCheckResult.Valid(providerId = provider, refreshed = false)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            try {
                user.getIdToken(true).await()
                SessionCheckResult.Valid(providerId = provider, refreshed = true)
            } catch (ce: CancellationException) {
                throw ce
            } catch (refreshErr: Exception) {
                val msg = refreshErr.localizedMessage.orEmpty()
                if (msg.contains("USER_DISABLED", ignoreCase = true) ||
                    msg.contains("TOKEN_EXPIRED", ignoreCase = true) ||
                    msg.contains("INVALID_REFRESH_TOKEN", ignoreCase = true) ||
                    msg.contains("revoked", ignoreCase = true) ||
                    msg.contains("USER_NOT_FOUND", ignoreCase = true)
                ) {
                    SessionCheckResult.RevokedOrExpired("Your session expired or was revoked. Please sign in again.")
                } else {
                    // Transient offline network issue — keep local session intact.
                    SessionCheckResult.Valid(providerId = provider, refreshed = false)
                }
            }
        }
    }

    fun getLinkedProviderIds(user: FirebaseUser?): List<String> =
        user?.providerData
            ?.map { it.providerId }
            ?.filter { it == "google.com" || it == "apple.com" || it == "password" }
            ?.distinct()
            .orEmpty()

    suspend fun signInWithGoogle(context: Context): CredentialAuthOutcome {
        val activity = context.findActivity()
            ?: return CredentialAuthOutcome.Error("Unable to resolve host activity for Google Sign-In.")
        val serverClientId = resolveWebClientId(context)
            ?: return CredentialAuthOutcome.Error("Google Web Client ID is missing from Firebase configuration.")

        val credentialManager = CredentialManager.create(activity)
        val signInOption = GetSignInWithGoogleOption.Builder(serverClientId)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(signInOption)
            .build()

        return try {
            val result = credentialManager.getCredential(activity, request)
            handleGoogleCredential(result.credential)
        } catch (e: CancellationException) {
            throw e
        } catch (_: GetCredentialCancellationException) {
            CredentialAuthOutcome.Cancelled
        } catch (e: NoCredentialException) {
            CredentialAuthOutcome.Error(
                e.errorMessage?.toString()
                    ?: "No Google account available on this device. Add a Google account in device settings and retry."
            )
        } catch (e: GetCredentialException) {
            CredentialAuthOutcome.Error(
                e.errorMessage?.toString() ?: "Google Sign-In could not complete."
            )
        } catch (e: Exception) {
            CredentialAuthOutcome.Error(e.localizedMessage ?: "Google Sign-In failed.")
        }
    }

    suspend fun linkCurrentAccountWithGoogle(context: Context): Result<List<String>> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in first to link Google."))
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to resolve host activity."))
        val serverClientId = resolveWebClientId(context)
            ?: return Result.failure(IllegalStateException("Google Web Client ID is missing."))

        return try {
            val req = GetCredentialRequest.Builder()
                .addCredentialOption(GetSignInWithGoogleOption.Builder(serverClientId).build())
                .build()
            val response = CredentialManager.create(activity).getCredential(activity, req)
            val credential = response.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                user.linkWithCredential(firebaseCred).await()
                Result.success(getLinkedProviderIds(auth.currentUser))
            } else {
                Result.failure(IllegalStateException("Unsupported Google credential returned."))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not link Google account.", e))
        }
    }

    suspend fun signInWithApple(context: Context): CredentialAuthOutcome {
        val activity = context.findActivity()
            ?: return CredentialAuthOutcome.Error("Unable to resolve host activity for Apple Sign-In.")

        return try {
            val provider = OAuthProvider.newBuilder("apple.com")
                .setScopes(listOf("email", "name"))
                .addCustomParameter("locale", "en")
                .build()
            val pending = auth.pendingAuthResult
            val result = if (pending != null) {
                pending.await()
            } else {
                auth.startActivityForSignInWithProvider(activity, provider).await()
            }
            val user = result.user
                ?: return CredentialAuthOutcome.Error("Apple Sign-In did not return a user session.")
            CredentialAuthOutcome.Authenticated(user, "apple")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val raw = e.localizedMessage.orEmpty()
            val friendly = if (raw.contains("operation-not-allowed", ignoreCase = true) ||
                raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true) ||
                raw.contains("not enabled", ignoreCase = true)
            ) {
                "Apple Sign-In requires an Apple Developer Service ID, Team ID, Key ID, and Private Key enabled in Firebase Console -> Authentication -> Sign-in method -> Apple. Private keys are never stored in the app."
            } else {
                raw.ifBlank { "Apple Sign-In was cancelled or failed." }
            }
            CredentialAuthOutcome.Error(friendly)
        }
    }

    suspend fun linkCurrentAccountWithApple(context: Context): Result<List<String>> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("Sign in first to link Apple."))
        val activity = context.findActivity()
            ?: return Result.failure(IllegalStateException("Unable to resolve host activity."))

        return try {
            val provider = OAuthProvider.newBuilder("apple.com")
                .setScopes(listOf("email", "name"))
                .build()
            user.startActivityForLinkWithProvider(activity, provider).await()
            Result.success(getLinkedProviderIds(auth.currentUser))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            val raw = e.localizedMessage.orEmpty()
            val friendly = if (raw.contains("operation-not-allowed", ignoreCase = true) ||
                raw.contains("CONFIGURATION_NOT_FOUND", ignoreCase = true)
            ) {
                "Enable Sign in with Apple in Firebase Console before linking Apple ID."
            } else {
                raw.ifBlank { "Could not link Apple ID." }
            }
            Result.failure(IllegalStateException(friendly, e))
        }
    }

    suspend fun unlinkProvider(providerId: String): Result<List<String>> {
        val user = auth.currentUser
            ?: return Result.failure(IllegalStateException("No active account."))
        val linked = getLinkedProviderIds(user)
        if (!canUnlinkProvider(linked, providerId)) {
            return Result.failure(
                IllegalStateException("At least one sign-in provider must stay linked so you do not lose access to your account.")
            )
        }
        return try {
            user.unlink(providerId).await()
            Result.success(getLinkedProviderIds(auth.currentUser))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to unlink $providerId.", e))
        }
    }

    suspend fun signOutAll(context: Context) {
        withContext(NonCancellable) {
            auth.signOut()
            try {
                CredentialManager.create(context).clearCredentialState(ClearCredentialStateRequest())
            } catch (_: Exception) {
            }
        }
    }

    private suspend fun handleGoogleCredential(credential: androidx.credentials.Credential): CredentialAuthOutcome {
        if (credential is CustomCredential &&
            credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            return try {
                val googleCred = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCred = GoogleAuthProvider.getCredential(googleCred.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCred).await()
                val user = authResult.user
                    ?: return CredentialAuthOutcome.Error("Firebase sign-in returned no user.")
                CredentialAuthOutcome.Authenticated(user, "google")
            } catch (e: CancellationException) {
                throw e
            } catch (e: GoogleIdTokenParsingException) {
                CredentialAuthOutcome.Error("Received an invalid Google ID token: ${e.message}")
            } catch (e: Exception) {
                CredentialAuthOutcome.Error(e.localizedMessage ?: "Firebase authentication failed.")
            }
        }
        return CredentialAuthOutcome.Error("Unsupported credential type returned.")
    }

    companion object {
        fun resolvePrimaryProvider(providerIds: List<String>): String = when {
            providerIds.any { it.contains("apple", ignoreCase = true) } &&
                !providerIds.any { it.contains("google", ignoreCase = true) } -> "apple"
            providerIds.any { it.contains("google", ignoreCase = true) } -> "google"
            providerIds.any { it.contains("apple", ignoreCase = true) } -> "apple"
            else -> "google"
        }

        fun isPrivateRelayEmail(email: String?): Boolean =
            email?.trim()?.lowercase()?.endsWith("@privaterelay.appleid.com") == true

        fun canUnlinkProvider(linkedProviders: List<String>, targetProviderId: String): Boolean =
            linkedProviders.size >= 2 && linkedProviders.any { it.equals(targetProviderId, ignoreCase = true) }

        fun generateNonceHex(byteCount: Int = 16): String {
            val bytes = ByteArray(byteCount)
            SecureRandom().nextBytes(bytes)
            return bytes.joinToString("") { "%02x".format(it) }
        }
    }
}
