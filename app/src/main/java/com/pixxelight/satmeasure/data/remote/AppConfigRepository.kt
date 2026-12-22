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
        const val DEFAULT_PRIVACY_POLICY_URL = "https://pinplot.pixxelight.com/privacy"
        const val DEFAULT_TERMS_URL = "https://pinplot.pixxelight.com/terms"
        const val DEFAULT_SUPPORT_EMAIL = "pinplot@pixxelight.com"
        const val DEFAULT_SHARE_APP_URL = "https://pinplot.pixxelight.com/open"
    }
}

data class RemoteAnnouncementConfig(
    val active: Boolean = false,
    val bannerId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val iconKey: String = "BELL",
    val actionType: String = "CUSTOM",
    val externalUrl: String = "",
    val audience: String = "ALL",
    val useLocalizedPresetText: Boolean = false,
    val discountEnabled: Boolean = false,
    val discountPlan: String = "",
    val discountPercent: Int = 0,
    val discountedPriceInr: String = "",
    val discountedPriceUsd: String = "",
    val promoBadge: String = "",
    val offeringId: String = ""
)

/**
 * Observes public remote app & legal config (`appConfig/legal`) and remote top-banner
 * announcements/discounts (`appConfig/announcement`) managed via the Super Admin web panel.
 */
@Singleton
class AppConfigRepository @Inject constructor(
    private val firestore: FirebaseFirestore
) {
    fun observeAnnouncementConfig(): Flow<RemoteAnnouncementConfig> = callbackFlow {
        trySend(RemoteAnnouncementConfig())
        val registration = firestore
            .collection("appConfig")
            .document("announcement")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null || !snapshot.exists()) {
                    return@addSnapshotListener
                }
                val active = snapshot.getBoolean("active") == true
                val bannerId = snapshot.getString("bannerId")?.trim().orEmpty()
                val title = snapshot.getString("title")?.trim().orEmpty()
                val subtitle = snapshot.getString("subtitle")?.trim().orEmpty()
                val iconKey = snapshot.getString("iconKey")?.trim().orEmpty().ifBlank { "BELL" }
                val actionType = snapshot.getString("actionType")?.trim().orEmpty().ifBlank { "CUSTOM" }
                val externalUrl = snapshot.getString("externalUrl")?.trim().orEmpty()
                val audience = snapshot.getString("audience")?.trim().orEmpty().ifBlank { "ALL" }
                val useLocalizedPresetText = snapshot.getBoolean("useLocalizedPresetText") == true
                val discountEnabled = snapshot.getBoolean("discountEnabled") == true
                val discountPlan = snapshot.getString("discountPlan")?.trim().orEmpty()
                val discountPercent = (snapshot.getLong("discountPercent") ?: 0L).toInt().coerceIn(0, 95)
                val discountedPriceInr = snapshot.getString("discountedPriceInr")?.trim().orEmpty()
                val discountedPriceUsd = snapshot.getString("discountedPriceUsd")?.trim().orEmpty()
                val promoBadge = snapshot.getString("promoBadge")?.trim().orEmpty()
                val offeringId = snapshot.getString("offeringId")?.trim().orEmpty()

                trySend(
                    RemoteAnnouncementConfig(
                        active = active,
                        bannerId = bannerId,
                        title = title,
                        subtitle = subtitle,
                        iconKey = iconKey,
                        actionType = actionType,
                        externalUrl = externalUrl,
                        audience = audience,
                        useLocalizedPresetText = useLocalizedPresetText,
                        discountEnabled = discountEnabled,
                        discountPlan = discountPlan,
                        discountPercent = discountPercent,
                        discountedPriceInr = discountedPriceInr,
                        discountedPriceUsd = discountedPriceUsd,
                        promoBadge = promoBadge,
                        offeringId = offeringId
                    )
                )
            }
        awaitClose { registration.remove() }
    }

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
