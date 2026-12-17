package com.pixxelight.satmeasure.ui.paywall

import android.widget.Toast
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.billing.BillingActionResult
import com.pixxelight.satmeasure.domain.model.SubscriptionPlan
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.dialogs.GoogleSignInGateDialog
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.findActivity
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

private enum class PendingBillingAction {
    PURCHASE,
    RESTORE
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PaywallScreen(
    onBackClick: () -> Unit,
    authViewModel: AuthViewModel,
    viewModel: PaywallViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val activity = context.findActivity()
    val scope = rememberCoroutineScope()

    val uiState by viewModel.uiState.collectAsState()
    val entitlement by viewModel.entitlementState.collectAsState()
    val offerings by viewModel.offeringsState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    var pendingActionAfterSignIn by remember { mutableStateOf<PendingBillingAction?>(null) }
    var showNoInternetDialog by remember { mutableStateOf(false) }

    val isIndia = uiState.isIndiaRegion
    val freePrice = if (isIndia) "₹0" else "$0"
    val monthlyPrice = offerings.monthlyPackage?.product?.price?.formatted
        ?: if (isIndia) "₹39" else "$1.99"
    val yearlyPrice = offerings.yearlyPackage?.product?.price?.formatted
        ?: if (isIndia) "₹299" else "$14.99"
    val lifetimePrice = offerings.lifetimePackage?.product?.price?.formatted
        ?: if (isIndia) "₹799" else "$29.99"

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

    // 2 Horizontal Cards: Page 0 = Free, Page 1 = Premium (opens directly on Premium with Free peeking left)
    val pagerState = rememberPagerState(initialPage = 1, pageCount = { 2 })

    val selectedPriceText = when (uiState.selectedPlan) {
        PaywallPlanOption.MONTHLY -> "$monthlyPrice ${stringResource(id = R.string.period_short_month)}"
        PaywallPlanOption.YEARLY -> "$yearlyPrice ${stringResource(id = R.string.period_short_year)}"
        PaywallPlanOption.LIFETIME -> "$lifetimePrice · ${stringResource(id = R.string.period_short_once)}"
    }

    val selectedBillingNote = when (uiState.selectedPlan) {
        PaywallPlanOption.MONTHLY -> stringResource(id = R.string.plan_monthly_note)
        PaywallPlanOption.YEARLY -> if (isIndia) {
            stringResource(id = R.string.plan_yearly_prepaid_india_note)
        } else {
            stringResource(id = R.string.plan_yearly_global_note)
        }
        PaywallPlanOption.LIFETIME -> stringResource(id = R.string.plan_lifetime_note)
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 24.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (canRenewOrUpgrade) {
                        Button(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                if (pagerState.currentPage != 1) {
                                    scope.launch { pagerState.animateScrollToPage(1) }
                                    return@Button
                                }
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
                                    .padding(vertical = 14.dp, horizontal = 18.dp),
                                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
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
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState()),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(6.dp))

            // Minimal Tier Switcher Pill synced with Horizontal 2-Card Pager
            TierPillSwitcher(
                selectedPage = pagerState.currentPage,
                onSelectPage = { page ->
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    scope.launch { pagerState.animateScrollToPage(page) }
                }
            )

            Spacer(modifier = Modifier.height(20.dp))

            // 2 Horizontal Cards: Free (Left) & Premium (Right, default focused)
            HorizontalPager(
                state = pagerState,
                contentPadding = PaddingValues(horizontal = 24.dp),
                pageSpacing = 14.dp,
                verticalAlignment = Alignment.Top,
                modifier = Modifier.fillMaxWidth()
            ) { page ->
                val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                    .absoluteValue.coerceIn(0f, 1f)
                val scale = 1f - (0.04f * pageOffset)
                val alpha = 1f - (0.22f * pageOffset)

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            this.alpha = alpha
                        }
                ) {
                    if (page == 0) {
                        FreeTierCard(
                            price = freePrice,
                            isCurrentPlan = !entitlement.isPro
                        )
                    } else {
                        PremiumTierCard(
                            isActive = entitlement.isPro,
                            daysUntilExpiry = daysUntilExpiry,
                            selectedPlan = uiState.selectedPlan,
                            monthlyPrice = monthlyPrice,
                            yearlyPrice = yearlyPrice,
                            lifetimePrice = lifetimePrice,
                            onSelectPlan = { option ->
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                viewModel.selectPlan(option)
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Subtle page indicator dots
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(2) { idx ->
                    val active = pagerState.currentPage == idx
                    Box(
                        modifier = Modifier
                            .height(6.dp)
                            .width(if (active) 22.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant
                            )
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))
        }
    }
}

@Composable
private fun TierPillSwitcher(
    selectedPage: Int,
    onSelectPage: (Int) -> Unit
) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
    ) {
        Row(
            modifier = Modifier.padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TierPillTab(
                label = stringResource(id = R.string.plan_free_title),
                selected = selectedPage == 0,
                showCrown = false,
                onClick = { onSelectPage(0) }
            )
            TierPillTab(
                label = stringResource(id = R.string.title_satmeasure_pro),
                selected = selectedPage == 1,
                showCrown = true,
                onClick = { onSelectPage(1) }
            )
        }
    }
}

@Composable
private fun TierPillTab(
    label: String,
    selected: Boolean,
    showCrown: Boolean,
    onClick: () -> Unit
) {
    val bg by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "tier_tab_bg"
    )
    val contentColor by animateColorAsState(
        targetValue = if (selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        animationSpec = tween(220, easing = FastOutSlowInEasing),
        label = "tier_tab_fg"
    )

    Row(
        modifier = Modifier
            .clip(CircleShape)
            .background(bg)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (showCrown) {
            Icon(
                imageVector = Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.primary else contentColor,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = contentColor
        )
    }
}

@Composable
private fun FreeTierCard(
    price: String,
    isCurrentPlan: Boolean
) {
    val includedPoints = listOf(
        R.string.free_point_measurements,
        R.string.free_point_units,
        R.string.free_point_cloud,
        R.string.free_point_pdf
    )
    val limitedPoints = listOf(
        R.string.free_point_watermark,
        R.string.free_point_ads
    )

    Surface(
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(id = R.string.plan_free_title),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                if (isCurrentPlan) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest
                    ) {
                        Text(
                            text = stringResource(id = R.string.plan_current_badge),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Clean price block matching height rhythm of Premium price strip
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = price,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = R.string.period_short_once),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(bottom = 4.dp)
                    )
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 18.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                includedPoints.forEach { resId ->
                    BenefitPointRow(
                        title = stringResource(id = resId),
                        included = true,
                        emphasized = false
                    )
                }
                limitedPoints.forEach { resId ->
                    BenefitPointRow(
                        title = stringResource(id = resId),
                        included = false,
                        emphasized = false
                    )
                }
            }
        }
    }
}

@Composable
private fun PremiumTierCard(
    isActive: Boolean,
    daysUntilExpiry: Long?,
    selectedPlan: PaywallPlanOption,
    monthlyPrice: String,
    yearlyPrice: String,
    lifetimePrice: String,
    onSelectPlan: (PaywallPlanOption) -> Unit
) {
    val premiumPoints = listOf(
        R.string.premium_point_ad_free,
        R.string.premium_point_cloud,
        R.string.premium_point_pdf,
        R.string.premium_point_no_watermark,
        R.string.premium_point_branding,
        R.string.premium_point_sync
    )

    val primary = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val cardBorder = Brush.linearGradient(
        colors = listOf(
            primary.copy(alpha = 0.75f),
            tertiary.copy(alpha = 0.45f),
            primary.copy(alpha = 0.25f)
        )
    )
    val cardGlow = Brush.verticalGradient(
        colors = listOf(
            primary.copy(alpha = 0.09f),
            Color.Transparent
        )
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(28.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .background(cardGlow)
            .border(width = 1.5.dp, brush = cardBorder, shape = RoundedCornerShape(28.dp))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(22.dp)
        ) {
            // Premium Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WorkspacePremium,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Text(
                        text = stringResource(id = R.string.title_satmeasure_pro),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                if (isActive) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary
                    ) {
                        Text(
                            text = if (daysUntilExpiry != null && daysUntilExpiry <= 7L) {
                                "${daysUntilExpiry}d"
                            } else {
                                stringResource(id = R.string.plan_active_badge)
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Compact 3-Option Price Row inside Premium Card (Monthly / Yearly / Lifetime)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CompactPriceTile(
                    label = stringResource(id = R.string.plan_pro_monthly),
                    price = monthlyPrice,
                    period = stringResource(id = R.string.period_short_month),
                    tag = null,
                    selected = selectedPlan == PaywallPlanOption.MONTHLY,
                    onClick = { onSelectPlan(PaywallPlanOption.MONTHLY) },
                    modifier = Modifier.weight(1f)
                )
                CompactPriceTile(
                    label = stringResource(id = R.string.plan_pro_yearly),
                    price = yearlyPrice,
                    period = stringResource(id = R.string.period_short_year),
                    tag = stringResource(id = R.string.plan_best_tag),
                    selected = selectedPlan == PaywallPlanOption.YEARLY,
                    onClick = { onSelectPlan(PaywallPlanOption.YEARLY) },
                    modifier = Modifier.weight(1f)
                )
                CompactPriceTile(
                    label = stringResource(id = R.string.plan_pro_lifetime),
                    price = lifetimePrice,
                    period = stringResource(id = R.string.period_short_once),
                    tag = null,
                    selected = selectedPlan == PaywallPlanOption.LIFETIME,
                    onClick = { onSelectPlan(PaywallPlanOption.LIFETIME) },
                    modifier = Modifier.weight(1f)
                )
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 18.dp),
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            )

            // Title-only Benefit Points
            Column(verticalArrangement = Arrangement.spacedBy(13.dp)) {
                premiumPoints.forEach { resId ->
                    BenefitPointRow(
                        title = stringResource(id = resId),
                        included = true,
                        emphasized = true
                    )
                }
            }
        }
    }
}

@Composable
private fun CompactPriceTile(
    label: String,
    price: String,
    period: String,
    tag: String?,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "price_tile_bg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (selected) {
            MaterialTheme.colorScheme.primary
        } else {
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
        },
        animationSpec = tween(200, easing = FastOutSlowInEasing),
        label = "price_tile_border"
    )

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        color = bgColor,
        border = BorderStroke(if (selected) 1.8.dp else 1.dp, borderColor),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (tag != null) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary
                ) {
                    Text(
                        text = tag,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            letterSpacing = 0.6.sp
                        ),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimary,
                        maxLines = 1,
                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(17.dp))
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(4.dp))

            Text(
                text = price,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = period,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun BenefitPointRow(
    title: String,
    included: Boolean,
    emphasized: Boolean
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(
                    when {
                        included && emphasized -> MaterialTheme.colorScheme.primaryContainer
                        included -> MaterialTheme.colorScheme.surfaceContainerHighest
                        else -> MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = if (included) Icons.Rounded.Check else Icons.Rounded.Close,
                contentDescription = null,
                tint = when {
                    included && emphasized -> MaterialTheme.colorScheme.primary
                    included -> MaterialTheme.colorScheme.onSurfaceVariant
                    else -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
                },
                modifier = Modifier.size(14.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = if (included && emphasized) FontWeight.Medium else FontWeight.Normal,
            color = if (included) {
                MaterialTheme.colorScheme.onSurface
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
