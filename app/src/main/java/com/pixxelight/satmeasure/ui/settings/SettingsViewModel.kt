package com.pixxelight.satmeasure.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.remote.PlotRepository
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SettingsUiState(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val dynamicColor: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val entitlement: EntitlementState = EntitlementState()
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settingsRepository: SettingsRepository,
    private val plotRepository: PlotRepository,
    private val authRepository: AuthRepository,
    entitlementManager: EntitlementManager
) : ViewModel() {

    val uiState: StateFlow<SettingsUiState> = combine(
        settingsRepository.themeModeFlow,
        settingsRepository.dynamicColorFlow,
        settingsRepository.hapticsFlow,
        entitlementManager.state
    ) { themeMode, dynamicColor, haptics, entitlement ->
        SettingsUiState(
            themeMode = themeMode,
            dynamicColor = dynamicColor,
            hapticsEnabled = haptics,
            entitlement = entitlement
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SettingsUiState()
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settingsRepository.setThemeMode(mode) }
    }

    fun setDynamicColor(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDynamicColor(enabled) }
    }

    fun setHaptics(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setHaptics(enabled) }
    }

    fun setDebugForcePro(enabled: Boolean) {
        viewModelScope.launch { settingsRepository.setDebugForcePro(enabled) }
    }

    fun deleteAllUserData(onResult: (Boolean) -> Unit) {
        val uid = authRepository.currentUser?.uid ?: run {
            onResult(false)
            return
        }
        viewModelScope.launch {
            val result = plotRepository.deleteAllPlots(uid)
            onResult(result.isSuccess)
        }
    }
}
