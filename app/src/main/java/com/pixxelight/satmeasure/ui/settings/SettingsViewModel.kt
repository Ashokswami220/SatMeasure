package com.pixxelight.satmeasure.ui.settings

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.ads.ConsentManager
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.data.remote.AppConfigRepository
import com.pixxelight.satmeasure.data.remote.AppLegalConfig
import com.pixxelight.satmeasure.data.remote.DeletionRequestRepository
import com.pixxelight.satmeasure.data.remote.UserRepository
import com.pixxelight.satmeasure.data.settings.DebugCurrencyOverride
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.BusinessProfile
import com.pixxelight.satmeasure.domain.model.DeletionRequest
import com.pixxelight.satmeasure.domain.model.DeletionRequestType
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.NetworkMonitor
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticsEnabled: Boolean = true,
    val entitlement: EntitlementState = EntitlementState(),
    val businessProfile: BusinessProfile = BusinessProfile(),
    val isPrivacyOptionsRequired: Boolean = false,
    val pendingDataRequest: DeletionRequest? = null,
    val pendingAccountRequest: DeletionRequest? = null,
    val isSubmittingRequest: Boolean = false,
    val legalConfig: AppLegalConfig = AppLegalConfig(),
    val debugPlanOverride: DebugPlanOverride = DebugPlanOverride.NONE,
    val debugCurrencyOverride: DebugCurrencyOverride = DebugCurrencyOverride.AUTO
)

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val authRepository: AuthRepository,
    private val userRepository: UserRepository,
    private val appConfigRepository: AppConfigRepository,
    private val deletionRequestRepository: DeletionRequestRepository,
    private val consentManager: ConsentManager,
    private val networkMonitor: NetworkMonitor,
    entitlementManager: EntitlementManager
) : ViewModel() {

    private val isSubmittingFlow = MutableStateFlow(false)

    private val pendingRequestsFlow = authRepository.currentUserFlow
        .flatMapLatest { user ->
            if (user == null) flowOf(null to null)
            else deletionRequestRepository.observePendingRequests(user.firestoreUserKey())
        }

    private val basePrefsFlow = combine(
        settingsRepository.themeModeFlow,
        settingsRepository.hapticsFlow
    ) { themeMode, haptics ->
        themeMode to haptics
    }

    private val proAndPrivacyFlow = combine(
        entitlementManager.state,
        entitlementManager.businessProfile,
        consentManager.isPrivacyOptionsRequired
    ) { entitlement, businessProfile, privacyRequired ->
        Triple(entitlement, businessProfile, privacyRequired)
    }

    private val debugOverridesFlow = combine(
        settingsRepository.debugPlanOverrideFlow,
        settingsRepository.debugCurrencyOverrideFlow,
        appConfigRepository.observeLegalConfig()
    ) { planOverride, currencyOverride, legalConfig ->
        Triple(planOverride, currencyOverride, legalConfig)
    }

    val uiState: StateFlow<SettingsUiState> = combine(
        basePrefsFlow,
        proAndPrivacyFlow,
        pendingRequestsFlow,
        isSubmittingFlow,
        debugOverridesFlow
    ) { (themeMode, haptics), (entitlement, businessProfile, privacyRequired), (dataReq, accountReq), submitting, (debugPlan, debugCurrency, legalConfig) ->
        SettingsUiState(
            themeMode = themeMode,
            hapticsEnabled = haptics,
            entitlement = entitlement,
            businessProfile = businessProfile,
            isPrivacyOptionsRequired = privacyRequired,
            pendingDataRequest = dataReq,
            pendingAccountRequest = accountReq,
            isSubmittingRequest = submitting,
            legalConfig = legalConfig,
            debugPlanOverride = debugPlan,
            debugCurrencyOverride = debugCurrency
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHaptics(enabled) }
    }

    fun setDebugForcePro(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDebugForcePro(enabled) }
    }

    fun setDebugPlanOverride(override: DebugPlanOverride) {
        viewModelScope.launch { settingsRepository.setDebugPlanOverride(override) }
    }

    fun setDebugCurrencyOverride(override: DebugCurrencyOverride) {
        viewModelScope.launch { settingsRepository.setDebugCurrencyOverride(override) }
    }

    fun resetOnboarding() {
        viewModelScope.launch {
            settingsRepository.setOnboardingCompleted(false)
            settingsRepository.setHomeGuideCompleted(false)
            settingsRepository.resetAutoBannerProgress()
        }
    }

    fun markBrandingScreenVisited() {
        viewModelScope.launch {
            settingsRepository.markBrandingScreenVisited()
        }
    }

    fun showPrivacyOptionsForm(activity: Activity) {
        consentManager.showPrivacyOptionsForm(activity)
    }

    fun isOnline(): Boolean = networkMonitor.isOnline()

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
            isSubmittingFlow.value = true
            val result = userRepository.updateBusinessProfile(userKey, profile)
            isSubmittingFlow.value = false
            result.fold(
                onSuccess = { onResult(true, null) },
                onFailure = { err -> onResult(false, err.localizedMessage) }
            )
        }
    }

    fun submitDeletionRequest(
        type: DeletionRequestType,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            isSubmittingFlow.value = true
            val result = deletionRequestRepository.submitRequest(type)
            isSubmittingFlow.value = false
            result.fold(
                onSuccess = { onResult(true, null) },
                onFailure = { err -> onResult(false, err.localizedMessage) }
            )
        }
    }

    fun cancelDeletionRequest(
        type: DeletionRequestType,
        onResult: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            isSubmittingFlow.value = true
            val result = deletionRequestRepository.cancelRequest(type)
            isSubmittingFlow.value = false
            result.fold(
                onSuccess = { onResult(true, null) },
                onFailure = { err -> onResult(false, err.localizedMessage) }
            )
        }
    }
}
