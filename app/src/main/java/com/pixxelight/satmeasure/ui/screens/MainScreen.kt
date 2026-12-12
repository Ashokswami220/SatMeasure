package com.pixxelight.satmeasure.ui.screens

import android.content.res.Configuration
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.google.android.gms.maps.GoogleMap
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.bars.MainTopControls
import com.pixxelight.satmeasure.ui.components.dialogs.ExportPdfDialog
import com.pixxelight.satmeasure.ui.components.dialogs.SaveMeasurementDialog
import com.pixxelight.satmeasure.ui.components.sheets.AppSidebar
import com.pixxelight.satmeasure.ui.components.sheets.MainBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.MainCustomBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.MapStyleBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.getAvailableMapStyles
import com.pixxelight.satmeasure.ui.export.ExportViewModel
import com.pixxelight.satmeasure.ui.map.MapAction
import com.pixxelight.satmeasure.ui.map.MapViewModel
import com.pixxelight.satmeasure.ui.map.SatMapComponent
import com.pixxelight.satmeasure.ui.navigation.SatMesRoutes
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    mapViewModel: MapViewModel,
    authViewModel: AuthViewModel,
    useDarkTheme: Boolean = false,
    exportViewModel: ExportViewModel = viewModel(),
    portraitPeekHeight: Dp = dimensionResource(id = R.dimen.dimen_120),
    portraitExpandedHeightRatio: Float = 0.5f,
    landscapePeekHeight: Dp = dimensionResource(id = R.dimen.dimen_100),
    landscapeExpandedHeightRatio: Float = 0.93f
) {
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val density = LocalDensity.current
    val authState by authViewModel.uiState.collectAsState()
    val mapUiState by mapViewModel.uiState.collectAsState()

    val msgPdfExportedSuccessfully = stringResource(R.string.msg_pdf_exported_successfully)
    val msgFailedToSavePdf = stringResource(R.string.msg_failed_to_save_pdf)
    val msgGeneratingPdf = stringResource(R.string.msg_generating_pdf)
    val msgSignInToSave = stringResource(R.string.msg_sign_in_to_save)

    val (showSaveDialog, setShowSaveDialog) = remember { mutableStateOf(false) }
    val (showExportDialog, setShowExportDialog) = remember { mutableStateOf(false) }

    var currentArea by remember { mutableDoubleStateOf(0.0) }
    var currentPerimeter by remember { mutableDoubleStateOf(0.0) }
    var googleMapRef by remember { mutableStateOf<GoogleMap?>(null) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            exportViewModel.writePendingPdfToUri(uri) { success ->
                Toast.makeText(
                    context,
                    if (success) msgPdfExportedSuccessfully else msgFailedToSavePdf,
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
    }

    var currentMapStyleId by rememberSaveable { mutableStateOf("satellite_streets") }
    var showStyleSheet by remember { mutableStateOf(false) }

    val availableStyles = getAvailableMapStyles()
    val currentStyleOption =
        availableStyles.find { it.id == currentMapStyleId } ?: availableStyles.first()

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val mapBottomPadding =
        if (isLandscape) dimensionResource(id = R.dimen.dimen_50) else portraitPeekHeight
    val mapBottomPaddingPx = with(density) { mapBottomPadding.toPx() }.toInt()

    val insetsModifier = if (isLandscape) {
        Modifier.windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
    } else {
        Modifier
    }

    // Auto-hide top expandable menu when calculating or accessing map; re-show after 1.5s when idle
    var isTopMenuExpanded by remember { mutableStateOf(true) }
    val (lastInteractionTime, setLastInteractionTime) = remember {
        mutableLongStateOf(System.currentTimeMillis())
    }
    val isCalculating = mapUiState.activeMode != null || mapUiState.isCalcExpanded

    LaunchedEffect(isCalculating) {
        if (isCalculating) {
            isTopMenuExpanded = false
        } else {
            setLastInteractionTime(System.currentTimeMillis())
        }
    }

    LaunchedEffect(lastInteractionTime, isCalculating) {
        if (!isCalculating && !isTopMenuExpanded) {
            delay(1500.milliseconds)
            isTopMenuExpanded = true
        }
    }

    val handleMapInteract = {
        setLastInteractionTime(System.currentTimeMillis())
        isTopMenuExpanded = false
    }

    if (showSaveDialog) {
        SaveMeasurementDialog(
            initialName = mapUiState.loadedMeasurementName ?: "",
            onDismiss = { setShowSaveDialog(false) },
            onSave = { name ->
                setShowSaveDialog(false)
                val userId = authState.currentUser?.uid ?: return@SaveMeasurementDialog
                mapViewModel.saveMeasurement(
                    name = name,
                    userId = userId,
                    areaSqMeters = currentArea,
                    perimeterMeters = currentPerimeter
                ) { _, msg ->
                    Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                }
            }
        )
    }

    if (showExportDialog) {
        val currentOptions = mapUiState.pdfExportOptions
        val initialName = mapUiState.loadedMeasurementName ?: currentOptions.name

        ExportPdfDialog(
            initialOptions = currentOptions.copy(name = initialName),
            onDismiss = { setShowExportDialog(false) },
            onExport = { options ->
                mapViewModel.onAction(MapAction.SetPdfExportOptions(options))
                setShowExportDialog(false)
                Toast.makeText(context, msgGeneratingPdf, Toast.LENGTH_SHORT).show()

                exportViewModel.generatePdf(
                    options = options,
                    areaMeters = currentArea,
                    perimeterMeters = currentPerimeter,
                    points = mapViewModel.getCurrentPoints(),
                    googleMap = googleMapRef,
                    bottomPaddingPx = mapBottomPaddingPx,
                    onReadyToSave = { suggestedName ->
                        exportPdfLauncher.launch(suggestedName)
                    },
                    onError = {
                        Toast.makeText(context, msgFailedToSavePdf, Toast.LENGTH_SHORT).show()
                    }
                )
            }
        )
    }

    val onSaveButtonClick = {
        if (authState.currentUser == null) {
            Toast.makeText(context, msgSignInToSave, Toast.LENGTH_SHORT).show()
        } else {
            setShowSaveDialog(true)
        }
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            AppSidebar(
                currentRoute = currentRoute,
                authViewModel = authViewModel,
                onMenuSelect = { route ->
                    scope.launch {
                        drawerState.close()
                        onNavigate(route)
                    }
                }
            )
        }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            if (showStyleSheet) {
                MapStyleBottomSheet(
                    currentStyleId = currentMapStyleId,
                    onStyleSelected = { id ->
                        currentMapStyleId = id
                        showStyleSheet = false
                    },
                    onDismiss = { showStyleSheet = false }
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .then(insetsModifier)
            ) {
                SatMapComponent(
                    modifier = Modifier.fillMaxSize(),
                    currentMapType = currentStyleOption.mapType,
                    useDarkTheme = useDarkTheme,
                    bottomPadding = mapBottomPadding,
                    viewModel = mapViewModel,
                    onGoogleMapReady = { googleMapRef = it },
                    onMapInteract = handleMapInteract,
                    onMeasurementsUpdated = { area, perimeter ->
                        currentArea = area
                        currentPerimeter = perimeter
                    }
                )

                MainTopControls(
                    onMenuClick = { scope.launch { drawerState.open() } },
                    onStyleToggle = { showStyleSheet = true },
                    onSearchClick = { onNavigate(SatMesRoutes.SEARCH) },
                    expanded = isTopMenuExpanded,
                    onExpandedChange = { expanded ->
                        isTopMenuExpanded = expanded
                        if (!expanded) {
                            setLastInteractionTime(System.currentTimeMillis())
                        }
                    }
                )

                MainCustomBottomSheet(
                    modifier = Modifier.align(
                        if (isLandscape) Alignment.BottomStart else Alignment.BottomCenter
                    ),
                    peekHeight = if (isLandscape) landscapePeekHeight else portraitPeekHeight,
                    expandedHeightRatio = if (isLandscape) landscapeExpandedHeightRatio else portraitExpandedHeightRatio,
                    widthRatio = if (isLandscape) 0.5f else 1f
                ) { isAtPeekHeight ->
                    MainBottomSheet(
                        modifier = Modifier.fillMaxSize(),
                        areaMeters = currentArea,
                        perimeterMeters = currentPerimeter,
                        isAtPeekHeight = isAtPeekHeight,
                        onSaveClick = onSaveButtonClick,
                        onExportClick = { setShowExportDialog(true) }
                    )
                }
            }
        }
    }
}
