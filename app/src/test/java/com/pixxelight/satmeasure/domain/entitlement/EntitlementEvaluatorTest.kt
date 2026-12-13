package com.pixxelight.satmeasure.domain.entitlement

import com.pixxelight.satmeasure.domain.model.QuotaDecision
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.domain.model.UsageStats
import com.pixxelight.satmeasure.domain.model.UserProfile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class EntitlementEvaluatorTest {

    @Test
    fun isProActive_handlesAllPlanStates() {
        val now = 1_700_000_000_000L

        assertFalse(EntitlementEvaluator.isProActive(null, now))
        assertFalse(EntitlementEvaluator.isProActive(UserProfile(plan = SubscriptionPlan.FREE), now))
        assertTrue(EntitlementEvaluator.isProActive(UserProfile(plan = SubscriptionPlan.LIFETIME), now))
        assertTrue(
            EntitlementEvaluator.isProActive(
                UserProfile(plan = SubscriptionPlan.PRO, proExpiresAtMillis = now + 60_000L),
                now
            )
        )
        assertFalse(
            EntitlementEvaluator.isProActive(
                UserProfile(plan = SubscriptionPlan.PRO, proExpiresAtMillis = now - 1L),
                now
            )
        )
        // Debug override always unlocks Pro
        assertTrue(
            EntitlementEvaluator.isProActive(
                UserProfile(plan = SubscriptionPlan.FREE),
                now,
                debugForcePro = true
            )
        )
    }

    @Test
    fun evaluateCloudSave_requiresSignInWhenSignedOut() {
        val result = EntitlementEvaluator.evaluateCloudSave(
            isSignedIn = false,
            isPro = false,
            currentSavedPlotsCount = 0,
            isUpdatingExistingPlot = false
        )
        assertEquals(QuotaDecision.RequiresSignIn, result)
    }

    @Test
    fun evaluateCloudSave_freeUserAllowedUpToThreeThenRequiresAd() {
        for (count in 0..2) {
            assertEquals(
                QuotaDecision.Allowed,
                EntitlementEvaluator.evaluateCloudSave(
                    isSignedIn = true,
                    isPro = false,
                    currentSavedPlotsCount = count,
                    isUpdatingExistingPlot = false
                )
            )
        }

        // 4th plot (count == 3) requires ad or upgrade
        assertEquals(
            QuotaDecision.RequiresAdOrUpgrade(currentCount = 3, limit = 3),
            EntitlementEvaluator.evaluateCloudSave(
                isSignedIn = true,
                isPro = false,
                currentSavedPlotsCount = 3,
                isUpdatingExistingPlot = false
            )
        )

        // Pro expired user with 40 plots still blocked for NEW saves, never deleted
        assertEquals(
            QuotaDecision.RequiresAdOrUpgrade(currentCount = 40, limit = 3),
            EntitlementEvaluator.evaluateCloudSave(
                isSignedIn = true,
                isPro = false,
                currentSavedPlotsCount = 40,
                isUpdatingExistingPlot = false
            )
        )

        // Updating an already saved plot is allowed even at/over limit
        assertEquals(
            QuotaDecision.Allowed,
            EntitlementEvaluator.evaluateCloudSave(
                isSignedIn = true,
                isPro = false,
                currentSavedPlotsCount = 3,
                isUpdatingExistingPlot = true
            )
        )
    }

    @Test
    fun evaluateCloudSave_proUserAlwaysAllowed() {
        assertEquals(
            QuotaDecision.Allowed,
            EntitlementEvaluator.evaluateCloudSave(
                isSignedIn = true,
                isPro = true,
                currentSavedPlotsCount = 150,
                isUpdatingExistingPlot = false
            )
        )
    }

    @Test
    fun evaluatePdfExport_resetsOnNewMonthAndGatesAtThree() {
        val currentMonth = "2026-12"

        // Signed out -> requires sign in
        assertEquals(
            QuotaDecision.RequiresSignIn,
            EntitlementEvaluator.evaluatePdfExport(false, false, UsageStats(currentMonth, 0), currentMonth)
        )

        // 0, 1, 2 in current month -> allowed
        for (count in 0..2) {
            assertEquals(
                QuotaDecision.Allowed,
                EntitlementEvaluator.evaluatePdfExport(
                    isSignedIn = true,
                    isPro = false,
                    usage = UsageStats(currentMonth, count),
                    currentIstMonth = currentMonth
                )
            )
        }

        // 3 already exported this month -> 4th requires ad/upgrade
        assertEquals(
            QuotaDecision.RequiresAdOrUpgrade(currentCount = 3, limit = 3),
            EntitlementEvaluator.evaluatePdfExport(
                isSignedIn = true,
                isPro = false,
                usage = UsageStats(currentMonth, 3),
                currentIstMonth = currentMonth
            )
        )

        // Previous month had 10 exports -> new month resets to 0 -> allowed!
        assertEquals(
            QuotaDecision.Allowed,
            EntitlementEvaluator.evaluatePdfExport(
                isSignedIn = true,
                isPro = false,
                usage = UsageStats("2026-11", 10),
                currentIstMonth = currentMonth
            )
        )

        // Pro user with 50 exports -> allowed
        assertEquals(
            QuotaDecision.Allowed,
            EntitlementEvaluator.evaluatePdfExport(
                isSignedIn = true,
                isPro = true,
                usage = UsageStats(currentMonth, 50),
                currentIstMonth = currentMonth
            )
        )
    }

    @Test
    fun currentIstYearMonth_usesIndiaStandardTimeBoundary() {
        // 2026-11-30 20:00 UTC is 2026-12-01 01:30 IST
        val utcCal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2026, Calendar.NOVEMBER, 30, 20, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        assertEquals("2026-12", EntitlementEvaluator.currentIstYearMonth(utcCal.timeInMillis))
    }

    @Test
    fun readablePlotId_isCleanChronologicalAndUnique() {
        val id1 = com.pixxelight.satmeasure.data.remote.PlotRepository.generateReadablePlotId(
            name = "North Farm Plot #1!",
            timestampMillis = 1_797_140_400_000L
        )
        val id2 = com.pixxelight.satmeasure.data.remote.PlotRepository.generateReadablePlotId(
            name = "खेत का प्लॉट",
            timestampMillis = 1_797_140_400_000L
        )
        assertTrue(id1.matches(Regex("^\\d{8}_\\d{4}_north_farm_plot_1_[0-9a-f]{4}$")))
        assertTrue(id2.matches(Regex("^\\d{8}_\\d{4}_plot_[0-9a-f]{4}$")))
    }
}
