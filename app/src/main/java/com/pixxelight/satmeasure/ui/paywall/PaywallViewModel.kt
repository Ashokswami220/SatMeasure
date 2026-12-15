package com.pixxelight.satmeasure.ui.paywall

import androidx.lifecycle.ViewModel
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale
import javax.inject.Inject

enum class PaywallPlanOption {
    YEARLY,
    MONTHLY,
    LIFETIME
}

data class PaywallUiState(
    val selectedPlan: PaywallPlanOption = PaywallPlanOption.YEARLY,
    val isIndiaRegion: Boolean = Locale.getDefault().country.equals("IN", ignoreCase = true)
)

@HiltViewModel
class PaywallViewModel @Inject constructor(
    entitlementManager: EntitlementManager
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state

    private val _uiState = MutableStateFlow(PaywallUiState())
    val uiState: StateFlow<PaywallUiState> = _uiState.asStateFlow()

    fun selectPlan(option: PaywallPlanOption) {
        _uiState.update { it.copy(selectedPlan = option) }
    }
}
