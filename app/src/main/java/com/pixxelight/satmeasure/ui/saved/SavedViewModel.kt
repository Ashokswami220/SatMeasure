package com.pixxelight.satmeasure.ui.saved

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import com.pixxelight.satmeasure.data.remote.PlotRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.NetworkMonitor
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
    private val networkMonitor: NetworkMonitor,
    entitlementManager: EntitlementManager
) : ViewModel() {

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state

    val savedPlots: StateFlow<List<MeasurementRecord>> =
        authRepository.currentUserFlow
            .flatMapLatest { user ->
                if (user == null) flowOf(emptyList())
                else plotRepository.observePlots(user.firestoreUserKey())
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), emptyList())

    fun createShareLink(
        record: MeasurementRecord,
        onOffline: () -> Unit,
        onResult: (shareUrl: String?, error: String?) -> Unit
    ) {
        if (!networkMonitor.isOnline()) {
            onOffline()
            return
        }
        val userKey = authRepository.currentFirestoreUserKey
        if (userKey == null) {
            onResult(null, "Please sign in first.")
            return
        }
        viewModelScope.launch {
            val result = plotRepository.createOrGetShareToken(userKey, record)
            result.fold(
                onSuccess = { token ->
                    onResult("https://satmeasure.pixxelight.com/share?id=$token", null)
                },
                onFailure = { err ->
                    onResult(null, err.localizedMessage)
                }
            )
        }
    }

    fun deletePlot(plotId: String) {
        val userKey = authRepository.currentFirestoreUserKey ?: return
        viewModelScope.launch {
            plotRepository.deletePlot(userKey, plotId)
        }
    }

    fun deleteAllPlots() {
        val userKey = authRepository.currentFirestoreUserKey ?: return
        viewModelScope.launch {
            plotRepository.deleteAllPlots(userKey)
        }
    }
}
