package com.pixxelight.satmeasure.ui.map

import android.app.Activity
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.ads.AdPlacement
import com.pixxelight.satmeasure.data.ads.RewardedAdOutcome
import com.pixxelight.satmeasure.data.ads.RewardedAdRepository
import com.pixxelight.satmeasure.data.analytics.AnalyticsLogger
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import com.pixxelight.satmeasure.data.model.PointData
import com.pixxelight.satmeasure.data.notifications.NotificationScheduler
import com.pixxelight.satmeasure.data.remote.AppConfigRepository
import com.pixxelight.satmeasure.data.remote.PlotRepository
import com.pixxelight.satmeasure.data.remote.RemoteAnnouncementConfig
import com.pixxelight.satmeasure.data.settings.LastLocationStore
import com.pixxelight.satmeasure.data.settings.AutoBannerSignals
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.domain.entitlement.EntitlementManager
import com.pixxelight.satmeasure.domain.geo.MathHelpers
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.domain.model.QuotaDecision
import com.pixxelight.satmeasure.ui.components.dialogs.PdfExportOptions
import com.pixxelight.satmeasure.ui.map.models.CalcMode
import com.pixxelight.satmeasure.ui.map.models.ShapeType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class SearchedPlace(
    val name: String,
    val location: GeoPoint
)

enum class PendingMapAction {
    SAVE_CLOUD,
    EXPORT_PDF
}

data class MapUiState(
    val currentUserLocation: GeoPoint? = null,
    val cameraTargetBounds: List<GeoPoint>? = null,
    val searchedPlace: SearchedPlace? = null,
    val pendingActionAfterSignIn: PendingMapAction? = null,
    val isCalcExpanded: Boolean = false,
    val activeMode: CalcMode? = null,
    val completedMode: CalcMode? = null,
    val selectedShape: ShapeType = ShapeType.HEXAGON,

    val pinPoints: List<GeoPoint> = emptyList(),
    val redoPinPoints: List<GeoPoint> = emptyList(),

    val drawPoints: List<GeoPoint> = emptyList(),
    val drawPointsHistory: List<List<GeoPoint>> = emptyList(),
    val redoDrawPointsHistory: List<List<GeoPoint>> = emptyList(),

    val shapePoints: List<GeoPoint> = emptyList(),
    val shapePointsHistory: List<List<GeoPoint>> = emptyList(),
    val redoShapePointsHistory: List<List<GeoPoint>> = emptyList(),

    val isDrawing: Boolean = false,
    val isShapeDropped: Boolean = false,

    val showDiscardDialog: Boolean = false,
    val showClearDialog: Boolean = false,

    val loadedMeasurementName: String? = null,
    val loadedMeasurementId: String? = null,
    val isReadOnly: Boolean = false,
    val pendingExportAfterLoad: Boolean = false,
    val pdfExportOptions: PdfExportOptions = PdfExportOptions()
)

sealed class MapAction {
    data class SetCurrentUserLocation(val location: GeoPoint?) : MapAction()
    data class SetCameraTargetBounds(val bounds: List<GeoPoint>?) : MapAction()
    data class SetSearchedPlace(val place: SearchedPlace?) : MapAction()
    data class SetPendingActionAfterSignIn(val pendingAction: PendingMapAction?) : MapAction()
    data class SetCalcExpanded(val expanded: Boolean) : MapAction()
    data class SetActiveMode(val mode: CalcMode?) : MapAction()
    data class SetCompletedMode(val mode: CalcMode?) : MapAction()
    data class SetSelectedShape(val shape: ShapeType) : MapAction()
    data class SetIsDrawing(val isDrawing: Boolean) : MapAction()
    data class SetShapeDropped(val isDropped: Boolean) : MapAction()
    data class SetShowDiscardDialog(val show: Boolean) : MapAction()
    data class SetShowClearDialog(val show: Boolean) : MapAction()
    data class SetPdfExportOptions(val options: PdfExportOptions) : MapAction()

    // Pin Actions
    data class AddPinPoint(val point: GeoPoint) : MapAction()
    data class UpdatePinPoint(val index: Int, val point: GeoPoint) : MapAction()
    object RemoveLastPinPoint : MapAction()
    object UndoPin : MapAction()
    object RedoPin : MapAction()
    object ClearPins : MapAction()

    // Draw Actions
    data class AddDrawPoint(val point: GeoPoint) : MapAction()
    data class SetDrawPoints(val points: List<GeoPoint>) : MapAction()
    data class CommitDrawPath(val newPath: List<GeoPoint>) : MapAction()
    object SimplifyDrawPathIfNeeded : MapAction()
    object UndoDraw : MapAction()
    object RedoDraw : MapAction()
    object ClearDraw : MapAction()

    // Shape Actions
    data class SetShapePoints(val points: List<GeoPoint>) : MapAction()
    data class CommitShapePath(val newPath: List<GeoPoint>) : MapAction()
    object UndoShape : MapAction()
    object RedoShape : MapAction()
    object ClearShape : MapAction()

    // Global Actions
    object ClearAll : MapAction()
    object ExitReadOnly : MapAction()
}

@HiltViewModel
class MapViewModel @Inject constructor(
    private val plotRepository: PlotRepository,
    private val entitlementManager: EntitlementManager,
    private val authRepository: AuthRepository,
    private val lastLocationStore: LastLocationStore,
    private val rewardedAdRepository: RewardedAdRepository,
    private val analyticsLogger: AnalyticsLogger,
    private val appConfigRepository: AppConfigRepository,
    private val settingsRepository: SettingsRepository,
    private val notificationScheduler: NotificationScheduler
) : ViewModel() {

    companion object {
        private const val MAX_UNSIMPLIFIED_DRAW_POINTS = 500
    }

    val initialCachedLocation: GeoPoint? = lastLocationStore.getLastLocation()

    private val _uiState = MutableStateFlow(MapUiState())
    val uiState: StateFlow<MapUiState> = _uiState.asStateFlow()

    private val _isLoadingAd = MutableStateFlow(false)
    val isLoadingAd: StateFlow<Boolean> = _isLoadingAd.asStateFlow()

    val entitlementState: StateFlow<EntitlementState> = entitlementManager.state

    private val _remoteAnnouncementState = MutableStateFlow(RemoteAnnouncementConfig())
    val remoteAnnouncementState: StateFlow<RemoteAnnouncementConfig> =
        _remoteAnnouncementState.asStateFlow()

    val dismissedBannerIdState: StateFlow<String?> =
        settingsRepository.dismissedBannerIdFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    val homeGuideCompletedState: StateFlow<Boolean> =
        settingsRepository.homeGuideCompletedFlow
            .stateIn(
                viewModelScope,
                SharingStarted.Eagerly,
                settingsRepository.getCachedHomeGuideCompleted()
            )

    val autoBannerSignalsState: StateFlow<AutoBannerSignals?> =
        settingsRepository.autoBannerSignalsFlow
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)

    init {
        viewModelScope.launch {
            appConfigRepository.observeAnnouncementConfig().collect { config ->
                _remoteAnnouncementState.value = config
            }
        }
    }

    fun refreshAnnouncementFromServer() {
        viewModelScope.launch {
            appConfigRepository.fetchFreshAnnouncement()?.let { fresh ->
                _remoteAnnouncementState.value = fresh
            }
        }
    }

    fun dismissRemoteBanner(bannerId: String) {
        if (bannerId.isBlank()) return
        viewModelScope.launch {
            settingsRepository.setDismissedBannerId(bannerId)
        }
    }

    fun completeHomeGuide() {
        viewModelScope.launch {
            settingsRepository.setHomeGuideCompleted(true)
        }
    }

    fun advanceFirstRunBannerStep(nextStep: Int, markDailyDayIfDone: String? = null) {
        viewModelScope.launch {
            settingsRepository.setFirstRunBannerStep(nextStep, markDailyDayIfDone)
        }
    }

    fun markDailyBannerShown(dayKey: String) {
        viewModelScope.launch {
            settingsRepository.setLastDailyBannerDay(dayKey)
        }
    }

    fun markAreaCalculated() {
        viewModelScope.launch {
            settingsRepository.markAreaCalculated()
        }
    }

    fun markRewardedAdWatched() {
        viewModelScope.launch {
            settingsRepository.markRewardedAdWatched()
        }
    }

    fun markSavedScreenVisited() {
        viewModelScope.launch {
            settingsRepository.markSavedScreenVisited()
        }
    }

    fun syncNotifications(entitlement: EntitlementState) {
        notificationScheduler.syncAudienceTopics(entitlement.isPro)
        notificationScheduler.syncPrepaidExpiryReminders(entitlement)
        notificationScheduler.syncMonthlyPdfRefreshReminder(entitlement)
    }

    fun preloadRewardedAds() {
        rewardedAdRepository.preloadAll()
    }

    fun showRewardedAd(
        activity: Activity,
        placement: AdPlacement,
        onOutcome: (RewardedAdOutcome) -> Unit
    ) {
        if (_isLoadingAd.value) return
        viewModelScope.launch {
            _isLoadingAd.value = true
            val outcome = rewardedAdRepository.showRewardedAd(activity, placement)
            _isLoadingAd.value = false
            analyticsLogger.logRewardedAdOutcome(placement.name.lowercase(), outcome.name.lowercase())
            onOutcome(outcome)
        }
    }

    fun getCurrentPoints(): List<GeoPoint> {
        val state = _uiState.value
        return when (state.completedMode ?: state.activeMode) {
            CalcMode.PINS -> state.pinPoints
            CalcMode.DRAW -> state.drawPoints
            CalcMode.SHAPES -> state.shapePoints
            else -> emptyList()
        }
    }

    fun evaluateCloudSaveQuota(): QuotaDecision {
        val isUpdatingExisting = !_uiState.value.loadedMeasurementId.isNullOrBlank()
        return entitlementManager.evaluateCloudSave(isUpdatingExistingPlot = isUpdatingExisting)
    }

    fun evaluatePdfExportQuota(): QuotaDecision {
        return entitlementManager.evaluatePdfExport()
    }

    fun loadSharedMeasurementByToken(shareToken: String) {
        viewModelScope.launch {
            val result = plotRepository.getSharedPlotByToken(shareToken)
            if (result.isSuccess) {
                result.getOrNull()?.let { record ->
                    loadRecordIntoMap(record, isEditable = false)
                }
            }
        }
    }

    fun loadSharedMeasurement(ownerId: String, plotId: String) {
        viewModelScope.launch {
            val result = plotRepository.getSharedPlot(ownerId, plotId)
            if (result.isSuccess) {
                result.getOrNull()?.let { record ->
                    loadRecordIntoMap(record, isEditable = false)
                }
            }
        }
    }

    fun loadRecordForPdfExport(record: MeasurementRecord) {
        loadRecordIntoMap(record, isEditable = false)
        _uiState.update { it.copy(pendingExportAfterLoad = true) }
    }

    fun consumePendingExportAfterLoad() {
        _uiState.update { it.copy(pendingExportAfterLoad = false) }
    }

    fun loadRecordIntoMap(record: MeasurementRecord, isEditable: Boolean = false) {
        val points = record.points.map { GeoPoint(it.lat, it.lng) }

        if (isEditable) {
            _uiState.update {
                it.copy(
                    shapePoints = points,
                    activeMode = CalcMode.SHAPES,
                    completedMode = null,
                    isCalcExpanded = true,
                    isShapeDropped = true,
                    loadedMeasurementName = record.name,
                    loadedMeasurementId = record.id,
                    isReadOnly = false
                )
            }
        } else {
            _uiState.update {
                it.copy(
                    shapePoints = points,
                    activeMode = null,
                    completedMode = CalcMode.SHAPES,
                    isCalcExpanded = false,
                    isShapeDropped = true,
                    loadedMeasurementName = record.name,
                    loadedMeasurementId = record.id,
                    isReadOnly = true
                )
            }
        }

        if (points.isNotEmpty()) {
            onAction(MapAction.SetCameraTargetBounds(points))
        }
    }

    fun saveMeasurement(
        name: String,
        userId: String,
        areaSqMeters: Double,
        perimeterMeters: Double,
        mapStyleId: String = "satellite_streets",
        thumbnailBase64: String = "",
        onResult: (Boolean, String) -> Unit
    ) {
        viewModelScope.launch {
            val isSessionValid = authRepository.validateSession()
            val activeUserKey = authRepository.currentFirestoreUserKey
            if (!isSessionValid || activeUserKey == null) {
                onResult(false, "Your session has ended. Please sign in again.")
                return@launch
            }

            val currentPoints = getCurrentPoints()
            if (currentPoints.isEmpty()) {
                onResult(false, "No points to save")
                return@launch
            }

            val pointDataList = currentPoints.map { PointData(it.latitude, it.longitude) }
            val center = pointDataList.firstOrNull()

            val record = MeasurementRecord(
                id = _uiState.value.loadedMeasurementId ?: "",
                userId = activeUserKey,
                name = name,
                timestamp = System.currentTimeMillis(),
                areaSqMeters = areaSqMeters,
                perimeterMeters = perimeterMeters,
                centerPoint = center,
                points = pointDataList,
                mapStyleId = mapStyleId,
                thumbnailBase64 = thumbnailBase64
            )

            val isUpdate = !_uiState.value.loadedMeasurementId.isNullOrBlank()
            val result = plotRepository.savePlot(activeUserKey, record)
            if (result.isSuccess) {
                analyticsLogger.logPlotSaved(isUpdate = isUpdate, pointCount = pointDataList.size)
                _uiState.update {
                    it.copy(
                        loadedMeasurementName = null,
                        loadedMeasurementId = null,
                        isReadOnly = false
                    )
                }
                onResult(true, "Saved successfully!")
            } else {
                onResult(false, result.exceptionOrNull()?.message ?: "Failed to save")
            }
        }
    }

    fun onAction(action: MapAction) {
        when (action) {
            is MapAction.SetCurrentUserLocation -> {
                action.location?.let { lastLocationStore.saveLastLocation(it) }
                _uiState.update {
                    it.copy(currentUserLocation = action.location)
                }
            }

            is MapAction.SetCameraTargetBounds -> _uiState.update {
                it.copy(cameraTargetBounds = action.bounds)
            }

            is MapAction.SetSearchedPlace -> _uiState.update {
                it.copy(searchedPlace = action.place)
            }

            is MapAction.SetPendingActionAfterSignIn -> _uiState.update {
                it.copy(pendingActionAfterSignIn = action.pendingAction)
            }

            is MapAction.SetCalcExpanded -> _uiState.update {
                it.copy(isCalcExpanded = action.expanded)
            }

            is MapAction.SetActiveMode -> _uiState.update { it.copy(activeMode = action.mode) }
            is MapAction.SetCompletedMode -> _uiState.update {
                it.copy(completedMode = action.mode)
            }

            is MapAction.SetSelectedShape -> _uiState.update {
                it.copy(selectedShape = action.shape)
            }

            is MapAction.SetIsDrawing -> _uiState.update { it.copy(isDrawing = action.isDrawing) }
            is MapAction.SetShapeDropped -> _uiState.update {
                it.copy(isShapeDropped = action.isDropped)
            }

            is MapAction.SetShowDiscardDialog -> _uiState.update {
                it.copy(showDiscardDialog = action.show)
            }

            is MapAction.SetShowClearDialog -> _uiState.update {
                it.copy(showClearDialog = action.show)
            }

            is MapAction.SetPdfExportOptions -> _uiState.update {
                it.copy(pdfExportOptions = action.options)
            }

            // PIN LOGIC
            is MapAction.AddPinPoint -> _uiState.update { state ->
                val newPins = state.pinPoints + action.point
                state.copy(pinPoints = newPins, redoPinPoints = emptyList())
            }

            is MapAction.UpdatePinPoint -> _uiState.update { state ->
                val newPins = state.pinPoints.toMutableList()
                if (action.index in newPins.indices) {
                    newPins[action.index] = action.point
                }
                state.copy(pinPoints = newPins)
            }

            is MapAction.RemoveLastPinPoint -> _uiState.update { state ->
                if (state.pinPoints.isNotEmpty()) {
                    state.copy(pinPoints = state.pinPoints.dropLast(1))
                } else state
            }

            is MapAction.UndoPin -> _uiState.update { state ->
                if (state.pinPoints.isNotEmpty()) {
                    val last = state.pinPoints.last()
                    state.copy(
                        pinPoints = state.pinPoints.dropLast(1),
                        redoPinPoints = state.redoPinPoints + last
                    )
                } else state
            }

            is MapAction.RedoPin -> _uiState.update { state ->
                if (state.redoPinPoints.isNotEmpty()) {
                    val next = state.redoPinPoints.last()
                    state.copy(
                        pinPoints = state.pinPoints + next,
                        redoPinPoints = state.redoPinPoints.dropLast(1)
                    )
                } else state
            }

            is MapAction.ClearPins -> _uiState.update { state ->
                state.copy(pinPoints = emptyList(), redoPinPoints = emptyList())
            }

            // DRAW LOGIC
            is MapAction.AddDrawPoint -> _uiState.update { state ->
                state.copy(drawPoints = state.drawPoints + action.point)
            }

            is MapAction.SetDrawPoints -> _uiState.update { state ->
                state.copy(drawPoints = action.points)
            }

            is MapAction.CommitDrawPath -> _uiState.update { state ->
                val newHistory = state.drawPointsHistory + listOf(state.drawPoints)
                state.copy(
                    drawPoints = action.newPath,
                    drawPointsHistory = newHistory,
                    redoDrawPointsHistory = emptyList()
                )
            }

            is MapAction.SimplifyDrawPathIfNeeded -> _uiState.update { state ->
                if (state.drawPoints.size > MAX_UNSIMPLIFIED_DRAW_POINTS) {
                    state.copy(drawPoints = MathHelpers.simplifyPath(state.drawPoints, 1.5))
                } else state
            }

            is MapAction.UndoDraw -> _uiState.update { state ->
                if (state.drawPointsHistory.isNotEmpty()) {
                    val last = state.drawPointsHistory.last()
                    state.copy(
                        drawPoints = last,
                        drawPointsHistory = state.drawPointsHistory.dropLast(1),
                        redoDrawPointsHistory = state.redoDrawPointsHistory + listOf(state.drawPoints)
                    )
                } else state
            }

            is MapAction.RedoDraw -> _uiState.update { state ->
                if (state.redoDrawPointsHistory.isNotEmpty()) {
                    val next = state.redoDrawPointsHistory.last()
                    state.copy(
                        drawPoints = next,
                        drawPointsHistory = state.drawPointsHistory + listOf(state.drawPoints),
                        redoDrawPointsHistory = state.redoDrawPointsHistory.dropLast(1)
                    )
                } else state
            }

            is MapAction.ClearDraw -> _uiState.update { state ->
                state.copy(
                    drawPoints = emptyList(),
                    drawPointsHistory = emptyList(),
                    redoDrawPointsHistory = emptyList()
                )
            }

            // SHAPE LOGIC
            is MapAction.SetShapePoints -> _uiState.update { state ->
                state.copy(shapePoints = action.points)
            }

            is MapAction.CommitShapePath -> _uiState.update { state ->
                val newHistory = state.shapePointsHistory + listOf(state.shapePoints)
                state.copy(
                    shapePoints = action.newPath,
                    shapePointsHistory = newHistory,
                    redoShapePointsHistory = emptyList()
                )
            }

            is MapAction.UndoShape -> _uiState.update { state ->
                if (state.shapePointsHistory.isNotEmpty()) {
                    val last = state.shapePointsHistory.last()
                    state.copy(
                        shapePoints = last,
                        shapePointsHistory = state.shapePointsHistory.dropLast(1),
                        redoShapePointsHistory = state.redoShapePointsHistory + listOf(state.shapePoints)
                    )
                } else state
            }

            is MapAction.RedoShape -> _uiState.update { state ->
                if (state.redoShapePointsHistory.isNotEmpty()) {
                    val next = state.redoShapePointsHistory.last()
                    state.copy(
                        shapePoints = next,
                        shapePointsHistory = state.shapePointsHistory + listOf(state.shapePoints),
                        redoShapePointsHistory = state.redoShapePointsHistory.dropLast(1)
                    )
                } else state
            }

            is MapAction.ClearShape -> _uiState.update { state ->
                state.copy(
                    shapePoints = emptyList(),
                    shapePointsHistory = emptyList(),
                    redoShapePointsHistory = emptyList()
                )
            }

            is MapAction.ClearAll -> _uiState.update { state ->
                state.copy(
                    activeMode = null,
                    completedMode = null,
                    isCalcExpanded = false,
                    isShapeDropped = false,
                    isDrawing = false,
                    pinPoints = emptyList(),
                    redoPinPoints = emptyList(),
                    drawPoints = emptyList(),
                    drawPointsHistory = emptyList(),
                    redoDrawPointsHistory = emptyList(),
                    shapePoints = emptyList(),
                    shapePointsHistory = emptyList(),
                    redoShapePointsHistory = emptyList(),
                    loadedMeasurementName = null,
                    loadedMeasurementId = null,
                    isReadOnly = false,
                    pdfExportOptions = state.pdfExportOptions.copy(name = "")
                )
            }

            is MapAction.ExitReadOnly -> _uiState.update { state ->
                state.copy(
                    activeMode = null,
                    completedMode = null,
                    isCalcExpanded = false,
                    isShapeDropped = false,
                    isDrawing = false,
                    shapePoints = emptyList(),
                    loadedMeasurementName = null,
                    loadedMeasurementId = null,
                    isReadOnly = false,
                    pdfExportOptions = state.pdfExportOptions.copy(name = "")
                )
            }
        }
    }
}
