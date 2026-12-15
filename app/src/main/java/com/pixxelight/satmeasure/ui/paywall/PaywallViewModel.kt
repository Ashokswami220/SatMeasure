package com.pixxelight.satmeasure.ui.paywall

import android.content.Context
import android.telephony.TelephonyManager
import androidx.lifecycle.ViewModel
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import java.util.TimeZone
import javax.inject.Inject

enum class PaywallPlanOption {
    YEARLY,
    MONTHLY,
    LIFETIME
}

data class PaywallUiState(
    val selectedPlan: PaywallPlanOption = PaywallPlanOption.YEARLY,
    val isIndiaRegion: Boolean = true
)

@HiltViewModel
class PaywallViewModel @Inject constructor(
    @param:ApplicationContext private val context: Context,
    entitlementManager: EntitlementManager
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state

    private val _uiState = MutableStateFlow(
        PaywallUiState(isIndiaRegion = detectIndiaRegion(context))
    )
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    fun selectPlan(option: PaywallPlanOption) {
        _uiState.update { it.copy(selectedPlan = option) }
    }

    /**
     * Accurately detects whether the device is in India even when the Android OS language
     * is set to "English (United States)" (`en_US`), which is very common on Indian phones.
     * In Phase 4, RevenueCat / Google Play Billing replaces these preview strings with the
     * exact localized Play Store price automatically.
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
