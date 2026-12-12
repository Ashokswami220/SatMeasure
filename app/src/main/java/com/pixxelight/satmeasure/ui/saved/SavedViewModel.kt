package com.pixxelight.satmeasure.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import com.pixxelight.satmeasure.data.remote.PlotRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@OptIn(ExperimentalCoroutinesApi::class)
@HiltViewModel
class SavedViewModel @Inject constructor(
    private val authRepository: AuthRepository,
    private val plotRepository: PlotRepository,
    entitlementManager: EntitlementManager
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state

    val savedPlots: StateFlow<List<MeasurementRecord>> =
        authRepository.currentUserFlow
            .flatMapLatest { user ->
                if (user == null) flowOf(emptyList())
                else plotRepository.observePlots(user.uid)
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun deletePlot(plotId: String) {
        val uid = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            plotRepository.deletePlot(uid, plotId)
        }
    }

    fun deleteAllPlots() {
        val uid = authRepository.currentUser?.uid ?: return
        viewModelScope.launch {
            plotRepository.deleteAllPlots(uid)
        }
    }
}
