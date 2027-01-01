package com.pixxelight.satmeasure.domain.entitlement

import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.data.analytics.AnalyticsLogger
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.remote.PlotRepository
import com.pixxelight.satmeasure.data.remote.UserRepository
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.domain.model.BusinessProfile
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.model.QuotaDecision
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.domain.model.UsageStats
import com.pixxelight.satmeasure.domain.model.UserProfile
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single source of truth for plan status, cloud save slots, and monthly PDF export quotas.
 * Merges server-verified Firestore entitlements (written by RevenueCat webhook) with
 * real-time RevenueCat SDK CustomerInfo so purchases unlock immediately on-device.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@Singleton
class EntitlementManager @Inject constructor(
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val plotRepository: PlotRepository,
    private val settingsRepository: SettingsRepository,
    private val billingRepository: BillingRepository,
    private val analyticsLogger: AnalyticsLogger
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val userProfileFlow: StateFlow<UserProfile?> =
        authRepository.currentUserFlow
            .flatMapLatest { user ->
                if (user == null) flowOf(null) else userRepository.observeUserProfile(user.firestoreUserKey())
            }
            .stateIn(scope, SharingStarted.Eagerly, null)

    val businessProfile: StateFlow<BusinessProfile> =
        userProfileFlow
            .map { it?.businessProfile ?: BusinessProfile() }
            .stateIn(scope, SharingStarted.Eagerly, BusinessProfile())

    private val savedPlotCountFlow: StateFlow<Int> =
        authRepository.currentUserFlow
            .flatMapLatest { user ->
                if (user == null) flowOf(0)
                else plotRepository.observePlots(user.firestoreUserKey()).let { flow ->
                    combine(flow) { arrays -> arrays[0].size }
                }
            }
            .stateIn(scope, SharingStarted.Eagerly, 0)

    val state: StateFlow<EntitlementState> = combine(
        authRepository.currentUserFlow,
        userProfileFlow,
        savedPlotCountFlow,
        settingsRepository.debugPlanOverrideFlow,
        billingRepository.billingEntitlement
    ) { user, profile, plotCount, debugOverride, billing ->
        val currentMonth = EntitlementEvaluator.currentIstYearMonth()
        val now = System.currentTimeMillis()
        val effectiveOverride = if (BuildConfig.DEBUG) debugOverride else DebugPlanOverride.NONE

        val (isPro, effectivePlan, effectiveExpiry) = when (effectiveOverride) {
            DebugPlanOverride.FREE -> Triple(false, SubscriptionPlan.FREE, null)
            DebugPlanOverride.MONTHLY -> Triple(
                true,
                SubscriptionPlan.PRO,
                now + TimeUnit.DAYS.toMillis(30L)
            )
            DebugPlanOverride.YEARLY -> Triple(
                true,
                SubscriptionPlan.PRO,
                now + TimeUnit.DAYS.toMillis(365L)
            )
            DebugPlanOverride.YEARLY_EXPIRING -> Triple(
                true,
                SubscriptionPlan.PRO,
                now + TimeUnit.DAYS.toMillis(4L)
            )
            DebugPlanOverride.LIFETIME -> Triple(true, SubscriptionPlan.LIFETIME, null)
            DebugPlanOverride.NONE -> {
                val isProFromFirestore = EntitlementEvaluator.isProActive(
                    profile = profile,
                    debugForcePro = false
                )
                val isProFromBilling = user != null && billing.isProActive
                val activePro = isProFromFirestore || isProFromBilling

                val plan = when {
                    profile?.plan == SubscriptionPlan.LIFETIME -> SubscriptionPlan.LIFETIME
                    isProFromBilling && billing.plan == SubscriptionPlan.LIFETIME -> SubscriptionPlan.LIFETIME
                    isProFromFirestore && profile?.plan == SubscriptionPlan.PRO -> SubscriptionPlan.PRO
                    isProFromBilling -> billing.plan
                    else -> SubscriptionPlan.FREE
                }

                val expiry = when {
                    plan == SubscriptionPlan.LIFETIME -> null
                    isProFromBilling && billing.expiresAtMillis != null -> billing.expiresAtMillis
                    else -> profile?.proExpiresAtMillis
                }
                Triple(activePro, plan, expiry)
            }
        }

        val isDebugForcePro = effectiveOverride != DebugPlanOverride.NONE &&
            effectiveOverride != DebugPlanOverride.FREE

        analyticsLogger.setUserContext(
            uid = user?.uid,
            isPro = isPro,
            plan = effectivePlan.name.lowercase()
        )

        val isEntitlementLoaded = when {
            effectiveOverride != DebugPlanOverride.NONE -> true
            user == null -> true
            isPro -> true
            else -> profile != null && billing.hasLoaded
        }

        EntitlementState(
            isSignedIn = user != null,
            isEntitlementLoaded = isEntitlementLoaded,
            isPro = isPro,
            plan = effectivePlan,
            proExpiresAtMillis = effectiveExpiry,
            savedPlotsCount = plotCount,
            freeCloudSaveLimit = EntitlementEvaluator.FREE_CLOUD_SAVE_LIMIT,
            monthlyPdfCount = EntitlementEvaluator.effectiveMonthlyPdfCount(
                profile?.usage,
                currentMonth
            ),
            freeMonthlyPdfLimit = EntitlementEvaluator.FREE_MONTHLY_PDF_LIMIT,
            currentIstMonth = currentMonth,
            debugForcePro = isDebugForcePro
        )
    }.stateIn(
        scope = scope,
        started = SharingStarted.Eagerly,
        initialValue = EntitlementState(
            isSignedIn = authRepository.currentUser != null,
            currentIstMonth = EntitlementEvaluator.currentIstYearMonth()
        )
    )

    fun evaluateCloudSave(isUpdatingExistingPlot: Boolean): QuotaDecision {
        val current = state.value
        return EntitlementEvaluator.evaluateCloudSave(
            isSignedIn = current.isSignedIn,
            isPro = current.isPro,
            currentSavedPlotsCount = current.savedPlotsCount,
            isUpdatingExistingPlot = isUpdatingExistingPlot
        )
    }

    fun evaluatePdfExport(): QuotaDecision {
        val current = state.value
        val currentMonth = EntitlementEvaluator.currentIstYearMonth()
        return EntitlementEvaluator.evaluatePdfExport(
            isSignedIn = current.isSignedIn,
            isPro = current.isPro,
            usage = UsageStats(current.currentIstMonth, current.monthlyPdfCount),
            currentIstMonth = currentMonth
        )
    }
}
