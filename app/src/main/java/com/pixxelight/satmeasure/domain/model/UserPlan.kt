package com.pixxelight.satmeasure.domain.model

enum class SubscriptionPlan(val firestoreValue: String) {
    FREE("free"),
    PRO("pro"),
    LIFETIME("lifetime");

    companion object {
        fun fromFirestore(value: String?): SubscriptionPlan =
            entries.find { it.firestoreValue.equals(value, ignoreCase = true) } ?: FREE
    }
}

data class BusinessProfile(
    val name: String = "",
    val phone: String = "",
    val agency: String = "",
    val logoBase64: String = ""
)

data class UsageStats(
    val month: String = "",
    val pdfCount: Int = 0
)

data class UserProfile(
    val uid: String = "",
    val plan: SubscriptionPlan = SubscriptionPlan.FREE,
    val proExpiresAtMillis: Long? = null,
    val businessProfile: BusinessProfile = BusinessProfile(),
    val usage: UsageStats = UsageStats()
)

sealed class QuotaDecision {
    data object RequiresSignIn : QuotaDecision()
    data object Allowed : QuotaDecision()
    data class RequiresAdOrUpgrade(
        val currentCount: Int,
        val limit: Int
    ) : QuotaDecision()
}

data class EntitlementState(
    val isSignedIn: Boolean = false,
    val isEntitlementLoaded: Boolean = false,
    val isPro: Boolean = false,
    val plan: SubscriptionPlan = SubscriptionPlan.FREE,
    val proExpiresAtMillis: Long? = null,
    val savedPlotsCount: Int = 0,
    val freeCloudSaveLimit: Int = 3,
    val monthlyPdfCount: Int = 0,
    val freeMonthlyPdfLimit: Int = 3,
    val currentIstMonth: String = "",
    val debugForcePro: Boolean = false
)
