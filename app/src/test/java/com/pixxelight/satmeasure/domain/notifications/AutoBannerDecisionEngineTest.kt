package com.pixxelight.satmeasure.domain.notifications

import com.pixxelight.satmeasure.data.settings.AutoBannerSignals
import com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption
import com.pixxelight.satmeasure.utils.TopBannerActionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class AutoBannerDecisionEngineTest {

    // ---- First-run sequence tests ----

    @Test
    fun firstRun_freeUser_step0ShowsMonthlyPremium() {
        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 0),
            isPro = false,
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(
            AutoBannerDecision.FirstRun(0, TopBannerActionType.PREMIUM_MONTHLY),
            decision
        )
    }

    @Test
    fun firstRun_freeUser_step1ShowsPdfExport() {
        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 1),
            isPro = false,
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(
            AutoBannerDecision.FirstRun(1, TopBannerActionType.PDF_EXPORT),
            decision
        )
    }

    @Test
    fun firstRun_freeUser_step2ShowsPdfBranding() {
        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 2),
            isPro = false,
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(
            AutoBannerDecision.FirstRun(2, TopBannerActionType.PDF_BRANDING),
            decision
        )
    }

    @Test
    fun firstRun_freeUser_step3ReturnsNone() {
        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 3),
            isPro = false,
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(AutoBannerDecision.None, decision)
    }

    @Test
    fun firstRun_proUser_skipsFirstRunSequence() {
        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 0),
            isPro = true,
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(AutoBannerDecision.SkipFirstRunForPro, decision)
    }

    @Test
    fun firstRun_pausedWhenHomeGuideOrRemoteBannerActive() {
        val duringGuide = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 0),
            isPro = false,
            isRemoteBannerActive = false,
            isHomeGuideVisible = true
        )
        val duringRemote = AutoBannerDecisionEngine.evaluateFirstRun(
            signals = AutoBannerSignals(firstRunBannerStep = 0),
            isPro = false,
            isRemoteBannerActive = true,
            isHomeGuideVisible = false
        )
        assertEquals(AutoBannerDecision.None, duringGuide)
        assertEquals(AutoBannerDecision.None, duringRemote)
    }

    // ---- Daily returning tests ----

    @Test
    fun daily_blockedIfAlreadyShownToday() {
        val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
            signals = AutoBannerSignals(
                firstRunBannerStep = 3,
                lastDailyBannerDay = "2026-12-23"
            ),
            isPro = false,
            todayDateKey = "2026-12-23",
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(AutoBannerDecision.None, decision)
    }

    @Test
    fun daily_freeNormalUser_showsRandomUpgradeNextDay() {
        val seen = mutableSetOf<TopBannerActionType>()
        val rng = Random(42)
        repeat(40) {
            val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
                signals = AutoBannerSignals(
                    firstRunBannerStep = 3,
                    lastDailyBannerDay = "2026-12-22",
                    hasCalculatedArea = true,
                    hasVisitedPaywall = true,
                    hasWatchedRewardedAd = false // Missing rewarded ad -> normal upgrade
                ),
                isPro = false,
                todayDateKey = "2026-12-23",
                isRemoteBannerActive = false,
                isHomeGuideVisible = false,
                random = rng
            )
            assertTrue(decision is AutoBannerDecision.DailyFreeUpgrade)
            seen += (decision as AutoBannerDecision.DailyFreeUpgrade).actionType
        }
        assertEquals(
            setOf(
                TopBannerActionType.PREMIUM_MONTHLY,
                TopBannerActionType.PREMIUM_YEARLY,
                TopBannerActionType.PREMIUM_LIFETIME
            ),
            seen
        )
    }

    @Test
    fun daily_freeHighIntentUser_showsRandom25PercentAutoDiscount() {
        val seenPlans = mutableSetOf<PaywallPlanOption>()
        val rng = Random(7)
        repeat(40) {
            val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
                signals = AutoBannerSignals(
                    firstRunBannerStep = 3,
                    lastDailyBannerDay = "2026-12-22",
                    hasCalculatedArea = true,
                    hasVisitedPaywall = true,
                    hasWatchedRewardedAd = true
                ),
                isPro = false,
                todayDateKey = "2026-12-23",
                isRemoteBannerActive = false,
                isHomeGuideVisible = false,
                random = rng
            )
            assertTrue(decision is AutoBannerDecision.DailyAutoDiscount)
            val offer = decision as AutoBannerDecision.DailyAutoDiscount
            assertEquals(25, offer.discountPercent)
            seenPlans += offer.plan
        }
        assertEquals(
            setOf(
                PaywallPlanOption.MONTHLY,
                PaywallPlanOption.YEARLY,
                PaywallPlanOption.LIFETIME
            ),
            seenPlans
        )
    }

    @Test
    fun daily_proUser_neitherVisited_showsBrandingOrSaved() {
        val seen = mutableSetOf<TopBannerActionType>()
        val rng = Random(11)
        repeat(30) {
            val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
                signals = AutoBannerSignals(
                    firstRunBannerStep = 3,
                    lastDailyBannerDay = "2026-12-22",
                    hasVisitedBrandingScreen = false,
                    hasVisitedSavedScreen = false
                ),
                isPro = true,
                todayDateKey = "2026-12-23",
                isRemoteBannerActive = false,
                isHomeGuideVisible = false,
                random = rng
            )
            assertTrue(decision is AutoBannerDecision.DailyProFeature)
            seen += (decision as AutoBannerDecision.DailyProFeature).actionType
        }
        assertEquals(
            setOf(TopBannerActionType.PDF_BRANDING, TopBannerActionType.SAVED_AREAS),
            seen
        )
    }

    @Test
    fun daily_proUser_brandingVisited_onlyShowsSavedAreas() {
        val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
            signals = AutoBannerSignals(
                firstRunBannerStep = 3,
                lastDailyBannerDay = "2026-12-22",
                hasVisitedBrandingScreen = true,
                hasVisitedSavedScreen = false
            ),
            isPro = true,
            todayDateKey = "2026-12-23",
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(
            AutoBannerDecision.DailyProFeature(TopBannerActionType.SAVED_AREAS),
            decision
        )
    }

    @Test
    fun daily_proUser_savedVisited_onlyShowsPdfBranding() {
        val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
            signals = AutoBannerSignals(
                firstRunBannerStep = 3,
                lastDailyBannerDay = "2026-12-22",
                hasVisitedBrandingScreen = false,
                hasVisitedSavedScreen = true
            ),
            isPro = true,
            todayDateKey = "2026-12-23",
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(
            AutoBannerDecision.DailyProFeature(TopBannerActionType.PDF_BRANDING),
            decision
        )
    }

    @Test
    fun daily_proUser_bothScreensVisited_showsNothing() {
        val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
            signals = AutoBannerSignals(
                firstRunBannerStep = 3,
                lastDailyBannerDay = "2026-12-22",
                hasVisitedBrandingScreen = true,
                hasVisitedSavedScreen = true
            ),
            isPro = true,
            todayDateKey = "2026-12-23",
            isRemoteBannerActive = false,
            isHomeGuideVisible = false
        )
        assertEquals(AutoBannerDecision.None, decision)
    }

    @Test
    fun daily_neverTriggersLanguageOrThemeActions() {
        val rng = Random(99)
        for (isPro in listOf(false, true)) {
            repeat(50) {
                val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
                    signals = AutoBannerSignals(firstRunBannerStep = 3),
                    isPro = isPro,
                    todayDateKey = "2026-12-23",
                    isRemoteBannerActive = false,
                    isHomeGuideVisible = false,
                    random = rng
                )
                if (decision is AutoBannerDecision.DailyFreeUpgrade) {
                    assertTrue(decision.actionType != TopBannerActionType.LANGUAGE)
                    assertTrue(decision.actionType != TopBannerActionType.THEME_MODE)
                }
                if (decision is AutoBannerDecision.DailyProFeature) {
                    assertTrue(decision.actionType != TopBannerActionType.LANGUAGE)
                    assertTrue(decision.actionType != TopBannerActionType.THEME_MODE)
                }
            }
        }
    }
}
