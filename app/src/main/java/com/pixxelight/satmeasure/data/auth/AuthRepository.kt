package com.pixxelight.satmeasure.data.auth

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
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
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.remote.UserRepository
import com.pixxelight.satmeasure.utils.findActivity
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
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
    @param:ApplicationContext private val appContext: Context,
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore,
    private val userRepository: UserRepository
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _currentUserFlow = MutableStateFlow(auth.currentUser)
    val currentUserFlow: StateFlow<FirebaseUser?> = _currentUserFlow.asStateFlow()

    private val _sessionRevokedEvent = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val sessionRevokedEvent: SharedFlow<Unit> = _sessionRevokedEvent.asSharedFlow()

    val currentUser: FirebaseUser?
        get() = auth.currentUser

    val currentFirestoreUserKey: String?
        get() = auth.currentUser?.firestoreUserKey()

    @Volatile
    private var accountWatcher: ListenerRegistration? = null

    @Volatile
    private var watchedUserKey: String? = null

    private val authStateListener = FirebaseAuth.AuthStateListener { firebaseAuth ->
        val user = firebaseAuth.currentUser
        _currentUserFlow.value = user
        if (user != null) {
            scope.launch {
                // Verify the account still exists on Firebase Auth before syncing identity
                // or attaching the live deletion watcher.
                if (validateSession(emitRevokedNotice = true)) {
                    userRepository.syncUserIdentity(user)
                    startWatchingAccountDeletion(user)
                }
            }
        } else {
            stopWatchingAccountDeletion()
        }
    }

    init {
        auth.addAuthStateListener(authStateListener)
    }

    /**
     * Watches `users/{email}` in real time. If the server deletes the user's document (e.g. Super
     * Admin approves an account deletion request while the app is open), immediately verifies the
     * Firebase Auth session and signs the user out in real time without waiting for onResume.
     */
    private fun startWatchingAccountDeletion(user: FirebaseUser) {
        val key = user.firestoreUserKey()
        if (watchedUserKey == key && accountWatcher != null) return

        stopWatchingAccountDeletion()
        watchedUserKey = key

        var sawDocExist = false
        accountWatcher = firestore.collection("users").document(key)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    if (error.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
                        scope.launch { validateSession(emitRevokedNotice = true) }
                    }
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener

                if (snapshot.exists()) {
                    sawDocExist = true
                } else if (sawDocExist && !snapshot.metadata.isFromCache) {
                    // Document previously existed and was removed on the server -> verify auth immediately
                    scope.launch { validateSession(emitRevokedNotice = true) }
                }
            }
    }

    private fun stopWatchingAccountDeletion() {
        accountWatcher?.remove()
        accountWatcher = null
        watchedUserKey = null
    }

    /**
     * Forces a live Firebase Auth check (`reload` + forced ID token refresh).
     * If the account was deleted or disabled on the server, signs the user out locally
     * immediately and returns `false`. Offline network errors return `true` so offline
     * users are not signed out unexpectedly.
     */
    suspend fun validateSession(emitRevokedNotice: Boolean = false): Boolean {
        val user = auth.currentUser ?: return false
        return try {
            user.reload().await()
            user.getIdToken(true).await()
            true
        } catch (_: FirebaseNetworkException) {
            true
        } catch (_: FirebaseAuthInvalidUserException) {
            handleRevokedSession(emitRevokedNotice)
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
                handleRevokedSession(emitRevokedNotice)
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
                handleRevokedSession(emitRevokedNotice)
                false
            } else {
                true
            }
        }
    }

    private fun handleRevokedSession(emitRevokedNotice: Boolean) {
        signOut()
        if (emitRevokedNotice) {
            _sessionRevokedEvent.tryEmit(Unit)
        }
    }

    suspend fun signInWithGoogle(activityContext: Context): Result<FirebaseUser> {
        return try {
            val hostContext = activityContext.findActivity() ?: activityContext
            val credentialManager = CredentialManager.create(hostContext)
            val webClientId = hostContext.getString(R.string.default_web_client_id)

            val googleIdOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(false)
                .build()

            val request = GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build()

            val result = credentialManager.getCredential(
                context = hostContext,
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
                startWatchingAccountDeletion(user)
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
        stopWatchingAccountDeletion()
        auth.signOut()
        _currentUserFlow.value = null
        scope.launch {
            runCatching {
                CredentialManager.create(appContext)
                    .clearCredentialState(ClearCredentialStateRequest())
            }
        }
    }
}
