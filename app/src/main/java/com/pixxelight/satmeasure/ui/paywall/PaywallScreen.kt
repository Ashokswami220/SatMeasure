package com.pixxelight.satmeasure.ui.paywall

import android.app.Activity
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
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
    val yearlyPrice = offerings.yearlyPackage?.product?.price?.formatted
        ?: if (isIndia) "₹299" else "$14.99"
    val monthlyPrice = offerings.monthlyPackage?.product?.price?.formatted
        ?: if (isIndia) "₹39" else "$1.99"
    val lifetimePrice = offerings.lifetimePackage?.product?.price?.formatted
        ?: if (isIndia) "₹799" else "$29.99"

    val msgProUnlocked = stringResource(id = R.string.msg_pro_unlocked)
    val msgProRestored = stringResource(id = R.string.msg_pro_restored)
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
                        Toast.makeText(context, msgProUnlocked, Toast.LENGTH_LONG).show()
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
                        if (result.isProActive) msgProRestored else msgNoPurchasesFound,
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

    // Require Google Sign-In before purchase/restore so Pro stays attached to the user's account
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
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Active Pro banner (plus renewal reminder if prepaid Pro ends within 7 days)
            if (entitlement.isPro) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Column {
                            Text(
                                text = stringResource(id = R.string.title_pro_active),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (daysUntilExpiry != null && daysUntilExpiry <= 7L) {
                                    stringResource(id = R.string.desc_pro_expires_in_days, daysUntilExpiry)
                                } else {
                                    stringResource(id = R.string.desc_pro_active)
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Hero header
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .size(56.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(30.dp)
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = stringResource(id = R.string.paywall_headline),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = stringResource(id = R.string.paywall_subtitle),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            // Pro Benefits Card
            Card(
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PaywallBenefitRow(
                        icon = Icons.Default.Block,
                        title = stringResource(id = R.string.paywall_feat_ad_free_title),
                        subtitle = stringResource(id = R.string.paywall_feat_ad_free_desc)
                    )
                    PaywallBenefitRow(
                        icon = Icons.Default.CloudDone,
                        title = stringResource(id = R.string.paywall_feat_cloud_title),
                        subtitle = stringResource(id = R.string.paywall_feat_cloud_desc)
                    )
                    PaywallBenefitRow(
                        icon = Icons.Default.PictureAsPdf,
                        title = stringResource(id = R.string.paywall_feat_pdf_title),
                        subtitle = stringResource(id = R.string.paywall_feat_pdf_desc)
                    )
                    PaywallBenefitRow(
                        icon = Icons.Default.Badge,
                        title = stringResource(id = R.string.paywall_feat_branding_title),
                        subtitle = stringResource(id = R.string.paywall_feat_branding_desc)
                    )
                }
            }

            // Plan Selector Cards
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                PaywallPlanCard(
                    title = stringResource(id = R.string.plan_pro_yearly),
                    price = yearlyPrice,
                    period = stringResource(id = R.string.period_per_year),
                    subtitle = if (isIndia) {
                        stringResource(id = R.string.plan_yearly_prepaid_india_note)
                    } else {
                        stringResource(id = R.string.plan_yearly_global_note)
                    },
                    badge = stringResource(id = R.string.badge_best_value),
                    selected = uiState.selectedPlan == PaywallPlanOption.YEARLY,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        viewModel.selectPlan(PaywallPlanOption.YEARLY)
                    }
                )

                PaywallPlanCard(
                    title = stringResource(id = R.string.plan_pro_monthly),
                    price = monthlyPrice,
                    period = stringResource(id = R.string.period_per_month),
                    subtitle = stringResource(id = R.string.plan_monthly_note),
                    badge = null,
                    selected = uiState.selectedPlan == PaywallPlanOption.MONTHLY,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        viewModel.selectPlan(PaywallPlanOption.MONTHLY)
                    }
                )

                PaywallPlanCard(
                    title = stringResource(id = R.string.plan_pro_lifetime),
                    price = lifetimePrice,
                    period = stringResource(id = R.string.period_one_time),
                    subtitle = stringResource(id = R.string.plan_lifetime_note),
                    badge = stringResource(id = R.string.badge_pay_once),
                    selected = uiState.selectedPlan == PaywallPlanOption.LIFETIME,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        viewModel.selectPlan(PaywallPlanOption.LIFETIME)
                    }
                )
            }

            // Free tier reminder
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = stringResource(id = R.string.paywall_free_tier_note),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }

            // Primary CTA button (wired to RevenueCat + Google Play Billing)
            Button(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    if (!viewModel.isOnline()) {
                        showNoInternetDialog = true
                        return@Button
                    }
                    if (authState.currentUser == null) {
                        pendingActionAfterSignIn = PendingBillingAction.PURCHASE
                    } else {
                        launchPurchase()
                    }
                },
                enabled = canRenewOrUpgrade && !uiState.isProcessingPurchase && !uiState.isRestoring,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp)
            ) {
                if (uiState.isProcessingPurchase) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    val ctaLabel = when {
                        !canRenewOrUpgrade -> stringResource(id = R.string.title_pro_active)
                        uiState.selectedPlan == PaywallPlanOption.YEARLY ->
                            stringResource(id = R.string.action_continue_with_price, "$yearlyPrice / yr")

                        uiState.selectedPlan == PaywallPlanOption.MONTHLY ->
                            stringResource(id = R.string.action_continue_with_price, "$monthlyPrice / mo")

                        else ->
                            stringResource(id = R.string.action_continue_with_price, lifetimePrice)
                    }
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            // Restore purchases & Play Billing footnote
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                TextButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        if (!viewModel.isOnline()) {
                            showNoInternetDialog = true
                            return@TextButton
                        }
                        if (authState.currentUser == null) {
                            pendingActionAfterSignIn = PendingBillingAction.RESTORE
                        } else {
                            launchRestore()
                        }
                    },
                    enabled = !uiState.isProcessingPurchase && !uiState.isRestoring
                ) {
                    if (uiState.isRestoring) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(text = stringResource(id = R.string.action_restore_purchases))
                }
                Text(
                    text = stringResource(id = R.string.paywall_play_billing_footer),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun PaywallBenefitRow(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Row(
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier
                .padding(top = 2.dp)
                .size(20.dp)
        )
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun PaywallPlanCard(
    title: String,
    price: String,
    period: String,
    subtitle: String,
    badge: String?,
    selected: Boolean,
    onClick: () -> Unit
) {
    val borderColor = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outlineVariant
    }
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
    } else {
        MaterialTheme.colorScheme.surface
    }

    Card(
        shape = RoundedCornerShape(18.dp),
        border = BorderStroke(if (selected) 2.dp else 1.dp, borderColor),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    if (badge != null) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = badge,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = price,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = period,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
