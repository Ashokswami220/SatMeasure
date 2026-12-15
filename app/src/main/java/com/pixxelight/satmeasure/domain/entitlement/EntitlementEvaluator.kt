package com.pixxelight.satmeasure.domain.entitlement

import com.pixxelight.satmeasure.domain.model.QuotaDecision
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.domain.model.UsageStats
import com.pixxelight.satmeasure.domain.model.UserProfile
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Pure, deterministic quota & entitlement logic so rules are 100% unit-testable.
 *
 * Locked product rules:
 * - Free cloud saves: 3 active slots. Saving a 4th+ plot requires watching an ad (per save) or upgrading.
 *   Updating an already-saved plot does not consume a new slot.
 *   If Pro expires while user has >3 saved plots, existing plots remain untouched, and new saves are gated.
 * - Free PDF exports: 3 per calendar month (IST yyyy-MM), including re-exports of the same plot.
 *   4th+ export in the same month requires watching an ad or upgrading.
 * - Login is required before cloud save or PDF export.
 */
object EntitlementEvaluator {

    const val FREE_CLOUD_SAVE_LIMIT = 3
    const val FREE_MONTHLY_PDF_LIMIT = 3

    private val istTimeZone: TimeZone = TimeZone.getTimeZone("Asia/Kolkata")

    fun currentIstYearMonth(nowMillis: Long = System.currentTimeMillis()): String {
        val formatter = SimpleDateFormat("yyyy-MM", Locale.US).apply {
            timeZone = istTimeZone
        }
        return formatter.format(Date(nowMillis))
    }

    fun isProActive(
        profile: UserProfile?,
        nowMillis: Long = System.currentTimeMillis(),
        debugForcePro: Boolean = false
    ): Boolean {
        if (debugForcePro) return true
        if (profile == null) return false
        return when (profile.plan) {
            SubscriptionPlan.LIFETIME -> true
            SubscriptionPlan.PRO -> {
                val expiresAt = profile.proExpiresAtMillis
                expiresAt == null || expiresAt > nowMillis
            }
            SubscriptionPlan.FREE -> false
        }
    }

    fun effectiveMonthlyPdfCount(usage: UsageStats?, currentIstMonth: String): Int {
        if (usage == null) return 0
        return if (usage.month == currentIstMonth) usage.pdfCount.coerceAtLeast(0) else 0
    }

    fun evaluateCloudSave(
        isSignedIn: Boolean,
        isPro: Boolean,
        currentSavedPlotsCount: Int,
        isUpdatingExistingPlot: Boolean
    ): QuotaDecision {
        if (!isSignedIn) return QuotaDecision.RequiresSignIn
        if (isPro || isUpdatingExistingPlot) return QuotaDecision.Allowed
        return if (currentSavedPlotsCount < FREE_CLOUD_SAVE_LIMIT) {
            QuotaDecision.Allowed
        } else {
            QuotaDecision.RequiresAdOrUpgrade(
                currentCount = currentSavedPlotsCount,
                limit = FREE_CLOUD_SAVE_LIMIT
            )
        }
    }

    fun evaluatePdfExport(
        isSignedIn: Boolean,
        isPro: Boolean,
        usage: UsageStats?,
        currentIstMonth: String
    ): QuotaDecision {
        if (!isSignedIn) return QuotaDecision.RequiresSignIn
        if (isPro) return QuotaDecision.Allowed
        val usedThisMonth = effectiveMonthlyPdfCount(usage, currentIstMonth)
        return if (usedThisMonth < FREE_MONTHLY_PDF_LIMIT) {
            QuotaDecision.Allowed
        } else {
            QuotaDecision.RequiresAdOrUpgrade(
                currentCount = usedThisMonth,
                limit = FREE_MONTHLY_PDF_LIMIT
            )
        }
    }
}
