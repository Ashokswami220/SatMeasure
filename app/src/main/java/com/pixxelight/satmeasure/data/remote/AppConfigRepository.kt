package com.pixxelight.satmeasure.data.remote

import android.util.Log
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Source
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import javax.inject.Inject
import javax.inject.Singleton

data class AppLegalConfig(
    val privacyPolicyUrl: String = DEFAULT_PRIVACY_POLICY_URL,
    val termsUrl: String = DEFAULT_TERMS_URL,
    val supportEmail: String = DEFAULT_SUPPORT_EMAIL,
    val feedbackEmail: String = DEFAULT_SUPPORT_EMAIL,
    val shareAppUrl: String = DEFAULT_SHARE_APP_URL,
    val aboutWebsiteUrl: String = DEFAULT_ABOUT_WEBSITE_URL,
    val aboutGithubUrl: String = DEFAULT_ABOUT_GITHUB_URL,
    val aboutTwitterUrl: String = DEFAULT_ABOUT_TWITTER_URL,
    val aboutInstagramUrl: String = DEFAULT_ABOUT_INSTAGRAM_URL,
    val aboutLinkedinUrl: String = DEFAULT_ABOUT_LINKEDIN_URL
) {
    companion object {
        const val DEFAULT_PRIVACY_POLICY_URL = "https://pinplot.pixxelight.com/privacy"
        const val DEFAULT_TERMS_URL = "https://pinplot.pixxelight.com/terms"
        const val DEFAULT_SUPPORT_EMAIL = "pinplot@pixxelight.com"
        const val DEFAULT_SHARE_APP_URL = "https://pinplot.pixxelight.com/open"
        const val DEFAULT_ABOUT_WEBSITE_URL = "https://pixxelight.com"
        const val DEFAULT_ABOUT_GITHUB_URL = "https://github.com/Ashokswami220"
        const val DEFAULT_ABOUT_TWITTER_URL = "https://x.com/AshokSwami22"
        const val DEFAULT_ABOUT_INSTAGRAM_URL = "https://instagram.com/swamiashok220"
        const val DEFAULT_ABOUT_LINKEDIN_URL = "https://www.linkedin.com/company/pixxelight/"
    }
}

data class RemoteDiscountsConfig(
    val monthly: Boolean = false,
    val yearly: Boolean = false,
    val lifetime: Boolean = false,
    val discountPercent: Int = 25
) {
    val anyActive: Boolean
        get() = monthly || yearly || lifetime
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
    private fun parseAnnouncement(snapshot: DocumentSnapshot): RemoteAnnouncementConfig {
        if (!snapshot.exists()) return RemoteAnnouncementConfig()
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
        val discountPercent = ((snapshot.get("discountPercent") as? Number)?.toInt() ?: 0).coerceIn(0, 95)
        val discountedPriceInr = snapshot.getString("discountedPriceInr")?.trim().orEmpty()
        val discountedPriceUsd = snapshot.getString("discountedPriceUsd")?.trim().orEmpty()
        val promoBadge = snapshot.getString("promoBadge")?.trim().orEmpty()
        val offeringId = snapshot.getString("offeringId")?.trim().orEmpty()

        return RemoteAnnouncementConfig(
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
    }

    private fun parseDiscounts(snapshot: DocumentSnapshot): RemoteDiscountsConfig {
        if (!snapshot.exists()) return RemoteDiscountsConfig()
        val monthly = snapshot.getBoolean("monthly") == true
        val yearly = snapshot.getBoolean("yearly") == true
        val lifetime = snapshot.getBoolean("lifetime") == true
        val pct = ((snapshot.get("discountPercent") as? Number)?.toInt() ?: 25).coerceIn(1, 95)
        return RemoteDiscountsConfig(
            monthly = monthly,
            yearly = yearly,
            lifetime = lifetime,
            discountPercent = pct
        )
    }

    fun observeDiscountsConfig(): Flow<RemoteDiscountsConfig> = callbackFlow {
        trySend(RemoteDiscountsConfig())
        val registration = firestore
            .collection("appConfig")
            .document("discounts")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("AppConfigRepository", "Discounts snapshot error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                runCatching { parseDiscounts(snapshot) }
                    .onSuccess { trySend(it) }
                    .onFailure { Log.w("AppConfigRepository", "Discounts parse error: ${it.message}") }
            }
        awaitClose { registration.remove() }
    }

    fun observeAnnouncementConfig(): Flow<RemoteAnnouncementConfig> = callbackFlow {
        trySend(RemoteAnnouncementConfig())
        val registration = firestore
            .collection("appConfig")
            .document("announcement")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Log.w("AppConfigRepository", "Announcement snapshot error: ${error.message}")
                    return@addSnapshotListener
                }
                if (snapshot == null) return@addSnapshotListener
                runCatching { parseAnnouncement(snapshot) }
                    .onSuccess { trySend(it) }
                    .onFailure { Log.w("AppConfigRepository", "Announcement parse error: ${it.message}") }
            }
        awaitClose { registration.remove() }
    }

    suspend fun fetchFreshAnnouncement(): RemoteAnnouncementConfig? {
        return runCatching {
            val snap = firestore
                .collection("appConfig")
                .document("announcement")
                .get(Source.SERVER)
                .await()
            parseAnnouncement(snap)
        }.getOrNull()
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
                val feedbackEmail = snapshot.getString("feedbackEmail")
                    ?.trim()
                    ?.takeIf { it.contains("@") }
                    ?: email
                val shareUrl = snapshot.getString("shareAppUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_SHARE_APP_URL
                val aboutWebsite = snapshot.getString("aboutWebsiteUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_ABOUT_WEBSITE_URL
                val aboutGithub = snapshot.getString("aboutGithubUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_ABOUT_GITHUB_URL
                val aboutTwitter = snapshot.getString("aboutTwitterUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_ABOUT_TWITTER_URL
                val aboutInstagram = snapshot.getString("aboutInstagramUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_ABOUT_INSTAGRAM_URL
                val aboutLinkedin = snapshot.getString("aboutLinkedinUrl")
                    ?.trim()
                    ?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
                    ?: AppLegalConfig.DEFAULT_ABOUT_LINKEDIN_URL

                trySend(
                    AppLegalConfig(
                        privacyPolicyUrl = privacy,
                        termsUrl = terms,
                        supportEmail = email,
                        feedbackEmail = feedbackEmail,
                        shareAppUrl = shareUrl,
                        aboutWebsiteUrl = aboutWebsite,
                        aboutGithubUrl = aboutGithub,
                        aboutTwitterUrl = aboutTwitter,
                        aboutInstagramUrl = aboutInstagram,
                        aboutLinkedinUrl = aboutLinkedin
                    )
                )
            }
        awaitClose { registration.remove() }
    }
}
