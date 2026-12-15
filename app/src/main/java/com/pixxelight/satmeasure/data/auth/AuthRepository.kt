package com.pixxelight.satmeasure.data.auth

import android.content.Context
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.remote.UserRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Human-readable Firestore document ID for Google-authenticated users (lowercased email),
 * falling back to Firebase Auth UID only if email is ever absent.
 */
fun FirebaseUser.firestoreUserKey(): String {
    return email?.trim()?.lowercase(Locale.ROOT)?.takeIf { it.isNotBlank() } ?: uid
}

@Singleton
class AuthRepository @Inject constructor(
    private val auth: FirebaseAuth,
    private val userRepository: UserRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentUserFlow = MutableStateFlow(auth.currentUser)
    val currentUserFlow: StateFlow<FirebaseUser?> = _currentUserFlow.asStateFlow()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val currentFirestoreUserKey: String?
        get() = auth.currentUser?.firestoreUserKey()

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUserFlow.value = user
        if (user != null) {
            scope.launch {
                // Always verify the account still exists on Firebase Auth before writing to Firestore
                // so a deleted account can never recreate its users/{key} document.
                if (validateSession()) {
                    userRepository.syncUserIdentity(user)
                }
            }
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    /**
     * Forces a live Firebase Auth check (`reload` + forced ID token refresh).
     * If the account was deleted or disabled on the server, signs the user out locally
     * immediately and returns `false`. Offline network errors return `true` so offline
     * users are not signed out unexpectedly.
     */
    suspend fun validateSession(): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            user.reload().await()
            user.getIdToken(true).await()
            true
        } catch (_: FirebaseNetworkException) {
            true
        } catch (e: FirebaseAuthInvalidUserException) {
            signOut()
            false
        } catch (e: FirebaseAuthException) {
            val invalidCodes = setOf(
                "ERROR_USER_NOT_FOUND",
                "ERROR_USER_DISABLED",
                "ERROR_USER_TOKEN_EXPIRED",
                "ERROR_INVALID_USER_TOKEN",
                "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL"
            )
            if (e.errorCode in invalidCodes) {
                signOut()
                false
            } else {
                true
            }
        } catch (e: Exception) {
            val msg = e.message.orEmpty()
            if (msg.contains("USER_NOT_FOUND", ignoreCase = true) ||
                msg.contains("USER_DISABLED", ignoreCase = true) ||
                msg.contains("no user record", ignoreCase = true) ||
                msg.contains("TOKEN_EXPIRED", ignoreCase = true)
            ) {
                signOut()
                false
            } else {
                true
            }
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val credentialManager = CredentialManager.create(activityContext)
            val webClientId = activityContext.getString(R.string.default_web_client_id)

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = activityContext,
                request = request
            )
            val credential = result.credential
            if (credential is CustomCredential &&
                credential.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
            ) {
                val googleIdTokenCredential = GoogleIdTokenCredential.createFrom(credential.data)
                val firebaseCredential =
                    GoogleAuthProvider.getCredential(googleIdTokenCredential.idToken, null)
                val authResult = auth.signInWithCredential(firebaseCredential).await()
                val user = authResult.user
                    ?: return Result.failure(IllegalStateException("Sign-in succeeded without user"))
                _currentUserFlow.value = user
                userRepository.syncUserIdentity(user)
                Result.success(user)
            } else {
                Result.failure(
                    IllegalStateException(activityContext.getString(R.string.error_unknown_credential))
                )
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun signOut() {
        auth.signOut()
        _currentUserFlow.value = null
    }
}
