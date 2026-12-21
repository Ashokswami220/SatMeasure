package com.pixxelight.satmeasure.data.remote

import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import javax.inject.Inject
import javax.inject.Singleton

data class AppLegalConfig(
    val privacyPolicyUrl: String = DEFAULT_PRIVACY_POLICY_URL,
    val termsUrl: String = DEFAULT_TERMS_URL,
    val supportEmail: String = DEFAULT_SUPPORT_EMAIL,
    val shareAppUrl: String = DEFAULT_SHARE_APP_URL
) {
    companion object {
        const val DEFAULT_PRIVACY_POLICY_URL = "https://sites.google.com/view/satmeasure/privacy"
        const val DEFAULT_TERMS_URL = "https://sites.google.com/view/satmeasure/terms"
        const val DEFAULT_SUPPORT_EMAIL = "Swamiashok2228@gmail.com"
        const val DEFAULT_SHARE_APP_URL = "https://pinplot.pixxelight.com/open"
    }
}

/**
 * Observes public remote app links (`appConfig/legal`) managed via the Super Admin web panel,
 * falling back cleanly to built-in Google Sites / email defaults when offline or uninitialized.
 */
@Singleton
class AppConfigRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    fun observeLegalConfig(): Flow<AppLegalConfig> = callbackFlow {
        trySend(AppLegalConfig())
        val registration = firestore
            .collection("appConfig")
            .document("legal")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) {
                    return@addSnapshotListener
                }
                val privacy = snapshot.getString("privacyPolicyUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_PRIVACY_POLICY_URL
                val terms = snapshot.getString("termsUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_TERMS_URL
                val email = snapshot.getString("supportEmail")
                    ?.trim()
                    ?.takeIf { it.contains("@") }
                    ?: AppLegalConfig.DEFAULT_SUPPORT_EMAIL
                val shareUrl = snapshot.getString("shareAppUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_SHARE_APP_URL

                trySend(
                    AppLegalConfig(
                        privacyPolicyUrl = privacy,
                        termsUrl = terms,
                        supportEmail = email,
                        shareAppUrl = shareUrl
                    )
                )
            }
        awaitClose { registration.remove() }
    }
}
