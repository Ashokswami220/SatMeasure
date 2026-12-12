package com.pixxelight.satmeasure.ui.export

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.google.android.gms.maps.GoogleMap
import com.pixxelight.satmeasure.data.model.PointData
import com.pixxelight.satmeasure.data.pdf.PdfExporter
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.components.dialogs.PdfExportOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class ExportUiState(
    val isExporting: Boolean = false,
    val pendingPdfFile: File? = null
)

class ExportViewModel(application: Application) : AndroidViewModel(application) {

    private val pdfExporter = PdfExporter()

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
                val file = pdfExporter.generatePdf(
                    context = getApplication(),
                    options = options,
                    areaMeters = areaMeters,
                    perimeterMeters = perimeterMeters,
                    points = pointDataList,
                    googleMap = googleMap,
                    bottomPaddingPx = bottomPaddingPx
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
                getApplication<Application>().contentResolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { input ->
                        input.copyTo(out)
                    }
                }
                true
            } catch (_: Exception) {
                false
            }
            withContext(Dispatchers.Main) {
                onResult(ok)
            }
        }
    }
}
