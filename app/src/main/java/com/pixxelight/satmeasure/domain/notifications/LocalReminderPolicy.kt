package com.pixxelight.satmeasure.domain.notifications

import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

data class PrepaidExpiryPlan(
    val delay7dMs: Long? = null,
    val delay1dMs: Long? = null
)

/**
 * Pure scheduling policy & timing math for PinPlot's 3 automated local push notifications:
 * 1. Prepaid Yearly Plan Expiry Reminders (7 days & 1 day before expiry)
 * 2. Monthly Free PDF Quota Refresh (1st of next month at 10:00 AM when Free user hits 3/3 PDFs)
 * 3. Gentle Win-Back (14 full days of inactivity at 10:30 AM local time)
 */
object LocalReminderPolicy {
    val SEVEN_DAYS_MS: Long = TimeUnit.DAYS.toMillis(7)
    val ONE_DAY_MS: Long = TimeUnit.DAYS.toMillis(1)
    val MIN_EXPIRY_SCHEDULE_LEAD_MS: Long = TimeUnit.MINUTES.toMillis(5)
    const val WINBACK_INACTIVE_DAYS: Int = 14

    fun computePrepaidExpiryPlan(
        entitlement: EntitlementState,
        nowMillis: Long
    ): PrepaidExpiryPlan {
        val expiresAt = entitlement.proExpiresAtMillis
        val isExpiringPro = entitlement.isPro &&
            entitlement.plan == SubscriptionPlan.PRO &&
            expiresAt != null

        if (!isExpiringPro) return PrepaidExpiryPlan(delay7dMs = null, delay1dMs = null)

        val delay7d = (expiresAt - SEVEN_DAYS_MS) - nowMillis
        val delay1d = (expiresAt - ONE_DAY_MS) - nowMillis

        return PrepaidExpiryPlan(
            delay7dMs = delay7d.takeIf { it > MIN_EXPIRY_SCHEDULE_LEAD_MS },
            delay1dMs = delay1d.takeIf { it > MIN_EXPIRY_SCHEDULE_LEAD_MS }
        )
    }

    fun computeMonthlyPdfRefreshDelayMs(
        entitlement: EntitlementState,
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long? {
        val exhaustedFreePdf = !entitlement.isPro &&
            entitlement.monthlyPdfCount >= entitlement.freeMonthlyPdfLimit
        if (!exhaustedFreePdf) return null

        val nextMonthFirstAt10Am = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.MONTH, 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return (nextMonthFirstAt10Am - nowMillis)
            .coerceAtLeast(TimeUnit.HOURS.toMillis(1))
    }

    fun computeGentleWinBackDelayMs(
        nowMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Long {
        val target = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
            add(Calendar.DAY_OF_YEAR, WINBACK_INACTIVE_DAYS)
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 30)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val minDelayMs = TimeUnit.DAYS.toMillis(WINBACK_INACTIVE_DAYS.toLong())
        return (target - nowMillis).coerceAtLeast(minDelayMs)
    }
}
