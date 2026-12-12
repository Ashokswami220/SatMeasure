package com.pixxelight.satmeasure.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Point
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.unit.Dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.google.maps.android.compose.CameraMoveStartedReason
import com.google.maps.android.compose.ComposeMapColorScheme
import com.google.maps.android.compose.GoogleMap
import com.google.maps.android.compose.MapEffect
import com.google.maps.android.compose.MapProperties
import com.google.maps.android.compose.MapType
import com.google.maps.android.compose.MapUiSettings
import com.google.maps.android.compose.MapsComposeExperimentalApi
import com.google.maps.android.compose.rememberCameraPositionState
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.domain.geo.MathHelpers
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.calculate.CalculateAreaOverlay
import com.pixxelight.satmeasure.ui.components.dialogs.ClearWarningDialog
import com.pixxelight.satmeasure.ui.components.dialogs.DiscardWarningDialog
import com.pixxelight.satmeasure.ui.map.components.CompassButton
import com.pixxelight.satmeasure.ui.map.components.DrawMapOverlay
import com.pixxelight.satmeasure.ui.map.components.LocationTracker
import com.pixxelight.satmeasure.ui.map.components.MapGestureOverlay
import com.pixxelight.satmeasure.ui.map.components.MyLocationButton
import com.pixxelight.satmeasure.ui.map.components.PinsMapOverlay
import com.pixxelight.satmeasure.ui.map.components.ShapesMapOverlay
import com.pixxelight.satmeasure.ui.map.components.TargetCrosshair
import com.pixxelight.satmeasure.ui.map.components.Toggle3DButton
import com.pixxelight.satmeasure.ui.map.components.toGeoPoint
import com.pixxelight.satmeasure.ui.map.components.toLatLng
import com.pixxelight.satmeasure.ui.map.models.CalcMode
import com.pixxelight.satmeasure.ui.map.models.ShapeType
import com.pixxelight.satmeasure.utils.HapticHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt
import kotlin.math.sqrt
import kotlin.time.Duration.Companion.milliseconds

private val DEFAULT_LOCATION = LatLng(28.5355, 77.3910)

@OptIn(MapsComposeExperimentalApi::class)
@Composable
fun SatMapComponent(
    modifier: Modifier = Modifier,
    currentMapType: MapType,
    useDarkTheme: Boolean,
    bottomPadding: Dp = dimensionResource(id = R.dimen.dimen_0),
    viewModel: MapViewModel = viewModel(),
    onGoogleMapReady: (GoogleMap?) -> Unit = {},
    onMapInteract: () -> Unit = {},
    onMeasurementsUpdated: (area: Double, perimeter: Double) -> Unit = { _, _ -> },
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val bottomPaddingPx = with(density) { bottomPadding.toPx() }.toDouble()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val windowInfo = LocalWindowInfo.current

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.Builder()
            .target(DEFAULT_LOCATION)
            .zoom(14f)
            .tilt(0f)
            .bearing(0f)
            .build()
    }

    val uiState by viewModel.uiState.collectAsState()
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    var is3DMode by rememberSaveable { mutableStateOf(false) }

    var hasLocationPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED ||
                ContextCompat.checkSelfPermission(
                    context, Manifest.permission.ACCESS_COARSE_LOCATION
                ) == PackageManager.PERMISSION_GRANTED
        )
    }
    var pendingFlyToUserLocation by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        hasLocationPermission = granted
        if (!granted) pendingFlyToUserLocation = false
    }

    LocationTracker(
        hasLocationPermission = hasLocationPermission,
        onLocationUpdated = { point ->
            viewModel.onAction(MapAction.SetCurrentUserLocation(point))
        }
    )

    // Fly to user's location right after they grant permission via the My Location button
    LaunchedEffect(pendingFlyToUserLocation, uiState.currentUserLocation) {
        val loc = uiState.currentUserLocation
        if (pendingFlyToUserLocation && loc != null) {
            pendingFlyToUserLocation = false
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(loc.toLatLng(), 16.5f)
            )
        }
    }

    // Fly camera when search result / coordinates / saved plot sets target bounds
    val cameraTargetBounds = uiState.cameraTargetBounds
    LaunchedEffect(cameraTargetBounds, googleMap) {
        if (!cameraTargetBounds.isNullOrEmpty() && googleMap != null) {
            delay(350.milliseconds)
            try {
                if (cameraTargetBounds.size == 1) {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(cameraTargetBounds.first().toLatLng(), 16.5f)
                    )
                } else {
                    val builder = LatLngBounds.Builder()
                    cameraTargetBounds.forEach { builder.include(it.toLatLng()) }
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngBounds(builder.build(), 120)
                    )
                }
            } catch (_: Exception) {
                val centerLat = cameraTargetBounds.map { it.latitude }.average()
                val centerLng = cameraTargetBounds.map { it.longitude }.average()
                cameraPositionState.animate(
                    CameraUpdateFactory.newLatLngZoom(LatLng(centerLat, centerLng), 16f)
                )
            }
            viewModel.onAction(MapAction.SetCameraTargetBounds(null))
        }
    }

    // 2D / 3D tilt animation
    var previous3DMode by remember { mutableStateOf(is3DMode) }
    LaunchedEffect(is3DMode) {
        if (previous3DMode != is3DMode) {
            previous3DMode = is3DMode
            val current = cameraPositionState.position
            val updated = CameraPosition.Builder(current)
                .tilt(if (is3DMode) 60f else 0f)
                .build()
            cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(updated))
        }
    }

    // Collapse menus when user manually pans/zooms the map
    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            if (uiState.activeMode == null && uiState.completedMode == null) {
                viewModel.onAction(MapAction.SetCalcExpanded(false))
            }
            onMapInteract()
        }
    }

    val isCalcExpanded = uiState.isCalcExpanded
    val activeMode = uiState.activeMode
    val completedMode = uiState.completedMode
    val selectedShape = uiState.selectedShape
    val isDrawing = uiState.isDrawing
    val isShapeDropped = uiState.isShapeDropped
    val showDiscardDialog = uiState.showDiscardDialog
    val showClearDialog = uiState.showClearDialog

    val pinPoints = uiState.pinPoints
    val drawPoints = uiState.drawPoints
    val drawPointsHistory = uiState.drawPointsHistory
    val redoDrawPointsHistory = uiState.redoDrawPointsHistory
    val shapePoints = uiState.shapePoints
    val shapePointsHistory = uiState.shapePointsHistory
    val redoShapePointsHistory = uiState.redoShapePointsHistory

    // Auto-calculate measurements whenever points or modes change
    LaunchedEffect(activeMode, completedMode, pinPoints, shapePoints, drawPoints) {
        val mode = activeMode ?: completedMode
        val pointsToMeasure = when (mode) {
            CalcMode.PINS -> pinPoints
            CalcMode.SHAPES -> shapePoints
            CalcMode.DRAW -> drawPoints
            else -> emptyList()
        }
        val (area, perimeter) = MathHelpers.calculatePolygonMeasurements(pointsToMeasure)
        onMeasurementsUpdated(area, perimeter)
    }

    val hasActiveCalculationData =
        pinPoints.isNotEmpty() || drawPoints.isNotEmpty() || isShapeDropped

    val handleBackRequest = {
        if (hasActiveCalculationData) {
            viewModel.onAction(MapAction.SetShowDiscardDialog(true))
        } else {
            viewModel.onAction(MapAction.SetActiveMode(null))
        }
    }

    BackHandler(enabled = activeMode != null) {
        handleBackRequest()
    }

    if (showDiscardDialog) {
        DiscardWarningDialog(
            onDismiss = { viewModel.onAction(MapAction.SetShowDiscardDialog(false)) },
            onConfirm = {
                viewModel.onAction(MapAction.SetShowDiscardDialog(false))
                viewModel.onAction(MapAction.ClearAll)
            }
        )
    }

    if (showClearDialog) {
        ClearWarningDialog(
            onDismiss = { viewModel.onAction(MapAction.SetShowClearDialog(false)) },
            onConfirm = {
                viewModel.onAction(MapAction.SetShowClearDialog(false))
                viewModel.onAction(MapAction.ClearAll)
            }
        )
    }

    val handleClearAll: () -> Unit = {
        if (hasActiveCalculationData) {
            viewModel.onAction(MapAction.SetShowClearDialog(true))
        } else {
            viewModel.onAction(MapAction.SetCompletedMode(null))
            viewModel.onAction(MapAction.SetCalcExpanded(false))
            viewModel.onAction(MapAction.SetActiveMode(null))
        }
    }

    val handleDropShape: () -> Unit = {
        viewModel.onAction(MapAction.SetShapeDropped(true))
        val sw = windowInfo.containerSize.width.toDouble()
        val sh = (windowInfo.containerSize.height.toDouble() - bottomPaddingPx).coerceAtLeast(1.0)
        val map = googleMap
        if (map != null) {
            val projection = map.projection
            val nwCoordinates = projection.fromScreenLocation(
                Point((sw * 0.25).roundToInt(), (sh * 0.45).roundToInt())
            ).toGeoPoint()
            val seCoordinates = projection.fromScreenLocation(
                Point((sw * 0.75).roundToInt(), (sh * 0.55).roundToInt())
            ).toGeoPoint()

            val c = GeoPoint(
                latitude = (nwCoordinates.latitude + seCoordinates.latitude) / 2.0,
                longitude = (nwCoordinates.longitude + seCoordinates.longitude) / 2.0
            )
            val multiplier = if (sw > sh) 0.55 else 1.25
            val offsetMeters = MathHelpers.distanceInMeters(
                c, GeoPoint(c.latitude, seCoordinates.longitude)
            ) * multiplier

            val newShape = when (selectedShape) {
                ShapeType.TRIANGLE -> listOf(
                    MathHelpers.destinationPoint(c, offsetMeters, 0.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 120.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 240.0)
                )

                ShapeType.SQUARE -> listOf(
                    MathHelpers.destinationPoint(c, offsetMeters, 315.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 45.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 135.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 225.0)
                )

                ShapeType.HEXAGON -> listOf(
                    MathHelpers.destinationPoint(c, offsetMeters, 30.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 90.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 150.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 210.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 270.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 330.0)
                )

                ShapeType.CIRCLE -> listOf(
                    MathHelpers.destinationPoint(c, offsetMeters, 0.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 90.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 180.0),
                    MathHelpers.destinationPoint(c, offsetMeters, 270.0)
                )
            }
            viewModel.onAction(MapAction.SetShapePoints(newShape))
        }
    }

    // Pins mode: detect when the center crosshair is close enough to snap/connect to an earlier pin
    val cameraTarget = cameraPositionState.position.target
    var connectTargetIndex by remember { mutableStateOf<Int?>(null) }
    var connectTargetPoint by remember { mutableStateOf<GeoPoint?>(null) }

    LaunchedEffect(cameraTarget, pinPoints, googleMap, activeMode) {
        val map = googleMap
        if (activeMode == CalcMode.PINS && pinPoints.size >= 3 && map != null) {
            val projection = map.projection
            val centerPixel = projection.toScreenLocation(cameraTarget)
            val nearest = pinPoints.withIndex().minByOrNull { (_, pt) ->
                val pointPixel = projection.toScreenLocation(pt.toLatLng())
                val dx = (centerPixel.x - pointPixel.x).toDouble()
                val dy = (centerPixel.y - pointPixel.y).toDouble()
                sqrt(dx * dx + dy * dy)
            }
            if (nearest != null) {
                val pointPixel = projection.toScreenLocation(nearest.value.toLatLng())
                val dx = (centerPixel.x - pointPixel.x).toDouble()
                val dy = (centerPixel.y - pointPixel.y).toDouble()
                val dist = sqrt(dx * dx + dy * dy)
                if (dist < 150.0 && nearest.index < pinPoints.size - 2) {
                    connectTargetIndex = nearest.index + 1
                    connectTargetPoint = nearest.value
                } else {
                    connectTargetIndex = null
                    connectTargetPoint = null
                }
            } else {
                connectTargetIndex = null
                connectTargetPoint = null
            }
        } else {
            connectTargetIndex = null
            connectTargetPoint = null
        }
    }

    val isDrawingLocked = activeMode == CalcMode.DRAW && isDrawing
    val mapProperties = remember(currentMapType, hasLocationPermission, is3DMode) {
        MapProperties(
            mapType = currentMapType,
            isMyLocationEnabled = hasLocationPermission,
            isBuildingEnabled = is3DMode,
            maxZoomPreference = 21f
        )
    }
    val mapUiSettings = remember(isDrawingLocked) {
        MapUiSettings(
            compassEnabled = false,
            myLocationButtonEnabled = false,
            zoomControlsEnabled = false,
            mapToolbarEnabled = false,
            scrollGesturesEnabled = !isDrawingLocked,
            zoomGesturesEnabled = !isDrawingLocked,
            rotationGesturesEnabled = !isDrawingLocked,
            tiltGesturesEnabled = !isDrawingLocked
        )
    }

    Box(modifier = modifier.fillMaxSize()) {
        // 1. GOOGLE MAP LAYER
        GoogleMap(
            modifier = Modifier.fillMaxSize(),
            cameraPositionState = cameraPositionState,
            properties = mapProperties,
            uiSettings = mapUiSettings,
            contentPadding = PaddingValues(bottom = bottomPadding),
            mapColorScheme = if (useDarkTheme) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
            onMapClick = {
                if (activeMode == null && completedMode == null) {
                    viewModel.onAction(MapAction.SetCalcExpanded(false))
                }
                onMapInteract()
            }
        ) {
            MapEffect(Unit) { map ->
                googleMap = map
                onGoogleMapReady(map)
            }

            PinsMapOverlay(
                context = context,
                pinPoints = pinPoints
            )

            DrawMapOverlay(
                drawPoints = drawPoints
            )

            ShapesMapOverlay(
                context = context,
                shapePoints = shapePoints,
                selectedShape = selectedShape,
                isShapeDropped = isShapeDropped,
                showEditHandles = activeMode == CalcMode.SHAPES
            )
        }

        // 2. NATIVE GESTURE OVERLAY (for Draw strokes & Shape node drag/rotate/resize)
        MapGestureOverlay(
            googleMap = googleMap,
            activeMode = activeMode,
            isDrawing = isDrawing,
            isShapeDropped = isShapeDropped,
            selectedShape = selectedShape,
            drawPoints = drawPoints,
            shapePoints = shapePoints,
            onCommitDrawPath = { path -> viewModel.onAction(MapAction.CommitDrawPath(path)) },
            onAddDrawPoint = { pt -> viewModel.onAction(MapAction.AddDrawPoint(pt)) },
            onDrawStrokeEnd = { viewModel.onAction(MapAction.SimplifyDrawPathIfNeeded) },
            onCommitShapePath = { path -> viewModel.onAction(MapAction.CommitShapePath(path)) },
            onUpdateShapePoints = { pts -> viewModel.onAction(MapAction.SetShapePoints(pts)) },
            onMapInteract = onMapInteract
        )

        // 3. TARGET CROSSHAIR (PINS MODE)
        TargetCrosshair(
            visible = activeMode == CalcMode.PINS,
            modifier = Modifier
                .align(Alignment.Center)
                .offset(y = -(bottomPadding / 2))
        )

        // 4. FLOATING CONTROLS + CALCULATE OVERLAY
        val controlsBottomPadding =
            if (isLandscape) dimensionResource(id = R.dimen.spacing_md)
            else bottomPadding + dimensionResource(id = R.dimen.text_lg)
        val controlSpacing =
            if (isLandscape) dimensionResource(id = R.dimen.text_sm)
            else dimensionResource(id = R.dimen.text_lg)

        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(
                    bottom = controlsBottomPadding,
                    end = dimensionResource(id = R.dimen.spacing_md)
                ),
            verticalArrangement = Arrangement.spacedBy(controlSpacing),
            horizontalAlignment = Alignment.End
        ) {
            CompassButton(
                currentBearing = cameraPositionState.position.bearing,
                onResetNorth = {
                    scope.launch {
                        val updated = CameraPosition.Builder(cameraPositionState.position)
                            .bearing(0f)
                            .build()
                        cameraPositionState.animate(CameraUpdateFactory.newCameraPosition(updated))
                    }
                }
            )

            Toggle3DButton(
                is3DMode = is3DMode,
                onToggle = {
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    is3DMode = !is3DMode
                }
            )

            MyLocationButton(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    if (!hasLocationPermission) {
                        pendingFlyToUserLocation = true
                        locationPermissionLauncher.launch(
                            arrayOf(
                                Manifest.permission.ACCESS_FINE_LOCATION,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                    } else {
                        uiState.currentUserLocation?.let { loc ->
                            scope.launch {
                                cameraPositionState.animate(
                                    CameraUpdateFactory.newLatLngZoom(loc.toLatLng(), 16.5f)
                                )
                            }
                        } ?: run {
                            pendingFlyToUserLocation = true
                        }
                    }
                }
            )

            CalculateAreaOverlay(
                isExpanded = isCalcExpanded,
                onExpandToggle = {
                    viewModel.onAction(MapAction.SetCalcExpanded(!isCalcExpanded))
                },
                activeMode = activeMode,
                onActiveModeChange = { viewModel.onAction(MapAction.SetActiveMode(it)) },
                completedMode = completedMode,
                onCompletedModeChange = { viewModel.onAction(MapAction.SetCompletedMode(it)) },
                onClearAll = handleClearAll,
                selectedShape = selectedShape,
                onSelectedShapeChange = { viewModel.onAction(MapAction.SetSelectedShape(it)) },
                isShapeDropped = isShapeDropped,
                onDropShape = handleDropShape,
                onClearShape = {
                    viewModel.onAction(MapAction.SetShapeDropped(false))
                    viewModel.onAction(MapAction.SetShapePoints(emptyList()))
                    viewModel.onAction(MapAction.ClearShape)
                },
                onUndoShape = { viewModel.onAction(MapAction.UndoShape) },
                onRedoShape = { viewModel.onAction(MapAction.RedoShape) },
                canUndoShape = shapePointsHistory.isNotEmpty(),
                canRedoShape = redoShapePointsHistory.isNotEmpty(),
                isDrawing = isDrawing,
                onToggleDrawing = { viewModel.onAction(MapAction.SetIsDrawing(!isDrawing)) },
                onClearDrawing = { viewModel.onAction(MapAction.ClearDraw) },
                onUndoDraw = { viewModel.onAction(MapAction.UndoDraw) },
                onRedoDraw = { viewModel.onAction(MapAction.RedoDraw) },
                canUndoDraw = drawPointsHistory.isNotEmpty(),
                canRedoDraw = redoDrawPointsHistory.isNotEmpty(),
                onClearPins = { viewModel.onAction(MapAction.ClearPins) },
                hasPins = pinPoints.isNotEmpty(),
                onUndoPin = { viewModel.onAction(MapAction.UndoPin) },
                onRedoPin = { viewModel.onAction(MapAction.RedoPin) },
                onDropPin = {
                    val target = cameraPositionState.position.target.toGeoPoint()
                    viewModel.onAction(MapAction.AddPinPoint(target))
                },
                connectTargetIndex = connectTargetIndex,
                onConnect = {
                    connectTargetPoint?.let { pt ->
                        viewModel.onAction(MapAction.AddPinPoint(pt))
                    }
                },
                onBackRequest = handleBackRequest,
                hasDrawing = drawPoints.isNotEmpty(),
                isReadOnly = uiState.isReadOnly,
                onDoneReadOnly = { viewModel.onAction(MapAction.ExitReadOnly) }
            )
        }
    }
}
