package com.pixxelight.satmeasure.ui.paywall

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.SquareFoot
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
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
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.dialogs.GoogleSignInGateDialog
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.findActivity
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onBackClick: () -> Unit,
    authViewModel: AuthViewModel,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context.findActivity()

    val uiState by viewModel.uiState.collectAsState()
    val entitlement by viewModel.entitlementState.collectAsState()
    val offerings by viewModel.offeringsState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    var pendingActionAfterSignIn by remember { mutableStateOf<PendingBillingAction?>(null) }
    var showNoInternetDialog by remember { mutableStateOf(false) }

    val isIndia = uiState.isIndiaRegion
    // In Release builds, Google Play Billing always returns exact localized currency (INR for India Play
    // accounts, USD/local outside India). In Debug builds, RevenueCat's Test Store always returns USD
    // test prices ($1.99/$14.99/$29.99), so show India ₹ preview prices when testing on an Indian device.
    val showDebugIndiaPreview = BuildConfig.DEBUG && isIndia
    val monthlyPrice = if (showDebugIndiaPreview) {
        "₹39"
    } else {
        offerings.monthlyPackage?.product?.price?.formatted
            ?: if (isIndia) "₹39" else "$1.99"
    }
    val yearlyPrice = if (showDebugIndiaPreview) {
        "₹299"
    } else {
        offerings.yearlyPackage?.product?.price?.formatted
            ?: if (isIndia) "₹299" else "$14.99"
    }
    val lifetimePrice = if (showDebugIndiaPreview) {
        "₹799"
    } else {
        offerings.lifetimePackage?.product?.price?.formatted
            ?: if (isIndia) "₹799" else "$29.99"
    }

    val isInrPricing = yearlyPrice.contains("₹")
    val yearlyStrikePrice = if (isInrPricing) "₹468" else "$23.88"
    val yearlyPerMonth = if (isInrPricing) {
        "₹25${stringResource(id = R.string.period_short_month)}"
    } else {
        "$1.25${stringResource(id = R.string.period_short_month)}"
    }
    val yearlySavePercent = if (isInrPricing) 36 else 37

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
    val canRenewOrUpgrade = !entitlement.isPro ||
        (entitlement.plan == SubscriptionPlan.PRO && daysUntilExpiry != null && daysUntilExpiry <= 7L)

    fun launchPurchase() {
        val act = activity ?: return
        viewModel.purchaseSelectedPlan(act) { result ->
            when (result) {
                is BillingActionResult.Success -> {
                    if (result.isProActive) {
                        Toast.makeText(context, msgUnlocked, Toast.LENGTH_LONG).show()
                    }
                }
                BillingActionResult.Cancelled -> Unit
                is BillingActionResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    fun launchRestore() {
        viewModel.restorePurchases { result ->
            when (result) {
                is BillingActionResult.Success -> {
                    Toast.makeText(
                        context,
                        if (result.isProActive) msgRestored else msgNoPurchasesFound,
                        Toast.LENGTH_LONG
                    ).show()
                }
                BillingActionResult.Cancelled -> Unit
                is BillingActionResult.Error -> {
                    Toast.makeText(context, result.message, Toast.LENGTH_LONG).show()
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
                    title = {},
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
                    if (canRenewOrUpgrade) {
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
                                    text = stringResource(
                                        id = R.string.action_continue_with_price,
                                        selectedPriceText
                                    ),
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
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 14.dp, horizontal = 16.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = stringResource(id = R.string.title_pro_active),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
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
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Spacious minimal Hero Title (keeps top bar uncluttered and airy)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp, start = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(11.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.title_satmeasure_pro),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // 1. Clean Comparison Card with generous breathing room
                PlanComparisonCard(isDark = isDark)

                // 2. Three Horizontal Premium Plan Cards (Monthly · Popular Yearly · Lifetime)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PlanPackCard(
                        title = stringResource(id = R.string.plan_pro_monthly),
                        price = monthlyPrice,
                        period = stringResource(id = R.string.period_short_month),
                        strikePrice = null,
                        perMonthLabel = null,
                        saveBadge = null,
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
                        perMonthLabel = yearlyPerMonth,
                        saveBadge = stringResource(id = R.string.plan_save_percent, yearlySavePercent),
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

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun PlanComparisonCard(isDark: Boolean) {
    val rows = remember {
        listOf(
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
    }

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
                rows.forEach { row ->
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
            // Crisp light-luxury gradient harmonious with light theme (no harsh black card)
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
    val cardHeight = if (isPopular) 164.dp else 132.dp

    Box(
        modifier = modifier
            .graphicsLayer {
                scaleX = cardScale
                scaleY = cardScale
            },
        contentAlignment = Alignment.TopCenter
    ) {
        // Note: Use zero shadow in Dark mode (tonal elevation + border keeps corners razor-sharp with zero bleed)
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
            // Selection check badge at top-right (separate from Popular pill)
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

        // Floating Popular badge on top edge of center Yearly card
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
