package com.pixxelight.satmeasure.ui.paywall

import android.app.Activity
import android.content.Context
import android.telephony.TelephonyManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.analytics.AnalyticsLogger
import com.pixxelight.satmeasure.data.billing.BillingActionResult
import com.pixxelight.satmeasure.data.billing.BillingEntitlementState
import com.pixxelight.satmeasure.data.billing.BillingOfferingsState
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.billing.PlanDiscountFlags
import com.pixxelight.satmeasure.data.remote.AppConfigRepository
import com.pixxelight.satmeasure.data.remote.RemoteAnnouncementConfig
import com.pixxelight.satmeasure.data.remote.RemoteDiscountsConfig
import com.pixxelight.satmeasure.data.settings.DebugCurrencyOverride
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.LocalAutoDiscountOffer
import com.pixxelight.satmeasure.utils.NetworkMonitor
import com.pixxelight.satmeasure.utils.PendingDeepOpenBus
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

enum class PaywallPlanOption {
    YEARLY,
    MONTHLY,
    LIFETIME
}

enum class ActivePremiumTier {
    NONE,
    MONTHLY,
    YEARLY,
    LIFETIME
}

data class PaywallUiState(
    val selectedPlan: PaywallPlanOption = PaywallPlanOption.YEARLY,
    val isIndiaRegion: Boolean = true,
    val isProcessingPurchase: Boolean = false,
    val isRestoring: Boolean = false
)

data class ResolvedPaywallDiscounts(
    val flags: PlanDiscountFlags = PlanDiscountFlags(),
    val discountPercent: Int = 0,
    val preferredOfferingId: String? = null,
    val bannerTitle: String = "",
    val bannerSubtitle: String = ""
) {
    val isAnyActive: Boolean
        get() = flags.anyActive

    val badgeText: String?
        get() = if (isAnyActive && discountPercent > 0) "$discountPercent% OFF" else null
}

/**
 * Pure discount resolution helper for Paywall & Billing checkout.
 * Priority 1: Super Admin `appConfig/discounts` (strict per-plan booleans: monthly, yearly, lifetime).
 * Priority 2: Local 25% Auto-Discount for high-intent free users (strictly its single chosen plan).
 */
object PaywallDiscountResolver {
    fun resolve(
        remoteDiscounts: RemoteDiscountsConfig,
        localAutoDiscount: LocalAutoDiscountOffer?,
        remoteAnnouncement: RemoteAnnouncementConfig? = null
    ): ResolvedPaywallDiscounts {
        if (remoteDiscounts.anyActive) {
            val flags = PlanDiscountFlags(
                monthly = remoteDiscounts.monthly,
                yearly = remoteDiscounts.yearly,
                lifetime = remoteDiscounts.lifetime
            )
            val pct = remoteDiscounts.discountPercent.coerceIn(1, 95)
            val enabledNames = buildList {
                if (flags.monthly) add("Monthly")
                if (flags.yearly) add("Yearly")
                if (flags.lifetime) add("Lifetime")
            }
            val defaultTitle = if (enabledNames.size == 3) {
                "Special Premium Offer"
            } else {
                "${enabledNames.joinToString(" & ")} · $pct% OFF"
            }
            val defaultSubtitle = "Limited-time $pct% OFF applied"
            val useAnnouncementCopy =
                remoteAnnouncement != null &&
                    remoteAnnouncement.active &&
                    remoteAnnouncement.discountEnabled &&
                    remoteAnnouncement.title.isNotBlank()

            return ResolvedPaywallDiscounts(
                flags = flags,
                discountPercent = pct,
                preferredOfferingId = null,
                bannerTitle = if (useAnnouncementCopy) remoteAnnouncement!!.title else defaultTitle,
                bannerSubtitle = if (useAnnouncementCopy) remoteAnnouncement!!.subtitle else defaultSubtitle
            )
        }

        if (localAutoDiscount != null) {
            val flags = PlanDiscountFlags(
                monthly = localAutoDiscount.plan == PaywallPlanOption.MONTHLY,
                yearly = localAutoDiscount.plan == PaywallPlanOption.YEARLY,
                lifetime = localAutoDiscount.plan == PaywallPlanOption.LIFETIME
            )
            return ResolvedPaywallDiscounts(
                flags = flags,
                discountPercent = localAutoDiscount.discountPercent.coerceIn(1, 95),
                preferredOfferingId = localAutoDiscount.offeringId.takeIf { it.isNotBlank() },
                bannerTitle = localAutoDiscount.title,
                bannerSubtitle = localAutoDiscount.subtitle
            )
        }

        return ResolvedPaywallDiscounts()
    }
}

@HiltViewModel
class PaywallViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    entitlementManager: EntitlementManager,
    private val billingRepository: BillingRepository,
    settingsRepository: SettingsRepository,
    appConfigRepository: AppConfigRepository,
    private val networkMonitor: NetworkMonitor,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state
    val billingEntitlementState: StateFlow<BillingEntitlementState> = billingRepository.billingEntitlement
    val offeringsState: StateFlow<BillingOfferingsState> = billingRepository.offerings
    val remoteDiscountsState: StateFlow<RemoteDiscountsConfig> =
        appConfigRepository.observeDiscountsConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), RemoteDiscountsConfig())
    val remoteAnnouncementState: StateFlow<RemoteAnnouncementConfig> =
        appConfigRepository.observeAnnouncementConfig()
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), RemoteAnnouncementConfig())
    val debugPlanOverrideState: StateFlow<DebugPlanOverride> = settingsRepository.debugPlanOverrideFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DebugPlanOverride.NONE)
    val debugCurrencyOverrideState: StateFlow<DebugCurrencyOverride> = settingsRepository.debugCurrencyOverrideFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), DebugCurrencyOverride.AUTO)

    private val _uiState = MutableStateFlow(
        PaywallUiState(isIndiaRegion = detectIndiaRegion(context))
    )
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    init {
        billingRepository.refreshOfferings()
        billingRepository.syncCustomerInfo()
        analyticsLogger.logPaywallOpened("in_app")
        viewModelScope.launch {
            settingsRepository.markPaywallVisited()
        }
    }

    fun selectPlan(option: PaywallPlanOption) {
        _uiState.update { it.copy(selectedPlan = option) }
    }

    fun isOnline(): Boolean = networkMonitor.isOnline()

    fun refreshOfferings(
        discountFlags: PlanDiscountFlags = PlanDiscountFlags(),
        preferredOfferingId: String? = null
    ) {
        billingRepository.refreshOfferings(discountFlags, preferredOfferingId)
    }

    fun purchaseSelectedPlan(
        activity: Activity,
        onResult: (BillingActionResult) -> Unit
    ) {
        if (_uiState.value.isProcessingPurchase || _uiState.value.isRestoring) return
        val plan = _uiState.value.selectedPlan
        val resolved = PaywallDiscountResolver.resolve(
            remoteDiscounts = remoteDiscountsState.value,
            localAutoDiscount = PendingDeepOpenBus.localAutoDiscount.value,
            remoteAnnouncement = remoteAnnouncementState.value
        )
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingPurchase = true) }
            val result = billingRepository.purchase(
                activity = activity,
                planOption = plan,
                discountFlags = resolved.flags,
                preferredOfferingId = resolved.preferredOfferingId
            )
            _uiState.update { it.copy(isProcessingPurchase = false) }
            if (result is BillingActionResult.Success && result.isProActive) {
                analyticsLogger.logPurchaseCompleted(plan.name.lowercase())
            }
            onResult(result)
        }
    }

    fun restorePurchases(onResult: (BillingActionResult) -> Unit) {
        if (_uiState.value.isProcessingPurchase || _uiState.value.isRestoring) return
        viewModelScope.launch {
            _uiState.update { it.copy(isRestoring = true) }
            val result = billingRepository.restorePurchases()
            _uiState.update { it.copy(isRestoring = false) }
            onResult(result)
        }
    }

    /**
     * Fallback regional currency detection used only before RevenueCat/Play Store offerings finish
     * loading (once offerings load, exact Play Store localized price strings are shown directly).
     */
    private fun detectIndiaRegion(context: Context): Boolean {
        val tm = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val simCountry = tm?.simCountryIso?.trim().orEmpty()
        if (simCountry.length == 2) {
            return simCountry.equals("IN", ignoreCase = true)
        }

        val networkCountry = tm?.networkCountryIso?.trim().orEmpty()
        if (networkCountry.length == 2) {
            return networkCountry.equals("IN", ignoreCase = true)
        }

        val tzId = TimeZone.getDefault().id
        if (tzId == "Asia/Kolkata" || tzId == "Asia/Calcutta") {
            return true
        }

        return Locale.getDefault().country.equals("IN", ignoreCase = true)
    }
}
