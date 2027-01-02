package com.pixxelight.satmeasure.ui.screens

import android.app.Activity
import android.content.res.Configuration
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.util.Base64
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PictureAsPdf
import com.pixxelight.satmeasure.ui.paywall.PaywallPlanOption
import com.pixxelight.satmeasure.utils.GlobalToastManager
import com.pixxelight.satmeasure.utils.PendingDeepOpenBus
import com.pixxelight.satmeasure.utils.SearchFocusTarget
import com.pixxelight.satmeasure.utils.SettingsSheetTarget
import com.pixxelight.satmeasure.utils.TopBannerActionType
import com.pixxelight.satmeasure.utils.TopBannerAudience
import com.pixxelight.satmeasure.utils.TopBannerCatalog
import com.pixxelight.satmeasure.utils.TopBannerIconKey
import androidx.core.graphics.scale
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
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
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.google.android.gms.maps.GoogleMap
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.ads.AdPlacement
import com.pixxelight.satmeasure.data.ads.RewardedAdOutcome
import com.pixxelight.satmeasure.domain.model.QuotaDecision
import com.pixxelight.satmeasure.domain.notifications.AutoBannerDecision
import com.pixxelight.satmeasure.domain.notifications.AutoBannerDecisionEngine
import com.pixxelight.satmeasure.data.auth.firestoreUserKey
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.HomeGuideOverlay
import com.pixxelight.satmeasure.ui.components.HomeGuideTarget
import com.pixxelight.satmeasure.ui.components.bars.MainTopControls
import com.pixxelight.satmeasure.ui.components.dialogs.ExportPdfDialog
import com.pixxelight.satmeasure.ui.components.dialogs.GoogleSignInGateDialog
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.ui.components.dialogs.QuotaLimitDialog
import com.pixxelight.satmeasure.ui.components.dialogs.QuotaLimitType
import com.pixxelight.satmeasure.ui.components.dialogs.SaveMeasurementDialog
import com.pixxelight.satmeasure.ui.components.sheets.AppSidebar
import com.pixxelight.satmeasure.ui.components.sheets.MainBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.MainCustomBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.MapStyleBottomSheet
import com.pixxelight.satmeasure.ui.components.sheets.getAvailableMapStyles
import com.pixxelight.satmeasure.ui.export.ExportViewModel
import com.pixxelight.satmeasure.ui.map.MapAction
import com.pixxelight.satmeasure.ui.map.MapViewModel
import com.pixxelight.satmeasure.ui.map.PendingMapAction
import com.pixxelight.satmeasure.ui.map.SatMapComponent
import com.pixxelight.satmeasure.ui.navigation.SatMesRoutes
import com.pixxelight.satmeasure.utils.findActivity
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.time.Duration.Companion.milliseconds

private data class QuotaDialogPayload(
    val type: QuotaLimitType,
    val currentCount: Int,
    val limit: Int
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    currentRoute: String,
    onNavigate: (String) -> Unit,
    mapViewModel: MapViewModel,
    authViewModel: AuthViewModel,
    useDarkTheme: Boolean = false,
    exportViewModel: ExportViewModel = hiltViewModel(),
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
    val entitlementState by mapViewModel.entitlementState.collectAsState()
    val isLoadingAd by mapViewModel.isLoadingAd.collectAsState()

    val msgPdfExportedSuccessfully = stringResource(R.string.msg_pdf_exported_successfully)
    val msgFailedToSavePdf = stringResource(R.string.msg_failed_to_save_pdf)
    val msgGeneratingPdf = stringResource(R.string.msg_generating_pdf)
    val msgAdIncomplete = stringResource(R.string.msg_ad_watch_incomplete)
    val msgAdUnavailableGrace = stringResource(R.string.msg_ad_unavailable_grace)

    // Preload rewarded ads when the map opens so quota unlocks feel instant
    LaunchedEffect(Unit) {
        mapViewModel.preloadRewardedAds()
    }

    // Keep FCM audience topics (all_users / free_users / pro_users), Prepaid Yearly expiry
    // reminders, and Monthly Free PDF quota refresh reminders in sync with entitlement state.
    LaunchedEffect(
        entitlementState.isPro,
        entitlementState.plan,
        entitlementState.proExpiresAtMillis,
        entitlementState.monthlyPdfCount,
        entitlementState.currentIstMonth
    ) {
        mapViewModel.syncNotifications(entitlementState)
    }

    val (showSaveDialog, setShowSaveDialog) = remember { mutableStateOf(false) }
    val (showExportDialog, setShowExportDialog) = remember { mutableStateOf(false) }
    var quotaDialog by remember { mutableStateOf<QuotaDialogPayload?>(null) }
    var showNoInternetForAdDialog by remember { mutableStateOf(false) }

    var currentArea by remember { mutableDoubleStateOf(0.0) }
    var currentPerimeter by remember { mutableDoubleStateOf(0.0) }
    var googleMapRef by remember { mutableStateOf<GoogleMap?>(null) }

    val exportPdfLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/pdf")
    ) { uri ->
        if (uri != null) {
            exportViewModel.writePendingPdfToUri(uri) { success ->
                GlobalToastManager.showToast(
                    message = if (success) msgPdfExportedSuccessfully else msgFailedToSavePdf,
                    icon = if (success) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                )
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

    fun handleSaveFlow() {
        when (val decision = mapViewModel.evaluateCloudSaveQuota()) {
            QuotaDecision.RequiresSignIn -> {
                mapViewModel.onAction(MapAction.SetPendingActionAfterSignIn(PendingMapAction.SAVE_CLOUD))
            }

            QuotaDecision.Allowed -> {
                setShowSaveDialog(true)
            }

            is QuotaDecision.RequiresAdOrUpgrade -> {
                quotaDialog = QuotaDialogPayload(
                    type = QuotaLimitType.CLOUD_SAVE,
                    currentCount = decision.currentCount,
                    limit = decision.limit
                )
            }
        }
    }

    fun handleExportFlow() {
        when (val decision = mapViewModel.evaluatePdfExportQuota()) {
            QuotaDecision.RequiresSignIn -> {
                mapViewModel.onAction(MapAction.SetPendingActionAfterSignIn(PendingMapAction.EXPORT_PDF))
            }

            QuotaDecision.Allowed -> {
                setShowExportDialog(true)
            }

            is QuotaDecision.RequiresAdOrUpgrade -> {
                quotaDialog = QuotaDialogPayload(
                    type = QuotaLimitType.MONTHLY_PDF,
                    currentCount = decision.currentCount,
                    limit = decision.limit
                )
            }
        }
    }

    // Automatically trigger the PDF export flow when the user taps "Export PDF" from Saved Areas
    LaunchedEffect(mapUiState.pendingExportAfterLoad, currentRoute) {
        if (mapUiState.pendingExportAfterLoad && currentRoute == SatMesRoutes.MAP) {
            delay(450.milliseconds)
            mapViewModel.consumePendingExportAfterLoad()
            handleExportFlow()
        }
    }

    // Fast Google Sign-In Gate with automatic continuation of the user's Save/Export action
    val pendingAction = mapUiState.pendingActionAfterSignIn
    if (pendingAction != null) {
        val reasonText = when (pendingAction) {
            PendingMapAction.SAVE_CLOUD -> stringResource(id = R.string.dialog_text_sign_in_for_save)
            PendingMapAction.EXPORT_PDF -> stringResource(id = R.string.dialog_text_sign_in_for_pdf)
        }
        GoogleSignInGateDialog(
            isLoading = authState.isLoading,
            reasonText = reasonText,
            onDismiss = {
                mapViewModel.onAction(MapAction.SetPendingActionAfterSignIn(null))
            },
            onSignInClick = {
                authViewModel.signInWithGoogle(context) {
                    val actionToResume = mapViewModel.uiState.value.pendingActionAfterSignIn
                    mapViewModel.onAction(MapAction.SetPendingActionAfterSignIn(null))
                    // Brief pause so Firestore snapshot listener hydrates the user's profile & plot count
                    scope.launch {
                        delay(400.milliseconds)
                        when (actionToResume) {
                            PendingMapAction.SAVE_CLOUD -> handleSaveFlow()
                            PendingMapAction.EXPORT_PDF -> handleExportFlow()
                            null -> Unit
                        }
                    }
                }
            }
        )
    }

    // Quota Limit Gate -> Real AdMob Rewarded Ad (with graceful fallback) & Paywall navigation
    quotaDialog?.let { payload ->
        QuotaLimitDialog(
            type = payload.type,
            currentCount = payload.currentCount,
            limit = payload.limit,
            isLoadingAd = isLoadingAd,
            onWatchAdToUnlock = {
                val activity = context.findActivity()
                val placement = when (payload.type) {
                    QuotaLimitType.CLOUD_SAVE -> AdPlacement.CLOUD_SAVE
                    QuotaLimitType.MONTHLY_PDF -> AdPlacement.PDF_EXPORT
                }
                if (activity == null) {
                    quotaDialog = null
                    when (payload.type) {
                        QuotaLimitType.CLOUD_SAVE -> setShowSaveDialog(true)
                        QuotaLimitType.MONTHLY_PDF -> setShowExportDialog(true)
                    }
                    return@QuotaLimitDialog
                }
                mapViewModel.showRewardedAd(activity, placement) { outcome ->
                    quotaDialog = null
                    when (outcome) {
                        RewardedAdOutcome.REWARDED -> {
                            mapViewModel.markRewardedAdWatched()
                            when (payload.type) {
                                QuotaLimitType.CLOUD_SAVE -> setShowSaveDialog(true)
                                QuotaLimitType.MONTHLY_PDF -> setShowExportDialog(true)
                            }
                        }

                        RewardedAdOutcome.UNAVAILABLE_FALLBACK -> {
                            GlobalToastManager.showToast(
                                message = msgAdUnavailableGrace,
                                icon = Icons.Default.Info
                            )
                            when (payload.type) {
                                QuotaLimitType.CLOUD_SAVE -> setShowSaveDialog(true)
                                QuotaLimitType.MONTHLY_PDF -> setShowExportDialog(true)
                            }
                        }

                        RewardedAdOutcome.OFFLINE -> {
                            showNoInternetForAdDialog = true
                        }

                        RewardedAdOutcome.DISMISSED_WITHOUT_REWARD -> {
                            GlobalToastManager.showToast(
                                message = msgAdIncomplete,
                                icon = Icons.Default.ErrorOutline
                            )
                        }
                    }
                }
            },
            onUpgradePro = {
                quotaDialog = null
                onNavigate(SatMesRoutes.PAYWALL)
            },
            onDismiss = { quotaDialog = null }
        )
    }

    if (showNoInternetForAdDialog) {
        NoInternetDialog(
            message = stringResource(id = R.string.dialog_text_no_internet_ad),
            onDismiss = { showNoInternetForAdDialog = false }
        )
    }

    if (showSaveDialog) {
        SaveMeasurementDialog(
            initialName = mapUiState.loadedMeasurementName ?: "",
            onDismiss = { setShowSaveDialog(false) },
            onSave = { name ->
                setShowSaveDialog(false)
                val userId = authState.currentUser?.firestoreUserKey() ?: return@SaveMeasurementDialog
                val mapRef = googleMapRef
                val saveWithThumbnail: (String) -> Unit = { thumbBase64 ->
                    mapViewModel.saveMeasurement(
                        name = name,
                        userId = userId,
                        areaSqMeters = currentArea,
                        perimeterMeters = currentPerimeter,
                        mapStyleId = currentMapStyleId,
                        thumbnailBase64 = thumbBase64
                    ) { ok, msg ->
                        GlobalToastManager.showToast(
                            message = msg,
                            icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                        )
                    }
                }

                if (mapRef != null) {
                    mapRef.snapshot { bitmap ->
                        scope.launch {
                            val encoded = if (bitmap != null) {
                                withContext(Dispatchers.Default) {
                                    encodeMapThumbnailToBase64(bitmap, mapBottomPaddingPx)
                                }
                            } else {
                                ""
                            }
                            saveWithThumbnail(encoded)
                        }
                    }
                } else {
                    saveWithThumbnail("")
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
                GlobalToastManager.showToast(
                    message = msgGeneratingPdf,
                    icon = Icons.Default.PictureAsPdf
                )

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
                        GlobalToastManager.showToast(
                            message = msgFailedToSavePdf,
                            icon = Icons.Default.ErrorOutline
                        )
                    }
                )
            }
        )
    }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = drawerState.isOpen,
        drawerContent = {
            AppSidebar(
                currentRoute = currentRoute,
                authViewModel = authViewModel,
                entitlementState = entitlementState,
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

            val homeGuideCompleted by mapViewModel.homeGuideCompletedState.collectAsState()
            val showHomeGuide = !homeGuideCompleted &&
                !mapUiState.isReadOnly &&
                currentRoute == SatMesRoutes.MAP
            val guideTargetBounds = remember { mutableStateMapOf<HomeGuideTarget, Rect>() }
            var hasMarkedAreaThisSession by remember { mutableStateOf(false) }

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
                    deferLocationPermissionRequest = showHomeGuide,
                    onGoogleMapReady = { googleMapRef = it },
                    onMapInteract = handleMapInteract,
                    onMeasurementsUpdated = { area, perimeter ->
                        currentArea = area
                        currentPerimeter = perimeter
                        if (area > 0.0 && !hasMarkedAreaThisSession) {
                            hasMarkedAreaThisSession = true
                            mapViewModel.markAreaCalculated()
                        }
                    },
                    onCalculateBoundsChanged = { rect ->
                        guideTargetBounds[HomeGuideTarget.CALCULATE_AREA] = rect
                    }
                )

                val topBannerState by GlobalToastManager.topBannerState.collectAsState()
                val remoteAnnouncement by mapViewModel.remoteAnnouncementState.collectAsState()
                val dismissedBannerId by mapViewModel.dismissedBannerIdState.collectAsState()
                val autoBannerSignals by mapViewModel.autoBannerSignalsState.collectAsState()
                var activeRemoteBannerId by remember { mutableStateOf<String?>(null) }
                var activeFirstRunStep by remember { mutableStateOf<Int?>(null) }
                var hasEvaluatedDailyBannerThisSession by rememberSaveable { mutableStateOf(false) }

                fun executeTopBannerAction(actionType: TopBannerActionType, externalUrl: String = "") {
                    when (actionType) {
                        TopBannerActionType.PREMIUM_MONTHLY -> {
                            PendingDeepOpenBus.requestPaywallPlan(PaywallPlanOption.MONTHLY)
                            onNavigate(SatMesRoutes.PAYWALL)
                        }
                        TopBannerActionType.PREMIUM_YEARLY -> {
                            PendingDeepOpenBus.requestPaywallPlan(PaywallPlanOption.YEARLY)
                            onNavigate(SatMesRoutes.PAYWALL)
                        }
                        TopBannerActionType.PREMIUM_LIFETIME -> {
                            PendingDeepOpenBus.requestPaywallPlan(PaywallPlanOption.LIFETIME)
                            onNavigate(SatMesRoutes.PAYWALL)
                        }
                        TopBannerActionType.SAVED_AREAS -> {
                            onNavigate(SatMesRoutes.HISTORY)
                        }
                        TopBannerActionType.PDF_EXPORT -> {
                            // Announcement only
                        }
                        TopBannerActionType.SEARCH_TEXT -> {
                            PendingDeepOpenBus.requestSearchFocus(SearchFocusTarget.PLACE)
                            onNavigate(SatMesRoutes.SEARCH)
                        }
                        TopBannerActionType.SEARCH_COORDINATES -> {
                            PendingDeepOpenBus.requestSearchFocus(SearchFocusTarget.COORDINATES)
                            onNavigate(SatMesRoutes.SEARCH)
                        }
                        TopBannerActionType.MAP_STYLE -> {
                            showStyleSheet = true
                        }
                        TopBannerActionType.THEME_MODE -> {
                            PendingDeepOpenBus.requestSettingsSheet(SettingsSheetTarget.THEME)
                            onNavigate(SatMesRoutes.SETTINGS)
                        }
                        TopBannerActionType.LANGUAGE -> {
                            PendingDeepOpenBus.requestSettingsSheet(SettingsSheetTarget.LANGUAGE)
                            onNavigate(SatMesRoutes.SETTINGS)
                        }
                        TopBannerActionType.PDF_BRANDING -> {
                            if (entitlementState.isPro && authState.currentUser != null) {
                                onNavigate(SatMesRoutes.BUSINESS_BRANDING)
                            } else {
                                onNavigate(SatMesRoutes.PAYWALL)
                            }
                        }
                        TopBannerActionType.REFERRAL_INVITE -> {
                            onNavigate(SatMesRoutes.REFERRAL)
                        }
                        TopBannerActionType.CUSTOM -> {
                            val trimmed = externalUrl.trim()
                            if (trimmed.startsWith("http://") || trimmed.startsWith("https://")) {
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(trimmed)))
                                }
                            }
                        }
                    }
                }

                // Refresh remote announcement straight from Firestore server whenever app returns to foreground
                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            mapViewModel.refreshAnnouncementFromServer()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                // Immediately clear any Free-only upgrade/discount upper banner the instant user is Pro
                LaunchedEffect(entitlementState.isPro) {
                    if (entitlementState.isPro) {
                        activeFirstRunStep = null
                        GlobalToastManager.dismissFreeOnlyTopBanner()
                    }
                }

                // Priority 1: Live Super Admin Remote Announcement (`appConfig/announcement`)
                val currentLocaleKey = configuration.locales.toLanguageTags()
                LaunchedEffect(
                    remoteAnnouncement,
                    dismissedBannerId,
                    entitlementState.isPro,
                    entitlementState.isEntitlementLoaded,
                    currentLocaleKey,
                    showHomeGuide
                ) {
                    if (showHomeGuide) return@LaunchedEffect
                    val loadedDismissedId = dismissedBannerId ?: return@LaunchedEffect
                    val audience = TopBannerAudience.fromKey(remoteAnnouncement.audience)
                    val actionType = TopBannerActionType.fromKey(remoteAnnouncement.actionType)
                    val isPremiumUpgradeOrDiscount =
                        actionType == TopBannerActionType.PREMIUM_MONTHLY ||
                            actionType == TopBannerActionType.PREMIUM_YEARLY ||
                            actionType == TopBannerActionType.PREMIUM_LIFETIME ||
                            remoteAnnouncement.discountEnabled ||
                            audience == TopBannerAudience.FREE_ONLY

                    // Never flash a Free-only / Premium-upgrade banner on cold start before Pro status resolves
                    if (isPremiumUpgradeOrDiscount && !entitlementState.isEntitlementLoaded) {
                        return@LaunchedEffect
                    }

                    val matchesAudience = when {
                        entitlementState.isPro && isPremiumUpgradeOrDiscount -> false
                        audience == TopBannerAudience.ALL -> true
                        audience == TopBannerAudience.FREE_ONLY -> !entitlementState.isPro
                        audience == TopBannerAudience.PRO_ONLY -> entitlementState.isPro
                        else -> false
                    }
                    val localizedPair = if (remoteAnnouncement.useLocalizedPresetText) {
                        TopBannerCatalog.resolveLocalizedText(context, actionType)
                    } else {
                        null
                    }
                    val displayTitle = localizedPair?.first ?: remoteAnnouncement.title
                    val displaySubtitle = (localizedPair?.second ?: remoteAnnouncement.subtitle)
                        .takeIf { it.isNotBlank() }

                    val bannerId = remoteAnnouncement.bannerId.ifBlank { remoteAnnouncement.title }
                    val shouldShow = remoteAnnouncement.active &&
                        displayTitle.isNotBlank() &&
                        matchesAudience &&
                        bannerId != loadedDismissedId

                    if (shouldShow) {
                        val icon = TopBannerIconKey.fromKey(remoteAnnouncement.iconKey).toImageVector()
                        activeRemoteBannerId = bannerId
                        activeFirstRunStep = null
                        GlobalToastManager.showTopBanner(
                            title = displayTitle,
                            subtitle = displaySubtitle,
                            icon = icon,
                            isFreeOnlyPromo = isPremiumUpgradeOrDiscount,
                            onClick = {
                                mapViewModel.dismissRemoteBanner(bannerId)
                                activeRemoteBannerId = null
                                executeTopBannerAction(actionType, remoteAnnouncement.externalUrl)
                            }
                        )
                    } else if (activeRemoteBannerId != null) {
                        activeRemoteBannerId = null
                        GlobalToastManager.dismissTopBanner()
                    }
                }

                // Priority 2A: First-Time Sequence (Free users only)
                // Step 0: Monthly Premium -> (1s after cancel/tap) Step 1: PDF Export -> (1s) Step 2: PDF Branding
                LaunchedEffect(
                    autoBannerSignals,
                    remoteAnnouncement.active,
                    entitlementState.isPro,
                    entitlementState.isEntitlementLoaded,
                    currentLocaleKey,
                    showHomeGuide,
                    currentRoute
                ) {
                    if (currentRoute != SatMesRoutes.MAP || !entitlementState.isEntitlementLoaded) {
                        return@LaunchedEffect
                    }
                    val signals = autoBannerSignals ?: return@LaunchedEffect

                    when (
                        val decision = AutoBannerDecisionEngine.evaluateFirstRun(
                            signals = signals,
                            isPro = entitlementState.isPro,
                            isRemoteBannerActive = remoteAnnouncement.active || activeRemoteBannerId != null,
                            isHomeGuideVisible = showHomeGuide
                        )
                    ) {
                        AutoBannerDecision.SkipFirstRunForPro -> {
                            mapViewModel.advanceFirstRunBannerStep(3, markDailyDayIfDone = null)
                        }

                        is AutoBannerDecision.FirstRun -> {
                            if (activeFirstRunStep == decision.step &&
                                GlobalToastManager.topBannerState.value.isVisible
                            ) {
                                return@LaunchedEffect
                            }
                            delay(1000.milliseconds)
                            if (entitlementState.isPro ||
                                remoteAnnouncement.active ||
                                activeRemoteBannerId != null ||
                                GlobalToastManager.topBannerState.value.isVisible ||
                                currentRoute != SatMesRoutes.MAP
                            ) {
                                return@LaunchedEffect
                            }

                            val preset = TopBannerCatalog.presetFor(decision.actionType)
                                ?: return@LaunchedEffect
                            val localized = TopBannerCatalog.resolveLocalizedText(
                                context,
                                decision.actionType
                            ) ?: return@LaunchedEffect

                            activeFirstRunStep = decision.step
                            GlobalToastManager.showTopBanner(
                                title = localized.first,
                                subtitle = localized.second,
                                icon = preset.iconKey.toImageVector(),
                                isFreeOnlyPromo = true,
                                onClick = {
                                    val nextStep = decision.step + 1
                                    activeFirstRunStep = null
                                    mapViewModel.advanceFirstRunBannerStep(
                                        nextStep = nextStep,
                                        markDailyDayIfDone = if (nextStep >= 3) todayLocalDateKey() else null
                                    )
                                    executeTopBannerAction(decision.actionType)
                                }
                            )
                        }

                        else -> Unit
                    }
                }

                // Priority 2B: Returning Opens (Once per day)
                // - Free high-intent (area calculated + paywall visited + ad watched) -> Random 25% OFF auto-discount
                // - Free normal -> Random Monthly / Yearly / Lifetime upgrade
                // - Premium -> Random unvisited PDF Branding / Saved Areas (hidden once both visited)
                LaunchedEffect(
                    autoBannerSignals,
                    remoteAnnouncement.active,
                    entitlementState.isPro,
                    entitlementState.isEntitlementLoaded,
                    currentLocaleKey,
                    showHomeGuide,
                    currentRoute
                ) {
                    if (currentRoute != SatMesRoutes.MAP ||
                        hasEvaluatedDailyBannerThisSession ||
                        !entitlementState.isEntitlementLoaded
                    ) {
                        return@LaunchedEffect
                    }
                    val signals = autoBannerSignals ?: return@LaunchedEffect
                    val today = todayLocalDateKey()
                    val decision = AutoBannerDecisionEngine.evaluateDailyReturning(
                        signals = signals,
                        isPro = entitlementState.isPro,
                        todayDateKey = today,
                        isRemoteBannerActive = remoteAnnouncement.active || activeRemoteBannerId != null,
                        isHomeGuideVisible = showHomeGuide
                    )
                    if (decision is AutoBannerDecision.None) {
                        if (signals.lastDailyBannerDay == today) {
                            hasEvaluatedDailyBannerThisSession = true
                        }
                        return@LaunchedEffect
                    }

                    delay(1200.milliseconds)
                    if (remoteAnnouncement.active ||
                        activeRemoteBannerId != null ||
                        GlobalToastManager.topBannerState.value.isVisible ||
                        currentRoute != SatMesRoutes.MAP
                    ) {
                        return@LaunchedEffect
                    }

                    when (decision) {
                        is AutoBannerDecision.DailyAutoDiscount -> {
                            if (entitlementState.isPro) return@LaunchedEffect
                            hasEvaluatedDailyBannerThisSession = true
                            val offer = TopBannerCatalog.resolveAutoDiscountOffer(
                                context = context,
                                plan = decision.plan,
                                discountPercent = decision.discountPercent
                            )
                            mapViewModel.markDailyBannerShown(today)
                            GlobalToastManager.showTopBanner(
                                title = offer.title,
                                subtitle = offer.subtitle,
                                icon = TopBannerIconKey.OFFER.toImageVector(),
                                isFreeOnlyPromo = true,
                                onClick = {
                                    PendingDeepOpenBus.setLocalAutoDiscount(offer)
                                    PendingDeepOpenBus.requestPaywallPlan(offer.plan)
                                    onNavigate(SatMesRoutes.PAYWALL)
                                }
                            )
                        }

                        is AutoBannerDecision.DailyFreeUpgrade -> {
                            if (entitlementState.isPro) return@LaunchedEffect
                            hasEvaluatedDailyBannerThisSession = true
                            val preset = TopBannerCatalog.presetFor(decision.actionType)
                                ?: return@LaunchedEffect
                            val localized = TopBannerCatalog.resolveLocalizedText(
                                context,
                                decision.actionType
                            ) ?: return@LaunchedEffect
                            mapViewModel.markDailyBannerShown(today)
                            GlobalToastManager.showTopBanner(
                                title = localized.first,
                                subtitle = localized.second,
                                icon = preset.iconKey.toImageVector(),
                                isFreeOnlyPromo = true,
                                onClick = { executeTopBannerAction(decision.actionType) }
                            )
                        }

                        is AutoBannerDecision.DailyProFeature -> {
                            hasEvaluatedDailyBannerThisSession = true
                            val preset = TopBannerCatalog.presetFor(decision.actionType)
                                ?: return@LaunchedEffect
                            val localized = TopBannerCatalog.resolveLocalizedText(
                                context,
                                decision.actionType
                            ) ?: return@LaunchedEffect
                            mapViewModel.markDailyBannerShown(today)
                            GlobalToastManager.showTopBanner(
                                title = localized.first,
                                subtitle = localized.second,
                                icon = preset.iconKey.toImageVector(),
                                isFreeOnlyPromo = false,
                                onClick = { executeTopBannerAction(decision.actionType) }
                            )
                        }

                        else -> Unit
                    }
                }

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
                    },
                    topBanner = topBannerState,
                    onTopBannerClick = {
                        val action = topBannerState.onClick
                        GlobalToastManager.dismissTopBanner()
                        action()
                    },
                    onTopBannerDismiss = {
                        activeRemoteBannerId?.let { id ->
                            mapViewModel.dismissRemoteBanner(id)
                            activeRemoteBannerId = null
                        }
                        activeFirstRunStep?.let { step ->
                            activeFirstRunStep = null
                            val nextStep = step + 1
                            mapViewModel.advanceFirstRunBannerStep(
                                nextStep = nextStep,
                                markDailyDayIfDone = if (nextStep >= 3) todayLocalDateKey() else null
                            )
                        }
                        GlobalToastManager.dismissTopBanner()
                    },
                    onMenuBoundsChanged = { rect ->
                        guideTargetBounds[HomeGuideTarget.MENU] = rect
                    },
                    onRightToolsBoundsChanged = { rect ->
                        guideTargetBounds[HomeGuideTarget.TOP_RIGHT_TOOLS] = rect
                    }
                )

                MainCustomBottomSheet(
                    modifier = Modifier
                        .align(
                            if (isLandscape) Alignment.BottomStart else Alignment.BottomCenter
                        )
                        .onGloballyPositioned { coords ->
                            guideTargetBounds[HomeGuideTarget.BOTTOM_SHEET] = coords.boundsInRoot()
                        },
                    peekHeight = if (isLandscape) landscapePeekHeight else portraitPeekHeight,
                    expandedHeightRatio = if (isLandscape) landscapeExpandedHeightRatio else portraitExpandedHeightRatio,
                    widthRatio = if (isLandscape) 0.5f else 1f
                ) { isAtPeekHeight ->
                    MainBottomSheet(
                        modifier = Modifier.fillMaxSize(),
                        areaMeters = currentArea,
                        perimeterMeters = currentPerimeter,
                        isAtPeekHeight = isAtPeekHeight,
                        isPremium = entitlementState.isPro,
                        onSaveClick = { handleSaveFlow() },
                        onExportClick = { handleExportFlow() },
                        onUpgradeClick = { onNavigate(SatMesRoutes.PAYWALL) }
                    )
                }

                HomeGuideOverlay(
                    visible = showHomeGuide,
                    targetBounds = guideTargetBounds,
                    onComplete = { mapViewModel.completeHomeGuide() }
                )
            }
        }
    }
}

private fun todayLocalDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

/**
 * Center-crops the visible map region above the bottom sheet into a crisp 180×180 JPEG
 * (~6–12 KB) Base64 string so plot previews sync across devices inside the Firestore plot doc.
 */
private fun encodeMapThumbnailToBase64(bitmap: Bitmap, bottomPaddingPx: Int): String {
    return try {
        val visibleHeight = (bitmap.height - bottomPaddingPx)
            .coerceIn(1, bitmap.height)
        val side = minOf(bitmap.width, visibleHeight).coerceAtLeast(1)
        val left = ((bitmap.width - side) / 2).coerceIn(0, (bitmap.width - side).coerceAtLeast(0))
        val top = ((visibleHeight - side) / 2).coerceIn(0, (bitmap.height - side).coerceAtLeast(0))

        val cropped = Bitmap.createBitmap(bitmap, left, top, side, side)
        val thumbSize = 180
        val scaled = if (side > thumbSize) {
            cropped.scale(thumbSize, thumbSize)
        } else {
            cropped
        }

        val out = ByteArrayOutputStream()
        scaled.compress(Bitmap.CompressFormat.JPEG, 72, out)

        if (scaled !== cropped) scaled.recycle()
        if (cropped !== bitmap) cropped.recycle()

        Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    } catch (_: Exception) {
        ""
    }
}
