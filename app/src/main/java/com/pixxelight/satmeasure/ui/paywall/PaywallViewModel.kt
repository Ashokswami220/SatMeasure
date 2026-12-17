package com.pixxelight.satmeasure.ui.paywall

import android.app.Activity
import android.content.Context
import android.telephony.TelephonyManager
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.analytics.AnalyticsLogger
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.billing.BillingActionResult
import com.pixxelight.satmeasure.data.billing.BillingEntitlementState
import com.pixxelight.satmeasure.data.billing.BillingOfferingsState
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.remote.UserRepository
import com.pixxelight.satmeasure.data.settings.DebugCurrencyOverride
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.BusinessProfile
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.NetworkMonitor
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
    val isRestoring: Boolean = false,
    val isSavingBranding: Boolean = false
)

@HiltViewModel
class PaywallViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    entitlementManager: EntitlementManager,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val billingRepository: BillingRepository,
    settingsRepository: SettingsRepository,
    private val networkMonitor: NetworkMonitor,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state
    val businessProfileState: StateFlow<BusinessProfile> = entitlementManager.businessProfile
    val billingEntitlementState: StateFlow<BillingEntitlementState> = billingRepository.billingEntitlement
    val offeringsState: StateFlow<BillingOfferingsState> = billingRepository.offerings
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
        analyticsLogger.logPaywallOpened("in_app")
    }

    fun selectPlan(option: PaywallPlanOption) {
        _uiState.update { it.copy(selectedPlan = option) }
    }

    fun isOnline(): Boolean = networkMonitor.isOnline()

    fun refreshOfferings() {
        billingRepository.refreshOfferings()
    }

    fun purchaseSelectedPlan(
        activity: Activity,
        onResult: (BillingActionResult) -> Unit
    ) {
        if (_uiState.value.isProcessingPurchase || _uiState.value.isRestoring) return
        val plan = _uiState.value.selectedPlan
        viewModelScope.launch {
            _uiState.update { it.copy(isProcessingPurchase = true) }
            val result = billingRepository.purchase(activity, plan)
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

    fun saveBusinessProfile(
        profile: BusinessProfile,
        onOffline: () -> Unit,
        onResult: (Boolean, String?) -> Unit
    ) {
        if (!networkMonitor.isOnline()) {
            onOffline()
            return
        }
        viewModelScope.launch {
            if (!authRepository.validateSession()) {
                onResult(false, "Please sign in with Google first.")
                return@launch
            }
            val userKey = authRepository.currentFirestoreUserKey
            if (userKey == null) {
                onResult(false, "Please sign in with Google first.")
                return@launch
            }
            _uiState.update { it.copy(isSavingBranding = true) }
            val res = userRepository.updateBusinessProfile(userKey, profile)
            _uiState.update { it.copy(isSavingBranding = false) }
            res.fold(
                onSuccess = { onResult(true, null) },
                onFailure = { err -> onResult(false, err.localizedMessage) }
            )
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
