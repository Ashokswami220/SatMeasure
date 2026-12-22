package com.pixxelight.satmeasure.domain.notifications

import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone
import java.util.concurrent.TimeUnit

class LocalReminderPolicyTest {

    private val ist = TimeZone.getTimeZone("Asia/Kolkata")

    private fun millisAt(
        year: Int,
        monthZeroBased: Int,
        day: Int,
        hour: Int,
        minute: Int
    ): Long = Calendar.getInstance(ist).apply {
        set(year, monthZeroBased, day, hour, minute, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    // ---- Prepaid Yearly Expiry Reminders ----

    @Test
    fun expiry_yearlyPlanWith30DaysLeft_schedulesBoth7dAnd1dReminders() {
        val now = millisAt(2026, Calendar.JUNE, 1, 12, 0)
        val expiresAt = now + TimeUnit.DAYS.toMillis(30)
        val entitlement = EntitlementState(
            isPro = true,
            plan = SubscriptionPlan.PRO,
            proExpiresAtMillis = expiresAt
        )

        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)
        assertEquals(TimeUnit.DAYS.toMillis(23), plan.delay7dMs)
        assertEquals(TimeUnit.DAYS.toMillis(29), plan.delay1dMs)
    }

    @Test
    fun expiry_yearlyPlanWith4DaysLeft_cancels7dAndSchedules1dOnly() {
        val now = millisAt(2026, Calendar.JUNE, 1, 12, 0)
        val expiresAt = now + TimeUnit.DAYS.toMillis(4)
        val entitlement = EntitlementState(
            isPro = true,
            plan = SubscriptionPlan.PRO,
            proExpiresAtMillis = expiresAt
        )

        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)
        assertNull(plan.delay7dMs)
        assertEquals(TimeUnit.DAYS.toMillis(3), plan.delay1dMs)
    }

    @Test
    fun expiry_planWithLessThan1DayLeft_schedulesNeither() {
        val now = millisAt(2026, Calendar.JUNE, 1, 12, 0)
        val expiresAt = now + TimeUnit.HOURS.toMillis(12)
        val entitlement = EntitlementState(
            isPro = true,
            plan = SubscriptionPlan.PRO,
            proExpiresAtMillis = expiresAt
        )

        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)
        assertNull(plan.delay7dMs)
        assertNull(plan.delay1dMs)
    }

    @Test
    fun expiry_lifetimeUser_cancelsBothReminders() {
        val now = millisAt(2026, Calendar.JUNE, 1, 12, 0)
        val entitlement = EntitlementState(
            isPro = true,
            plan = SubscriptionPlan.LIFETIME,
            proExpiresAtMillis = null
        )

        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)
        assertNull(plan.delay7dMs)
        assertNull(plan.delay1dMs)
    }

    @Test
    fun expiry_freeUser_cancelsBothReminders() {
        val now = millisAt(2026, Calendar.JUNE, 1, 12, 0)
        val entitlement = EntitlementState(
            isPro = false,
            plan = SubscriptionPlan.FREE,
            proExpiresAtMillis = null
        )

        val plan = LocalReminderPolicy.computePrepaidExpiryPlan(entitlement, now)
        assertNull(plan.delay7dMs)
        assertNull(plan.delay1dMs)
    }

    // ---- Monthly Free PDF Quota Refresh ----

    @Test
    fun pdfRefresh_freeUserUnderLimit_returnsNull() {
        val now = millisAt(2026, Calendar.DECEMBER, 20, 14, 0)
        val entitlement = EntitlementState(
            isPro = false,
            monthlyPdfCount = 2,
            freeMonthlyPdfLimit = 3
        )

        assertNull(LocalReminderPolicy.computeMonthlyPdfRefreshDelayMs(entitlement, now, ist))
    }

    @Test
    fun pdfRefresh_freeUserHitLimitInDecember_schedulesJan1At10AmNextYear() {
        val now = millisAt(2026, Calendar.DECEMBER, 23, 15, 0)
        val entitlement = EntitlementState(
            isPro = false,
            monthlyPdfCount = 3,
            freeMonthlyPdfLimit = 3
        )

        val delayMs = LocalReminderPolicy.computeMonthlyPdfRefreshDelayMs(entitlement, now, ist)
        assertNotNull(delayMs)

        val scheduledAt = Calendar.getInstance(ist).apply {
            timeInMillis = now + delayMs!!
        }
        assertEquals(2027, scheduledAt.get(Calendar.YEAR))
        assertEquals(Calendar.JANUARY, scheduledAt.get(Calendar.MONTH))
        assertEquals(1, scheduledAt.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, scheduledAt.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, scheduledAt.get(Calendar.MINUTE))
    }

    @Test
    fun pdfRefresh_proUserEvenWith3Pdfs_returnsNull() {
        val now = millisAt(2026, Calendar.DECEMBER, 23, 15, 0)
        val entitlement = EntitlementState(
            isPro = true,
            plan = SubscriptionPlan.PRO,
            monthlyPdfCount = 5,
            freeMonthlyPdfLimit = 3
        )

        assertNull(LocalReminderPolicy.computeMonthlyPdfRefreshDelayMs(entitlement, now, ist))
    }

    // ---- Gentle Win-Back ----

    @Test
    fun winBack_schedulesAtLeast14DaysLaterAt1030AmWhenOpenedMorning() {
        val now = millisAt(2026, Calendar.DECEMBER, 1, 9, 0)
        val delayMs = LocalReminderPolicy.computeGentleWinBackDelayMs(now, ist)

        assertTrue(delayMs >= TimeUnit.DAYS.toMillis(14))
        val scheduledAt = Calendar.getInstance(ist).apply {
            timeInMillis = now + delayMs
        }
        assertEquals(2026, scheduledAt.get(Calendar.YEAR))
        assertEquals(Calendar.DECEMBER, scheduledAt.get(Calendar.MONTH))
        assertEquals(15, scheduledAt.get(Calendar.DAY_OF_MONTH))
        assertEquals(10, scheduledAt.get(Calendar.HOUR_OF_DAY))
        assertEquals(30, scheduledAt.get(Calendar.MINUTE))
    }

    @Test
    fun winBack_openedLateEvening_neverFiresSoonerThan14FullDays() {
        val now = millisAt(2026, Calendar.DECEMBER, 1, 22, 0)
        val delayMs = LocalReminderPolicy.computeGentleWinBackDelayMs(now, ist)
        assertEquals(TimeUnit.DAYS.toMillis(14), delayMs)
    }
}
