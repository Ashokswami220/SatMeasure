package com.pixxelight.satmeasure.ui.paywall

import android.content.Intent
import android.net.Uri
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SquareFoot
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.billing.BillingActionResult
import com.pixxelight.satmeasure.data.settings.DebugCurrencyOverride
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.dialogs.GoogleSignInGateDialog
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.ui.settings.components.WavyShape
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.PendingDeepOpenBus
import com.pixxelight.satmeasure.utils.findActivity
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private enum class PendingBillingAction {
    PURCHASE,
    RESTORE
}

private data class PlanComparisonRow(
    val icon: ImageVector,
    val titleRes: Int,
    val includedInFree: Boolean,
    val includedInPremium: Boolean
)

private val PREMIUM_FEATURE_ROWS = listOf(
    PlanComparisonRow(
        icon = Icons.Outlined.SquareFoot,
        titleRes = R.string.free_point_measurements,
        includedInFree = true,
        includedInPremium = true
    ),
    PlanComparisonRow(
        icon = Icons.Outlined.Block,
        titleRes = R.string.premium_point_ad_free,
        includedInFree = false,
        includedInPremium = true
    ),
    PlanComparisonRow(
        icon = Icons.Outlined.CloudDone,
        titleRes = R.string.premium_point_cloud,
        includedInFree = false,
        includedInPremium = true
    ),
    PlanComparisonRow(
        icon = Icons.Outlined.PictureAsPdf,
        titleRes = R.string.premium_point_pdf,
        includedInFree = false,
        includedInPremium = true
    ),
    PlanComparisonRow(
        icon = Icons.Outlined.Verified,
        titleRes = R.string.premium_point_no_watermark,
        includedInFree = false,
        includedInPremium = true
    ),
    PlanComparisonRow(
        icon = Icons.Outlined.Badge,
        titleRes = R.string.premium_point_branding,
        includedInFree = false,
        includedInPremium = true
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onBackClick: () -> Unit,
    onOpenBusinessBranding: () -> Unit = {},
    authViewModel: AuthViewModel,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context.findActivity()

    val uiState by viewModel.uiState.collectAsState()
    val entitlement by viewModel.entitlementState.collectAsState()
    val billingEntitlement by viewModel.billingEntitlementState.collectAsState()
    val offerings by viewModel.offeringsState.collectAsState()
    val remoteAnnouncement by viewModel.remoteAnnouncementState.collectAsState()
    val debugPlanOverride by viewModel.debugPlanOverrideState.collectAsState()
    val debugCurrencyOverride by viewModel.debugCurrencyOverrideState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    // Pre-select plan if opened from an Upper Toast (Monthly / Yearly / Lifetime)
    val pendingPlan by PendingDeepOpenBus.paywallPlan.collectAsState()
    val localAutoDiscount by PendingDeepOpenBus.localAutoDiscount.collectAsState()
    LaunchedEffect(pendingPlan) {
        PendingDeepOpenBus.consumePaywallPlan()?.let { plan ->
            viewModel.selectPlan(plan)
        }
    }

    // Clear one-shot local auto-discount when leaving the Paywall screen
    DisposableEffect(Unit) {
        onDispose {
            PendingDeepOpenBus.clearLocalAutoDiscount()
        }
    }

    // Load discounted RevenueCat Offering automatically when either Super Admin promo or
    // Local 25% Auto-Discount specifies an offeringId
    val isRemotePromoActive = remoteAnnouncement.active && remoteAnnouncement.discountEnabled
    val activeLocalPromo = if (!isRemotePromoActive) localAutoDiscount else null
    LaunchedEffect(
        isRemotePromoActive,
        remoteAnnouncement.offeringId,
        activeLocalPromo?.offeringId
    ) {
        val targetOffering = when {
            isRemotePromoActive && remoteAnnouncement.offeringId.isNotBlank() ->
                remoteAnnouncement.offeringId
            activeLocalPromo != null && activeLocalPromo.offeringId.isNotBlank() ->
                activeLocalPromo.offeringId
            else -> null
        }
        viewModel.refreshOfferings(targetOffering)
    }

    var pendingActionAfterSignIn by remember { mutableStateOf<PendingBillingAction?>(null) }
    var showNoInternetDialog by remember { mutableStateOf(false) }

    val msgNoUserSignedIn = stringResource(id = R.string.error_no_user_signed_in)

    val isIndia = when {
        BuildConfig.DEBUG && debugCurrencyOverride == DebugCurrencyOverride.INR -> true
        BuildConfig.DEBUG && debugCurrencyOverride == DebugCurrencyOverride.USD -> false
        else -> uiState.isIndiaRegion
    }
    // In Release builds, Google Play Billing always returns exact localized currency (INR for India Play
    // accounts, USD/local outside India). In Debug builds, RevenueCat's Test Store always returns USD
    // test prices ($1.99/$14.99/$29.99), so allow clean INR / USD preview based on region/debug switch.
    val useDebugPreviewPrices = BuildConfig.DEBUG && (
        debugCurrencyOverride != DebugCurrencyOverride.AUTO || isIndia
    )
    // Regular ("default" offering) prices used as the original crossed-out baseline when a
    // discounted RevenueCat offering (e.g. auto_discount_monthly/yearly/lifetime) is loaded.
    val regularMonthlyPrice = if (useDebugPreviewPrices) {
        if (isIndia) "₹39" else "$1.99"
    } else {
        offerings.regularMonthlyPrice
            ?: offerings.monthlyPackage?.product?.price?.formatted
            ?: if (isIndia) "₹39" else "$1.99"
    }
    val regularYearlyPrice = if (useDebugPreviewPrices) {
        if (isIndia) "₹299" else "$14.99"
    } else {
        offerings.regularYearlyPrice
            ?: offerings.yearlyPackage?.product?.price?.formatted
            ?: if (isIndia) "₹299" else "$14.99"
    }
    val regularLifetimePrice = if (useDebugPreviewPrices) {
        if (isIndia) "₹799" else "$29.99"
    } else {
        offerings.regularLifetimePrice
            ?: offerings.lifetimePackage?.product?.price?.formatted
            ?: if (isIndia) "₹799" else "$29.99"
    }

    // Active offering prices (reflects live Play Store discounted price when a promo offering is loaded)
    val activeMonthlyPrice = if (useDebugPreviewPrices) {
        regularMonthlyPrice
    } else {
        offerings.monthlyPackage?.product?.price?.formatted ?: regularMonthlyPrice
    }
    val activeYearlyPrice = if (useDebugPreviewPrices) {
        regularYearlyPrice
    } else {
        offerings.yearlyPackage?.product?.price?.formatted ?: regularYearlyPrice
    }
    val activeLifetimePrice = if (useDebugPreviewPrices) {
        regularLifetimePrice
    } else {
        offerings.lifetimePackage?.product?.price?.formatted ?: regularLifetimePrice
    }

    // Live Promo Discount overlay: Priority 1 = Super Admin remote promo, Priority 2 = Local 25% auto-discount
    val isPromoActive = isRemotePromoActive || activeLocalPromo != null
    val promoPlanTarget = when {
        isRemotePromoActive -> remoteAnnouncement.discountPlan.uppercase(Locale.US)
        activeLocalPromo != null -> activeLocalPromo.plan.name
        else -> ""
    }
    val promoAppliesToMonthly = isPromoActive && (promoPlanTarget == "MONTHLY" || promoPlanTarget == "ALL")
    val promoAppliesToYearly = isPromoActive && (promoPlanTarget == "YEARLY" || promoPlanTarget == "ALL")
    val promoAppliesToLifetime = isPromoActive && (promoPlanTarget == "LIFETIME" || promoPlanTarget == "ALL")
    val promoFallbackOverridePrice = when {
        isRemotePromoActive -> if (isIndia) {
            remoteAnnouncement.discountedPriceInr.takeIf { it.isNotBlank() }
        } else {
            remoteAnnouncement.discountedPriceUsd.takeIf { it.isNotBlank() }
        }
        activeLocalPromo != null && useDebugPreviewPrices -> {
            // Exact discounted preview price for debug / Test Store builds;
            // in Release builds, offerings.*Package returns the live Play Store discounted price directly.
            when (activeLocalPromo.plan) {
                PaywallPlanOption.MONTHLY -> if (isIndia) "₹29" else "$1.49"
                PaywallPlanOption.YEARLY -> if (isIndia) "₹219" else "$10.99"
                PaywallPlanOption.LIFETIME -> if (isIndia) "₹599" else "$21.99"
            }
        }
        else -> null
    }
    val promoBadgeText = when {
        isRemotePromoActive -> remoteAnnouncement.promoBadge.takeIf { it.isNotBlank() }
            ?: if (remoteAnnouncement.discountPercent > 0) "${remoteAnnouncement.discountPercent}% OFF" else null
        activeLocalPromo != null -> "${activeLocalPromo.discountPercent}% OFF"
        else -> null
    }
    val promoBannerTitle = when {
        isRemotePromoActive -> remoteAnnouncement.title.ifBlank { "Special Premium Offer" }
        activeLocalPromo != null -> activeLocalPromo.title
        else -> ""
    }
    val promoBannerSubtitle = when {
        isRemotePromoActive -> remoteAnnouncement.subtitle
        activeLocalPromo != null -> activeLocalPromo.subtitle
        else -> ""
    }

    // Prefer the real discounted Play Store price from RevenueCat when it differs from the regular
    // default offering; otherwise fall back to any explicit remote/debug preview override.
    val monthlyPrice = when {
        promoAppliesToMonthly && activeMonthlyPrice != regularMonthlyPrice -> activeMonthlyPrice
        promoAppliesToMonthly && promoFallbackOverridePrice != null -> promoFallbackOverridePrice
        else -> activeMonthlyPrice
    }
    val yearlyPrice = when {
        promoAppliesToYearly && activeYearlyPrice != regularYearlyPrice -> activeYearlyPrice
        promoAppliesToYearly && promoFallbackOverridePrice != null -> promoFallbackOverridePrice
        else -> activeYearlyPrice
    }
    val lifetimePrice = when {
        promoAppliesToLifetime && activeLifetimePrice != regularLifetimePrice -> activeLifetimePrice
        promoAppliesToLifetime && promoFallbackOverridePrice != null -> promoFallbackOverridePrice
        else -> activeLifetimePrice
    }

    val monthlyStrikePrice = if (promoAppliesToMonthly && monthlyPrice != regularMonthlyPrice) regularMonthlyPrice else null
    val lifetimeStrikePrice = if (promoAppliesToLifetime && lifetimePrice != regularLifetimePrice) regularLifetimePrice else null

    val isInrPricing = yearlyPrice.contains("₹")
    val yearlyStrikePrice = if (promoAppliesToYearly && yearlyPrice != regularYearlyPrice) {
        regularYearlyPrice
    } else if (isInrPricing) {
        "₹468"
    } else {
        "$23.88"
    }
    val yearlyPerMonth = if (isInrPricing) {
        "₹25${stringResource(id = R.string.period_short_month)}"
    } else {
        "$1.25${stringResource(id = R.string.period_short_month)}"
    }
    val yearlySavePercent = if (isInrPricing) 36 else 37
    val yearlyEffectiveBadge = if (promoAppliesToYearly && promoBadgeText != null) {
        promoBadgeText
    } else {
        stringResource(id = R.string.plan_save_percent, yearlySavePercent)
    }

    val msgUnlocked = stringResource(id = R.string.msg_pro_unlocked)
    val msgRestored = stringResource(id = R.string.msg_pro_restored)
    val msgNoPurchasesFound = stringResource(id = R.string.msg_no_purchases_to_restore)

    val daysUntilExpiry: Long? = remember(entitlement.plan, entitlement.proExpiresAtMillis) {
        val exp = entitlement.proExpiresAtMillis
        if (entitlement.plan == SubscriptionPlan.PRO && exp != null) {
            val remaining = exp - System.currentTimeMillis()
            if (remaining > 0L) TimeUnit.MILLISECONDS.toDays(remaining).coerceAtLeast(1L) else null
        } else {
            null
        }
    }

    val activeTier: ActivePremiumTier = remember(
        entitlement.isPro,
        entitlement.plan,
        entitlement.proExpiresAtMillis,
        billingEntitlement.activeProductId,
        daysUntilExpiry,
        debugPlanOverride
    ) {
        if (BuildConfig.DEBUG && debugPlanOverride != DebugPlanOverride.NONE) {
            when (debugPlanOverride) {
                DebugPlanOverride.FREE -> ActivePremiumTier.NONE
                DebugPlanOverride.MONTHLY -> ActivePremiumTier.MONTHLY
                DebugPlanOverride.YEARLY,
                DebugPlanOverride.YEARLY_EXPIRING -> ActivePremiumTier.YEARLY
                DebugPlanOverride.LIFETIME -> ActivePremiumTier.LIFETIME
                DebugPlanOverride.NONE -> ActivePremiumTier.NONE
            }
        } else {
            when {
                !entitlement.isPro -> ActivePremiumTier.NONE
                entitlement.plan == SubscriptionPlan.LIFETIME -> ActivePremiumTier.LIFETIME
                else -> {
                    val productId = billingEntitlement.activeProductId.orEmpty().lowercase()
                    when {
                        productId.contains("lifetime") -> ActivePremiumTier.LIFETIME
                        productId.contains("year") || productId.contains("annual") -> ActivePremiumTier.YEARLY
                        productId.contains("month") -> ActivePremiumTier.MONTHLY
                        daysUntilExpiry != null && daysUntilExpiry <= 45L -> ActivePremiumTier.MONTHLY
                        else -> ActivePremiumTier.YEARLY
                    }
                }
            }
        }
    }

    val effectiveWillRenew = when {
        BuildConfig.DEBUG && debugPlanOverride == DebugPlanOverride.MONTHLY -> true
        BuildConfig.DEBUG && (debugPlanOverride == DebugPlanOverride.YEARLY || debugPlanOverride == DebugPlanOverride.YEARLY_EXPIRING) -> false
        else -> billingEntitlement.willRenew
    }

    val isExpiringSoon = daysUntilExpiry != null && daysUntilExpiry <= 7L

    // Keep selectedPlan valid for the current active tier's available upgrade options
    LaunchedEffect(activeTier, isExpiringSoon) {
        when (activeTier) {
            ActivePremiumTier.MONTHLY -> {
                if (uiState.selectedPlan == PaywallPlanOption.MONTHLY) {
                    viewModel.selectPlan(PaywallPlanOption.YEARLY)
                }
            }
            ActivePremiumTier.YEARLY -> {
                if (!isExpiringSoon && uiState.selectedPlan != PaywallPlanOption.LIFETIME) {
                    viewModel.selectPlan(PaywallPlanOption.LIFETIME)
                } else if (isExpiringSoon && uiState.selectedPlan == PaywallPlanOption.MONTHLY) {
                    viewModel.selectPlan(PaywallPlanOption.YEARLY)
                }
            }
            else -> Unit
        }
    }

    val formattedExpiryDate: String? = remember(entitlement.proExpiresAtMillis) {
        entitlement.proExpiresAtMillis?.let { millis ->
            SimpleDateFormat("d MMM yyyy", Locale.getDefault()).format(Date(millis))
        }
    }

    fun openManageSubscriptions() {
        val url = billingEntitlement.managementUrl
            ?: "https://play.google.com/store/account/subscriptions?package=${context.packageName}"
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun launchPurchase() {
        val act = activity ?: return
        viewModel.purchaseSelectedPlan(act) { result ->
            when (result) {
                is BillingActionResult.Success -> {
                    if (result.isProActive) {
                        GlobalToastManager.showToast(
                            message = msgUnlocked,
                            icon = Icons.Default.CheckCircle,
                            durationMillis = 3800L
                        )
                    }
                }
                BillingActionResult.Cancelled -> Unit
                is BillingActionResult.Error -> {
                    GlobalToastManager.showToast(
                        message = result.message,
                        icon = Icons.Default.ErrorOutline,
                        durationMillis = 3800L
                    )
                }
            }
        }
    }

    fun launchRestore() {
        viewModel.restorePurchases { result ->
            when (result) {
                is BillingActionResult.Success -> {
                    GlobalToastManager.showToast(
                        message = if (result.isProActive) msgRestored else msgNoPurchasesFound,
                        icon = if (result.isProActive) Icons.Default.CheckCircle else Icons.Default.Info,
                        durationMillis = 3800L
                    )
                }
                BillingActionResult.Cancelled -> Unit
                is BillingActionResult.Error -> {
                    GlobalToastManager.showToast(
                        message = result.message,
                        icon = Icons.Default.ErrorOutline,
                        durationMillis = 3800L
                    )
                }
            }
        }
    }

    if (pendingActionAfterSignIn != null) {
        GoogleSignInGateDialog(
            isLoading = authState.isLoading,
            reasonText = stringResource(id = R.string.dialog_text_sign_in_for_pro),
            onDismiss = { pendingActionAfterSignIn = null },
            onSignInClick = {
                val action = pendingActionAfterSignIn
                authViewModel.signInWithGoogle(context) {
                    pendingActionAfterSignIn = null
                    when (action) {
                        PendingBillingAction.PURCHASE -> launchPurchase()
                        PendingBillingAction.RESTORE -> launchRestore()
                        null -> Unit
                    }
                }
            }
        )
    }

    if (showNoInternetDialog) {
        NoInternetDialog(
            message = stringResource(id = R.string.dialog_text_no_internet_purchase),
            onDismiss = { showNoInternetDialog = false }
        )
    }

    fun openBrandingScreen() {
        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
        if (authState.currentUser == null) {
            GlobalToastManager.showToast(
                message = msgNoUserSignedIn,
                icon = Icons.Default.ErrorOutline
            )
        } else {
            onOpenBusinessBranding()
        }
    }

    val selectedPriceText = when (uiState.selectedPlan) {
        PaywallPlanOption.MONTHLY -> "$monthlyPrice ${stringResource(id = R.string.period_short_month)}"
        PaywallPlanOption.YEARLY -> "$yearlyPrice ${stringResource(id = R.string.period_short_year)}"
        PaywallPlanOption.LIFETIME -> "$lifetimePrice · ${stringResource(id = R.string.period_short_once)}"
    }

    val selectedBillingNote = when (uiState.selectedPlan) {
        PaywallPlanOption.MONTHLY -> stringResource(id = R.string.plan_monthly_note)
        PaywallPlanOption.YEARLY -> if (isInrPricing) {
            stringResource(id = R.string.plan_yearly_prepaid_india_note)
        } else {
            stringResource(id = R.string.plan_yearly_global_note)
        }
        PaywallPlanOption.LIFETIME -> stringResource(id = R.string.plan_lifetime_note)
    }

    val primaryButtonLabel = when {
        activeTier == ActivePremiumTier.NONE -> stringResource(
            id = R.string.action_continue_with_price,
            selectedPriceText
        )
        activeTier == ActivePremiumTier.YEARLY &&
            isExpiringSoon &&
            uiState.selectedPlan == PaywallPlanOption.YEARLY -> stringResource(
            id = R.string.action_renew_with_price,
            selectedPriceText
        )
        else -> stringResource(
            id = R.string.action_upgrade_with_price,
            selectedPriceText
        )
    }

    val baseBg = MaterialTheme.colorScheme.background
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val isDark = baseBg.luminance() < 0.5f

    // High atmospheric gradient anchored at the top, seamlessly dissolving into pure background
    val topGlowGradient = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to lerp(baseBg, primary, if (isDark) 0.24f else 0.16f),
            0.22f to lerp(baseBg, tertiary, if (isDark) 0.10f else 0.08f),
            0.52f to baseBg,
            1.00f to baseBg
        )
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(topGlowGradient)
    ) {
        Scaffold(
            containerColor = Color.Transparent,
            topBar = {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.title_satmeasure_pro),
                            fontWeight = FontWeight.Bold
                        )
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onBackClick()
                        }) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                                contentDescription = stringResource(id = R.string.cd_back)
                            )
                        }
                    },
                    actions = {
                        TextButton(
                            enabled = !uiState.isProcessingPurchase && !uiState.isRestoring,
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                if (!viewModel.isOnline()) {
                                    showNoInternetDialog = true
                                } else if (authState.currentUser == null) {
                                    pendingActionAfterSignIn = PendingBillingAction.RESTORE
                                } else {
                                    launchRestore()
                                }
                            }
                        ) {
                            if (uiState.isRestoring) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(16.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Text(
                                    text = stringResource(id = R.string.action_restore_short),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )
            },
            bottomBar = {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (activeTier == ActivePremiumTier.LIFETIME) {
                        Button(
                            onClick = { openBrandingScreen() },
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Badge,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = stringResource(id = R.string.action_customize_pdf_branding),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else if (activeTier == ActivePremiumTier.NONE) {
                        Button(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                if (!viewModel.isOnline()) {
                                    showNoInternetDialog = true
                                } else if (authState.currentUser == null) {
                                    pendingActionAfterSignIn = PendingBillingAction.PURCHASE
                                } else {
                                    launchPurchase()
                                }
                            },
                            enabled = !uiState.isProcessingPurchase && !uiState.isRestoring,
                            shape = RoundedCornerShape(16.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(54.dp)
                        ) {
                            if (uiState.isProcessingPurchase) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.5.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            } else {
                                Text(
                                    text = primaryButtonLabel,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        Text(
                            text = selectedBillingNote,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    } else {
                        // Active Monthly / Yearly member: PDF Branding button side-by-side with Upgrade
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OutlinedButton(
                                onClick = { openBrandingScreen() },
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(
                                    1.2.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Badge,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = stringResource(id = R.string.action_pdf_branding_short),
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Button(
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                    if (!viewModel.isOnline()) {
                                        showNoInternetDialog = true
                                    } else if (authState.currentUser == null) {
                                        pendingActionAfterSignIn = PendingBillingAction.PURCHASE
                                    } else {
                                        launchPurchase()
                                    }
                                },
                                enabled = !uiState.isProcessingPurchase && !uiState.isRestoring,
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp),
                                modifier = Modifier
                                    .weight(1.18f)
                                    .height(54.dp)
                            ) {
                                if (uiState.isProcessingPurchase) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.5.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(
                                        text = primaryButtonLabel,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        TextButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                openManageSubscriptions()
                            }
                        ) {
                            Text(
                                text = stringResource(id = R.string.action_manage_in_google_play),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        ) { padding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.height(14.dp))

                when (activeTier) {
                    ActivePremiumTier.NONE -> {
                        if (isPromoActive && (promoBadgeText != null || promoBannerTitle.isNotBlank())) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f),
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 14.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LocalOffer,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = promoBannerTitle.ifBlank { "Special Premium Offer" },
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (promoBannerSubtitle.isNotBlank()) {
                                            Text(
                                                text = promoBannerSubtitle,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    if (promoBadgeText != null) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = promoBadgeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // FREE USER VIEW: Comparison Card + 3 Horizontal Pricing Cards
                        PlanComparisonCard(isDark = isDark)

                        Spacer(modifier = Modifier.height(24.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlanPackCard(
                                title = stringResource(id = R.string.plan_pro_monthly),
                                price = monthlyPrice,
                                period = stringResource(id = R.string.period_short_month),
                                strikePrice = monthlyStrikePrice,
                                perMonthLabel = null,
                                saveBadge = if (promoAppliesToMonthly) promoBadgeText else null,
                                isPopular = false,
                                selected = uiState.selectedPlan == PaywallPlanOption.MONTHLY,
                                isDark = isDark,
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    viewModel.selectPlan(PaywallPlanOption.MONTHLY)
                                },
                                modifier = Modifier.weight(1f)
                            )

                            PlanPackCard(
                                title = stringResource(id = R.string.plan_pro_yearly),
                                price = yearlyPrice,
                                period = stringResource(id = R.string.period_short_year),
                                strikePrice = yearlyStrikePrice,
                                perMonthLabel = if (promoAppliesToYearly && promoBadgeText != null) null else yearlyPerMonth,
                                saveBadge = yearlyEffectiveBadge,
                                isPopular = true,
                                selected = uiState.selectedPlan == PaywallPlanOption.YEARLY,
                                isDark = isDark,
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    viewModel.selectPlan(PaywallPlanOption.YEARLY)
                                },
                                modifier = Modifier.weight(1.18f)
                            )

                            PlanPackCard(
                                title = stringResource(id = R.string.plan_pro_lifetime),
                                price = lifetimePrice,
                                period = stringResource(id = R.string.period_short_once),
                                strikePrice = lifetimeStrikePrice,
                                perMonthLabel = null,
                                saveBadge = if (promoAppliesToLifetime) promoBadgeText else null,
                                isPopular = false,
                                selected = uiState.selectedPlan == PaywallPlanOption.LIFETIME,
                                isDark = isDark,
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    viewModel.selectPlan(PaywallPlanOption.LIFETIME)
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    ActivePremiumTier.LIFETIME -> {
                        // LIFETIME MEMBER VIEW: Active Forever Status Card + Unlocked Benefits Card
                        ActivePlanStatusCard(
                            title = stringResource(id = R.string.paywall_active_lifetime_title),
                            subtitle = stringResource(id = R.string.paywall_active_lifetime_subtitle),
                            badgeText = stringResource(id = R.string.badge_active_forever),
                            isExpiringWarning = false,
                            isDark = isDark
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        UnlockedBenefitsCard(isDark = isDark)
                    }

                    ActivePremiumTier.MONTHLY,
                    ActivePremiumTier.YEARLY -> {
                        // ACTIVE MONTHLY / YEARLY VIEW: Active Status Card + Upgrade Options
                        val statusTitle = if (activeTier == ActivePremiumTier.MONTHLY) {
                            stringResource(id = R.string.paywall_active_monthly_title)
                        } else {
                            stringResource(id = R.string.paywall_active_yearly_title)
                        }

                        val statusSubtitle = when {
                            formattedExpiryDate != null && effectiveWillRenew ->
                                stringResource(id = R.string.paywall_renews_on, formattedExpiryDate)
                            formattedExpiryDate != null ->
                                stringResource(id = R.string.paywall_valid_until, formattedExpiryDate)
                            else -> stringResource(id = R.string.desc_pro_active)
                        }

                        val badgeText = if (daysUntilExpiry != null && daysUntilExpiry <= 7L) {
                            stringResource(id = R.string.badge_ends_in_days, daysUntilExpiry)
                        } else {
                            stringResource(id = R.string.plan_active_badge)
                        }

                        ActivePlanStatusCard(
                            title = statusTitle,
                            subtitle = statusSubtitle,
                            badgeText = badgeText,
                            isExpiringWarning = isExpiringSoon,
                            isDark = isDark
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        UnlockedBenefitsCard(isDark = isDark)

                        Spacer(modifier = Modifier.height(22.dp))

                        Text(
                            text = stringResource(id = R.string.paywall_upgrade_your_plan),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp)
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        if (activeTier == ActivePremiumTier.MONTHLY || isExpiringSoon) {
                            // Monthly user (or Yearly expiring soon): Yearly + Lifetime upgrade cards
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                PlanPackCard(
                                    title = stringResource(id = R.string.plan_pro_yearly),
                                    price = yearlyPrice,
                                    period = stringResource(id = R.string.period_short_year),
                                    strikePrice = yearlyStrikePrice,
                                    perMonthLabel = yearlyPerMonth,
                                    saveBadge = stringResource(id = R.string.plan_save_percent, yearlySavePercent),
                                    isPopular = true,
                                    selected = uiState.selectedPlan == PaywallPlanOption.YEARLY,
                                    isDark = isDark,
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        viewModel.selectPlan(PaywallPlanOption.YEARLY)
                                    },
                                    modifier = Modifier.weight(1.1f)
                                )

                                PlanPackCard(
                                    title = stringResource(id = R.string.plan_pro_lifetime),
                                    price = lifetimePrice,
                                    period = stringResource(id = R.string.period_short_once),
                                    strikePrice = null,
                                    perMonthLabel = null,
                                    saveBadge = null,
                                    isPopular = false,
                                    selected = uiState.selectedPlan == PaywallPlanOption.LIFETIME,
                                    isDark = isDark,
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        viewModel.selectPlan(PaywallPlanOption.LIFETIME)
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        } else {
                            // Yearly user: sleek wide Lifetime Upgrade card
                            WideLifetimeUpgradeCard(
                                price = lifetimePrice,
                                selected = uiState.selectedPlan == PaywallPlanOption.LIFETIME,
                                isDark = isDark,
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    viewModel.selectPlan(PaywallPlanOption.LIFETIME)
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun ActivePlanStatusCard(
    title: String,
    subtitle: String,
    badgeText: String,
    isExpiringWarning: Boolean,
    isDark: Boolean
) {
    val infiniteTransition = rememberInfiniteTransition(label = "active_plan_wave_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "active_plan_wave_phase"
    )

    val cardBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        Color.White
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.dimen_120)),
        shape = WavyShape(phaseOffset = phase),
        colors = CardDefaults.cardColors(containerColor = cardBg),
        border = BorderStroke(
            dimensionResource(id = R.dimen.spacing_xs),
            MaterialTheme.colorScheme.primary.copy(alpha = if (isDark) 0.5f else 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.Center
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(8.dp))

                Surface(
                    shape = CircleShape,
                    color = if (isExpiringWarning) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        MaterialTheme.colorScheme.primary
                    }
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (isExpiringWarning) {
                            MaterialTheme.colorScheme.onErrorContainer
                        } else {
                            MaterialTheme.colorScheme.onPrimary
                        },
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun UnlockedBenefitsCard(isDark: Boolean) {
    val cardBg = if (isDark) MaterialTheme.colorScheme.surfaceContainerLow else Color.White

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 16.dp)
        ) {
            Text(
                text = stringResource(id = R.string.paywall_unlocked_benefits),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 12.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                PREMIUM_FEATURE_ROWS.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = row.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = stringResource(id = row.titleRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        PlanStatusCircle(included = true)
                    }
                }
            }
        }
    }
}

@Composable
private fun WideLifetimeUpgradeCard(
    price: String,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    val fillBrush = if (isDark) {
        Brush.horizontalGradient(
            colors = listOf(
                lerp(surfaceHigh, primary, 0.22f),
                lerp(surfaceLow, tertiary, 0.12f)
            )
        )
    } else {
        Brush.horizontalGradient(
            colors = listOf(
                lerp(Color.White, primary, 0.15f),
                Color.White
            )
        )
    }

    val borderBrush = Brush.linearGradient(
        colors = listOf(primary, lerp(primary, tertiary, 0.5f))
    )
    val cardShape = RoundedCornerShape(20.dp)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(cardShape)
            .background(fillBrush)
            .border(width = if (selected) 2.dp else 1.dp, brush = borderBrush, shape = cardShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.plan_pro_lifetime),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = primary
                )
                Text(
                    text = stringResource(id = R.string.plan_lifetime_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = price,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = R.string.period_short_once),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (selected) {
                    PlanStatusCircle(included = true)
                }
            }
        }
    }
}

@Composable
private fun PlanComparisonCard(isDark: Boolean) {
    // 100% opaque surface color so corners blend cleanly against the gradient in both modes
    val cardBg = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else {
        Color.White
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = cardBg,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 18.dp)
        ) {
            // Header Row: "Choose your plan" | Free | [Premium]
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(id = R.string.paywall_choose_plan),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Box(
                    modifier = Modifier.width(50.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.plan_free_title),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                Box(
                    modifier = Modifier.width(76.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(id = R.string.title_satmeasure_pro),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 14.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // Feature Rows
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                PREMIUM_FEATURE_ROWS.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = row.icon,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.85f),
                                modifier = Modifier.size(21.dp)
                            )
                            Text(
                                text = stringResource(id = row.titleRes),
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        Box(
                            modifier = Modifier.width(50.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PlanStatusCircle(included = row.includedInFree)
                        }

                        Spacer(modifier = Modifier.width(8.dp))

                        Box(
                            modifier = Modifier.width(76.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PlanStatusCircle(included = row.includedInPremium)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PlanStatusCircle(included: Boolean) {
    if (included) {
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primary),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.size(14.dp)
            )
        }
    } else {
        Box(
            modifier = Modifier
                .size(23.dp)
                .clip(CircleShape)
                .border(
                    width = 1.2.dp,
                    color = MaterialTheme.colorScheme.outlineVariant,
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Close,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.size(13.dp)
            )
        }
    }
}

@Composable
private fun PlanPackCard(
    title: String,
    price: String,
    period: String,
    strikePrice: String?,
    perMonthLabel: String?,
    saveBadge: String?,
    isPopular: Boolean,
    selected: Boolean,
    isDark: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardScale by animateFloatAsState(
        targetValue = when {
            selected && isPopular -> 1.035f
            selected -> 1.025f
            else -> 1f
        },
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "pack_scale"
    )

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val surfaceLow = MaterialTheme.colorScheme.surfaceContainerLow
    val surfaceMid = MaterialTheme.colorScheme.surfaceContainer
    val surfaceHigh = MaterialTheme.colorScheme.surfaceContainerHigh

    // 100% OPAQUE gradient stops via lerp() so rounded corners NEVER bleed or show muddy boxes in dark/light mode
    val cardFillBrush = if (selected) {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    lerp(surfaceHigh, primary, 0.24f),
                    lerp(surfaceMid, primary, 0.12f),
                    lerp(surfaceLow, tertiary, 0.08f)
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    lerp(Color.White, primary, 0.16f),
                    lerp(Color.White, primary, 0.07f),
                    Color.White
                )
            )
        }
    } else {
        if (isDark) {
            Brush.verticalGradient(
                colors = listOf(
                    surfaceMid,
                    surfaceLow
                )
            )
        } else {
            Brush.verticalGradient(
                colors = listOf(
                    Color.White,
                    surfaceLow
                )
            )
        }
    }

    val borderBrush = if (selected) {
        Brush.linearGradient(
            colors = listOf(
                primary,
                lerp(primary, tertiary, 0.5f),
                primary.copy(alpha = 0.7f)
            )
        )
    } else if (isPopular) {
        Brush.linearGradient(
            colors = listOf(
                primary.copy(alpha = 0.5f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            )
        )
    } else {
        Brush.linearGradient(
            colors = listOf(
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
            )
        )
    }

    val titleColor = if (selected) {
        primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }
    val priceColor = MaterialTheme.colorScheme.onSurface
    val mutedColor = MaterialTheme.colorScheme.onSurfaceVariant

    val cardShape = RoundedCornerShape(20.dp)
    val cardHeight = if (isPopular) 152.dp else 132.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            },
        contentAlignment = Alignment.TopCenter
    ) {
        val lightElevation = if (!isDark && selected) 4.dp else if (!isDark && isPopular) 2.dp else 0.dp

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 11.dp)
                .height(cardHeight)
                .then(
                    if (lightElevation > 0.dp) {
                        Modifier.shadow(elevation = lightElevation, shape = cardShape)
                    } else {
                        Modifier
                    }
                )
                .clip(cardShape)
                .background(cardFillBrush)
                .border(
                    width = if (selected) 2.dp else 1.dp,
                    brush = borderBrush,
                    shape = cardShape
                )
                .clickable(onClick = onClick)
        ) {
            AnimatedVisibility(
                visible = selected,
                enter = fadeIn(tween(180)) + scaleIn(initialScale = 0.6f, animationSpec = tween(180)),
                exit = fadeOut(tween(140)) + scaleOut(targetScale = 0.6f, animationSpec = tween(140)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(top = if (isPopular) 12.dp else 8.dp, end = 8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        start = 8.dp,
                        end = 8.dp,
                        top = if (isPopular) 16.dp else 14.dp,
                        bottom = 12.dp
                    ),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = if (selected || isPopular) FontWeight.Bold else FontWeight.Medium,
                    color = titleColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (strikePrice != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = strikePrice,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 11.sp,
                            textDecoration = TextDecoration.LineThrough
                        ),
                        color = mutedColor.copy(alpha = 0.75f),
                        maxLines = 1
                    )
                } else {
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Text(
                    text = price,
                    style = if (isPopular) {
                        MaterialTheme.typography.headlineSmall
                    } else {
                        MaterialTheme.typography.titleLarge
                    },
                    fontWeight = FontWeight.ExtraBold,
                    color = priceColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = period,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                    color = mutedColor,
                    maxLines = 1
                )

                if (perMonthLabel != null && saveBadge != null) {
                    Spacer(modifier = Modifier.height(7.dp))
                    Surface(
                        shape = CircleShape,
                        color = if (selected) {
                            primary
                        } else {
                            MaterialTheme.colorScheme.primaryContainer
                        }
                    ) {
                        Text(
                            text = "$perMonthLabel · $saveBadge",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            fontWeight = FontWeight.Bold,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimary
                            } else {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }
            }
        }

        if (isPopular) {
            Box(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(primary, tertiary)
                        )
                    )
                    .padding(horizontal = 12.dp, vertical = 3.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.plan_recommended_badge),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 10.sp,
                        letterSpacing = 0.4.sp
                    ),
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onPrimary,
                    maxLines = 1
                )
            }
        }
    }
}
