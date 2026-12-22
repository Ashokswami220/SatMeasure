package com.pixxelight.satmeasure.domain.notifications

import com.pixxelight.satmeasure.data.settings.AutoBannerSignals
import com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption
import com.pixxelight.satmeasure.utils.TopBannerActionType
import kotlin.random.Random

sealed class AutoBannerDecision {
    data object None : AutoBannerDecision()
    data object SkipFirstRunForPro : AutoBannerDecision()
    data class FirstRun(val step: Int, val actionType: TopBannerActionType) : AutoBannerDecision()
    data class DailyAutoDiscount(
        val plan: PaywallPlanOption,
        val discountPercent: Int = 25
    ) : AutoBannerDecision()

    data class DailyFreeUpgrade(val actionType: TopBannerActionType) : AutoBannerDecision()
    data class DailyProFeature(val actionType: TopBannerActionType) : AutoBannerDecision()
}

/**
 * Pure decision engine for PinPlot's local Auto Upper Banner system.
 *
 * Rules:
 * 1. Never fires while the Home Guide is visible or a Super Admin remote banner is active.
 * 2. First-run sequence (Free users): Step 0 Monthly Premium -> Step 1 PDF Export -> Step 2 PDF Branding.
 *    (Pro users skip first-run straight to daily rules.)
 * 3. Returning opens (once per calendar day):
 *    - Free High-Intent (area calculated + paywall visited + rewarded ad watched) -> Random 25% OFF discount
 *    - Free Normal -> Random Monthly / Yearly / Lifetime upgrade
 *    - Pro -> Random unvisited PDF Branding / Saved Areas; None once both screens have been visited.
 */
object AutoBannerDecisionEngine {

    const val AUTO_DISCOUNT_PERCENT = 25

    fun evaluateFirstRun(
        signals: AutoBannerSignals,
        isPro: Boolean,
        isRemoteBannerActive: Boolean,
        isHomeGuideVisible: Boolean
    ): AutoBannerDecision {
        if (isHomeGuideVisible || isRemoteBannerActive) return AutoBannerDecision.None
        if (isPro) {
            return if (signals.firstRunBannerStep < 3) {
                AutoBannerDecision.SkipFirstRunForPro
            } else {
                AutoBannerDecision.None
            }
        }

        return when (signals.firstRunBannerStep) {
            0 -> AutoBannerDecision.FirstRun(0, TopBannerActionType.PREMIUM_MONTHLY)
            1 -> AutoBannerDecision.FirstRun(1, TopBannerActionType.PDF_EXPORT)
            2 -> AutoBannerDecision.FirstRun(2, TopBannerActionType.PDF_BRANDING)
            else -> AutoBannerDecision.None
        }
    }

    fun evaluateDailyReturning(
        signals: AutoBannerSignals,
        isPro: Boolean,
        todayDateKey: String,
        isRemoteBannerActive: Boolean,
        isHomeGuideVisible: Boolean,
        random: Random = Random.Default
    ): AutoBannerDecision {
        if (isHomeGuideVisible || isRemoteBannerActive) return AutoBannerDecision.None
        val firstRunDone = signals.firstRunBannerStep >= 3 || isPro
        if (!firstRunDone) return AutoBannerDecision.None
        if (signals.lastDailyBannerDay == todayDateKey) return AutoBannerDecision.None

        if (!isPro) {
            val isHighIntentForDiscount = signals.hasCalculatedArea &&
                signals.hasVisitedPaywall &&
                signals.hasWatchedRewardedAd

            return if (isHighIntentForDiscount) {
                val plans = listOf(
                    PaywallPlanOption.MONTHLY,
                    PaywallPlanOption.YEARLY,
                    PaywallPlanOption.LIFETIME
                )
                AutoBannerDecision.DailyAutoDiscount(
                    plan = plans[random.nextInt(plans.size)],
                    discountPercent = AUTO_DISCOUNT_PERCENT
                )
            } else {
                val upgrades = listOf(
                    TopBannerActionType.PREMIUM_MONTHLY,
                    TopBannerActionType.PREMIUM_YEARLY,
                    TopBannerActionType.PREMIUM_LIFETIME
                )
                AutoBannerDecision.DailyFreeUpgrade(upgrades[random.nextInt(upgrades.size)])
            }
        }

        val proCandidates = buildList {
            if (!signals.hasVisitedBrandingScreen) add(TopBannerActionType.PDF_BRANDING)
            if (!signals.hasVisitedSavedScreen) add(TopBannerActionType.SAVED_AREAS)
        }
        if (proCandidates.isEmpty()) return AutoBannerDecision.None

        return AutoBannerDecision.DailyProFeature(
            proCandidates[random.nextInt(proCandidates.size)]
        )
    }
}
