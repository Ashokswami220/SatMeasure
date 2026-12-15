package com.pixxelight.satmeasure.ui.export

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.GoogleMap
import com.pixxelight.satmeasure.data.analytics.AnalyticsLogger
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.model.PointData
import com.pixxelight.satmeasure.data.pdf.PdfExporter
import com.pixxelight.satmeasure.data.remote.UserRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.components.dialogs.PdfExportOptions
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import javax.inject.Inject

data class ExportUiState(
    val isExporting: Boolean = false,
    val pendingPdfFile: File? = null
)

@HiltViewModel
class ExportViewModel @Inject constructor(
    @param:ApplicationContext private val appContext: Context,
    private val pdfExporter: PdfExporter,
    private val userRepository: UserRepository,
    private val authRepository: AuthRepository,
    private val entitlementManager: EntitlementManager,
    private val analyticsLogger: AnalyticsLogger
) : ViewModel() {

    private val _uiState = MutableStateFlow(ExportUiState())
    val uiState: StateFlow<ExportUiState> = _uiState.asStateFlow()

    fun generatePdf(
        options: PdfExportOptions,
        areaMeters: Double,
        perimeterMeters: Double,
        points: List<GeoPoint>,
        googleMap: GoogleMap?,
        bottomPaddingPx: Int,
        onReadyToSave: (suggestedFileName: String) -> Unit,
        onError: () -> Unit
    ) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExporting = true) }
            try {
                val pointDataList = points.map { PointData(it.latitude, it.longitude) }
                val isPro = entitlementManager.state.value.isPro
                val businessProfile = if (isPro) entitlementManager.businessProfile.value else null
                val file = pdfExporter.generatePdf(
                    context = appContext,
                    options = options,
                    areaMeters = areaMeters,
                    perimeterMeters = perimeterMeters,
                    points = pointDataList,
                    googleMap = googleMap,
                    bottomPaddingPx = bottomPaddingPx,
                    isPro = isPro,
                    businessProfile = businessProfile
                )
                _uiState.update { it.copy(isExporting = false, pendingPdfFile = file) }
                val safeName = options.name.trim().ifBlank { "measurement" }.replace(' ', '_')
                onReadyToSave("$safeName.pdf")
            } catch (_: Exception) {
                _uiState.update { it.copy(isExporting = false) }
                onError()
            }
        }
    }

    fun writePendingPdfToUri(
        uri: Uri,
        onResult: (success: Boolean) -> Unit
    ) {
        val sourceFile = _uiState.value.pendingPdfFile ?: run {
            onResult(false)
            return
        }
        viewModelScope.launch(Dispatchers.IO) {
            val ok = try {
                appContext.contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                true
            } catch (_: Exception) {
                false
            }
            if (ok) {
                val isPro = entitlementManager.state.value.isPro
                val bp = entitlementManager.businessProfile.value
                val hasBranding = isPro && (bp.agency.isNotBlank() || bp.name.isNotBlank() || bp.logoBase64.isNotBlank())
                analyticsLogger.logPdfExported(isPro = isPro, hasBranding = hasBranding)
                if (authRepository.validateSession()) {
                    authRepository.currentFirestoreUserKey?.let { userKey ->
                        userRepository.incrementMonthlyPdfCount(userKey)
                    }
                }
            }
            withContext(Dispatchers.Main) {
                onResult(ok)
            }
        }
    }
}
