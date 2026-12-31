package com.pixxelight.satmeasure.ui.map

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Point
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.LocationOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.core.app.ActivityCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.pixxelight.satmeasure.data.notifications.PinPlotNotificationHelper
import com.pixxelight.satmeasure.utils.GlobalToastManager
import com.pixxelight.satmeasure.utils.findActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
import com.pixxelight.satmeasure.ui.map.components.FastMapLocationSource
import com.pixxelight.satmeasure.ui.map.components.LocationTracker
import com.pixxelight.satmeasure.ui.map.components.MapGestureOverlay
import com.pixxelight.satmeasure.ui.map.components.MyLocationButton
import com.pixxelight.satmeasure.ui.map.components.PinsMapOverlay
import com.pixxelight.satmeasure.ui.map.components.SearchedPlaceMapOverlay
import com.pixxelight.satmeasure.ui.map.components.ShapesMapOverlay
import com.pixxelight.satmeasure.ui.map.components.TargetCrosshair
import com.pixxelight.satmeasure.ui.map.components.Toggle3DButton
import com.pixxelight.satmeasure.ui.map.components.requestImmediateLocationFix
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

@OptIn(MapsComposeExperimentalApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SatMapComponent(
    modifier: Modifier = Modifier,
    currentMapType: MapType,
    useDarkTheme: Boolean,
    bottomPadding: Dp = dimensionResource(id = R.dimen.dimen_0),
    viewModel: MapViewModel = hiltViewModel(),
    deferLocationPermissionRequest: Boolean = false,
    onGoogleMapReady: (GoogleMap?) -> Unit = {},
    onMapInteract: () -> Unit = {},
    onMeasurementsUpdated: (area: Double, perimeter: Double) -> Unit = { _, _ -> },
    onCalculateBoundsChanged: (Rect) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val bottomPaddingPx = with(density) { bottomPadding.toPx() }.toDouble()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val windowInfo = LocalWindowInfo.current

    val initialTarget = remember { viewModel.initialCachedLocation?.toLatLng() ?: DEFAULT_LOCATION }
    val initialZoom = remember { if (viewModel.initialCachedLocation != null) 16.2f else 14f }

    val cameraPositionState = rememberCameraPositionState {
        position = CameraPosition.Builder()
            .target(initialTarget)
            .zoom(initialZoom)
            .tilt(0f)
            .bearing(0f)
            .build()
    }

    val uiState by viewModel.uiState.collectAsState()
    var googleMap by remember { mutableStateOf<GoogleMap?>(null) }
    var isMapLoaded by remember { mutableStateOf(false) }
    var is3DMode by rememberSaveable { mutableStateOf(false) }
    var hasAutoFlownToInitialLocation by rememberSaveable { mutableStateOf(false) }
    var hasRequestedInitialPermission by rememberSaveable { mutableStateOf(false) }
    val fastLocationSource = remember { FastMapLocationSource() }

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
    var isLocationPromptSettled by rememberSaveable { mutableStateOf(hasLocationPermission) }
    var showLocationSettingsSheet by remember { mutableStateOf(false) }
    var manualLocationPromptStartMs by remember { mutableStateOf(0L) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val grantedNow =
                    ContextCompat.checkSelfPermission(
                        context, Manifest.permission.ACCESS_FINE_LOCATION
                    ) == PackageManager.PERMISSION_GRANTED ||
                        ContextCompat.checkSelfPermission(
                            context, Manifest.permission.ACCESS_COARSE_LOCATION
                        ) == PackageManager.PERMISSION_GRANTED
                hasLocationPermission = grantedNow
                if (grantedNow) {
                    isLocationPromptSettled = true
                    showLocationSettingsSheet = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        // Only mark asked once the OS permission dialog actually ran and returned a result
        context.getSharedPreferences("satmeasure_ui_cache", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("notif_perm_asked_v2", true)
            .apply()
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val granted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        context.getSharedPreferences("satmeasure_ui_cache", Context.MODE_PRIVATE)
            .edit()
            .putBoolean("loc_perm_asked_v1", true)
            .apply()
        hasLocationPermission = granted
        isLocationPromptSettled = true
        if (!granted) {
            val elapsedMs = System.currentTimeMillis() - manualLocationPromptStartMs
            val wasManualTapSuppressedByOs =
                manualLocationPromptStartMs > 0L && elapsedMs in 0L..250L
            manualLocationPromptStartMs = 0L
            pendingFlyToUserLocation = false
            if (wasManualTapSuppressedByOs) {
                // Android permanently blocked the system prompt — show our clean Settings sheet instead
                showLocationSettingsSheet = true
            }
        } else {
            manualLocationPromptStartMs = 0L
        }
    }

    // Step 1: Automatically request location permission once on first open (after home guide finishes)
    // so the blue puck appears and the map auto-flies to the user's location without manual tap.
    LaunchedEffect(hasLocationPermission, deferLocationPermissionRequest, hasRequestedInitialPermission) {
        if (hasLocationPermission) {
            isLocationPromptSettled = true
        } else if (!deferLocationPermissionRequest && !hasRequestedInitialPermission) {
            hasRequestedInitialPermission = true
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
                )
            )
        }
    }

    // Step 2: Sequentially request Android 13+ notification permission right after location prompt settles
    // (avoids Android dropping a concurrent second RequestPermission dialog).
    LaunchedEffect(isLocationPromptSettled, deferLocationPermissionRequest) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            isLocationPromptSettled &&
            !deferLocationPermissionRequest &&
            !PinPlotNotificationHelper.hasNotificationPermission(context)
        ) {
            val prefs = context.getSharedPreferences("satmeasure_ui_cache", Context.MODE_PRIVATE)
            if (!prefs.getBoolean("notif_perm_asked_v2", false)) {
                delay(350.milliseconds)
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LocationTracker(
        hasLocationPermission = hasLocationPermission,
        locationSource = fastLocationSource,
        onLocationUpdated = { point ->
            viewModel.onAction(MapAction.SetCurrentUserLocation(point))
        }
    )

    // On initial app open, smoothly fly to the user's live GPS location once the map is loaded
    // (unless they already moved the map, opened a shared/saved plot, or searched a place).
    // Uses scope.launch so a refined GPS update arriving mid-flight cannot cancel the animation.
    LaunchedEffect(isMapLoaded, uiState.currentUserLocation) {
        val loc = uiState.currentUserLocation
        if (isMapLoaded &&
            loc != null &&
            !hasAutoFlownToInitialLocation &&
            uiState.cameraTargetBounds.isNullOrEmpty() &&
            uiState.loadedMeasurementId == null &&
            uiState.searchedPlace == null
        ) {
            hasAutoFlownToInitialLocation = true
            scope.launch {
                cameraPositionState.animate(
                    update = CameraUpdateFactory.newLatLngZoom(loc.toLatLng(), 16.5f),
                    durationMs = 800
                )
            }
        }
    }

    // Fly to user's location right after they grant permission via the My Location button
    LaunchedEffect(pendingFlyToUserLocation, uiState.currentUserLocation) {
        val loc = uiState.currentUserLocation
        if (pendingFlyToUserLocation && loc != null) {
            pendingFlyToUserLocation = false
            hasAutoFlownToInitialLocation = true
            cameraPositionState.animate(
                CameraUpdateFactory.newLatLngZoom(loc.toLatLng(), 16.5f)
            )
        }
    }

    // Fly camera when search result / coordinates / saved plot sets target bounds
    val cameraTargetBounds = uiState.cameraTargetBounds
    LaunchedEffect(cameraTargetBounds, googleMap) {
        if (!cameraTargetBounds.isNullOrEmpty() && googleMap != null) {
            hasAutoFlownToInitialLocation = true
            delay(300.milliseconds)
            try {
                if (cameraTargetBounds.size == 1) {
                    cameraPositionState.animate(
                        CameraUpdateFactory.newLatLngZoom(cameraTargetBounds.first().toLatLng(), 18.5f)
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
                    CameraUpdateFactory.newLatLngZoom(LatLng(centerLat, centerLng), 18.5f)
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

    // Collapse menus when user manually pans/zooms the map, and reset the 1.5s re-show timer when done
    var wasGestureMoving by remember { mutableStateOf(false) }
    LaunchedEffect(cameraPositionState.isMoving, cameraPositionState.cameraMoveStartedReason) {
        if (cameraPositionState.isMoving &&
            cameraPositionState.cameraMoveStartedReason == CameraMoveStartedReason.GESTURE
        ) {
            hasAutoFlownToInitialLocation = true
            wasGestureMoving = true
            if (uiState.activeMode == null && uiState.completedMode == null) {
                viewModel.onAction(MapAction.SetCalcExpanded(false))
            }
            onMapInteract()
        } else if (!cameraPositionState.isMoving && wasGestureMoving) {
            wasGestureMoving = false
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
            locationSource = fastLocationSource,
            contentPadding = PaddingValues(bottom = bottomPadding),
            mapColorScheme = if (useDarkTheme) ComposeMapColorScheme.DARK else ComposeMapColorScheme.LIGHT,
            onMapLoaded = { isMapLoaded = true },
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
                pinPoints = pinPoints,
                isActivelyPlacing = activeMode == CalcMode.PINS,
                previewTarget = if (activeMode == CalcMode.PINS) {
                    connectTargetPoint?.toLatLng() ?: cameraTarget
                } else {
                    null
                }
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

            SearchedPlaceMapOverlay(
                context = context,
                searchedPlace = uiState.searchedPlace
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

        // 3.5 SEARCHED PLACE DISMISSIBLE CHIP
        AnimatedVisibility(
            visible = uiState.searchedPlace != null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(top = dimensionResource(id = R.dimen.text_lg))
        ) {
            uiState.searchedPlace?.let { place ->
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.95f),
                    shadowElevation = 4.dp,
                    modifier = Modifier.widthIn(max = 220.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(start = 10.dp, end = 4.dp, top = 4.dp, bottom = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.LocationOn,
                            contentDescription = null,
                            tint = Color(0xFFEA4335),
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = place.name,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        IconButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                viewModel.onAction(MapAction.SetSearchedPlace(null))
                            },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = stringResource(id = R.string.cd_clear_search_pin),
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }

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
                bearingProvider = { cameraPositionState.position.bearing },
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
                        val prefs = context.getSharedPreferences(
                            "satmeasure_ui_cache",
                            Context.MODE_PRIVATE
                        )
                        val wasAskedBefore = prefs.getBoolean("loc_perm_asked_v1", false)
                        val activity = context.findActivity()
                        val shouldShowRationale = activity != null && (
                            ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.ACCESS_FINE_LOCATION
                            ) || ActivityCompat.shouldShowRequestPermissionRationale(
                                activity,
                                Manifest.permission.ACCESS_COARSE_LOCATION
                            )
                        )
                        if (!wasAskedBefore || shouldShowRationale) {
                            // Android can still display the native system permission dialog
                            pendingFlyToUserLocation = true
                            manualLocationPromptStartMs = System.currentTimeMillis()
                            locationPermissionLauncher.launch(
                                arrayOf(
                                    Manifest.permission.ACCESS_FINE_LOCATION,
                                    Manifest.permission.ACCESS_COARSE_LOCATION
                                )
                            )
                        } else {
                            // Permanently denied in Android — open our custom Bottom Sheet to Settings
                            showLocationSettingsSheet = true
                        }
                    } else {
                        val locationManager =
                            context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
                        val isGpsOn = locationManager?.let {
                            androidx.core.location.LocationManagerCompat.isLocationEnabled(it)
                        } ?: true
                        if (!isGpsOn) {
                            GlobalToastManager.showToast(
                                message = context.getString(R.string.msg_enable_location_services),
                                icon = Icons.Default.LocationOff
                            )
                        } else {
                            val known = uiState.currentUserLocation
                            if (known != null) {
                                scope.launch {
                                    cameraPositionState.animate(
                                        CameraUpdateFactory.newLatLngZoom(known.toLatLng(), 17.5f)
                                    )
                                }
                            } else {
                                pendingFlyToUserLocation = true
                                requestImmediateLocationFix(
                                    context = context,
                                    onLocation = { loc -> fastLocationSource.pushLocation(loc) }
                                ) { fresh ->
                                    if (fresh != null) {
                                        viewModel.onAction(MapAction.SetCurrentUserLocation(fresh))
                                    }
                                }
                            }
                        }
                    }
                }
            )

            Box(
                modifier = Modifier.onGloballyPositioned { coords ->
                    onCalculateBoundsChanged(coords.boundsInRoot())
                }
            ) {
                CalculateAreaOverlay(
                    isExpanded = isCalcExpanded,
                    onExpandToggle = {
                        onMapInteract()
                        viewModel.onAction(MapAction.SetCalcExpanded(!isCalcExpanded))
                    },
                    activeMode = activeMode,
                    onActiveModeChange = {
                        onMapInteract()
                        viewModel.onAction(MapAction.SetActiveMode(it))
                    },
                    completedMode = completedMode,
                    onCompletedModeChange = {
                        onMapInteract()
                        viewModel.onAction(MapAction.SetCompletedMode(it))
                    },
                    onClearAll = {
                        onMapInteract()
                        handleClearAll()
                    },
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
                        if (connectTargetIndex == 1) {
                            // Close the polygon cleanly back to Pin 1 without dropping a duplicate pin over Pin 1
                            viewModel.onAction(MapAction.SetCompletedMode(CalcMode.PINS))
                            viewModel.onAction(MapAction.SetActiveMode(null))
                        } else {
                            connectTargetPoint?.let { pt ->
                                viewModel.onAction(MapAction.AddPinPoint(pt))
                            }
                        }
                    },
                    onBackRequest = handleBackRequest,
                    hasDrawing = drawPoints.isNotEmpty(),
                    isReadOnly = uiState.isReadOnly,
                    onDoneReadOnly = { viewModel.onAction(MapAction.ExitReadOnly) }
                )
            }
        }

        if (showLocationSettingsSheet) {
            LocationPermissionBottomSheet(
                onOpenSettings = {
                    showLocationSettingsSheet = false
                    pendingFlyToUserLocation = true
                    runCatching {
                        val intent = Intent(
                            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)
                        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        context.startActivity(intent)
                    }
                },
                onDismiss = { showLocationSettingsSheet = false }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LocationPermissionBottomSheet(
    onOpenSettings: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 24.dp)
                .padding(top = 4.dp, bottom = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = stringResource(id = R.string.sheet_title_location_permission),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                text = stringResource(id = R.string.sheet_desc_location_permission),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(22.dp))

            Button(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onOpenSettings()
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.action_open_settings),
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            OutlinedButton(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                ),
                colors = ButtonDefaults.outlinedButtonColors(
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.action_cancel),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}
