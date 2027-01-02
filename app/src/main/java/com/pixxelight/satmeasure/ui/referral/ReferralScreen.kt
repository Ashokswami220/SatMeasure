package com.pixxelight.satmeasure.ui.referral

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.domain.referral.CoinLedgerEntry
import com.pixxelight.satmeasure.domain.referral.PayoutRequestItem
import com.pixxelight.satmeasure.domain.referral.ProCatalogOption
import com.pixxelight.satmeasure.domain.referral.ReferralItem
import com.pixxelight.satmeasure.domain.referral.ReferralPolicy
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.utils.GlobalToastManager
import com.pixxelight.satmeasure.utils.HapticHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatShortDate(millis: Long?): String {
    if (millis == null || millis <= 0L) return ""
    return SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(millis))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReferralScreen(
    onBackClick: () -> Unit,
    authViewModel: AuthViewModel,
    referralViewModel: ReferralViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val state by referralViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    var showRulesDialog by remember { mutableStateOf(false) }
    var pendingRedeemItem by remember { mutableStateOf<ProCatalogOption?>(null) }
    var manualCodeInput by rememberSaveable { mutableStateOf("") }

    // Withdrawal form state
    var showWithdrawForm by rememberSaveable { mutableStateOf(false) }
    var withdrawMethod by rememberSaveable { mutableStateOf("UPI") }
    var withdrawCoinsInput by rememberSaveable { mutableStateOf("") }
    var upiIdInput by rememberSaveable { mutableStateOf("") }
    var bankNameInput by rememberSaveable { mutableStateOf("") }
    var bankAccountInput by rememberSaveable { mutableStateOf("") }
    var bankIfscInput by rememberSaveable { mutableStateOf("") }

    // History sub-tab: 0 = Referrals, 1 = Coin History
    var historyTab by rememberSaveable { mutableStateOf(0) }

    LaunchedEffect(Unit) {
        referralViewModel.events.collect { event ->
            when (event) {
                is ReferralUiEvent.Toast -> {
                    GlobalToastManager.showToast(
                        message = event.message,
                        icon = if (event.isError) Icons.Default.ErrorOutline else Icons.Default.CheckCircle,
                        durationMillis = 3600L
                    )
                }
                is ReferralUiEvent.ProUnlocked -> {
                    GlobalToastManager.showToast(
                        message = "${event.label} unlocked! Enjoy PinPlot Pro.",
                        icon = Icons.Rounded.AutoAwesome,
                        durationMillis = 4200L
                    )
                }
            }
        }
    }

    val config = state.config
    val wallet = state.wallet
    val inviterRs = ReferralPolicy.formatRupeeValue(config.referrerReward, config.coinsPerRupee)
    val inviteeRs = ReferralPolicy.formatRupeeValue(config.inviteeReward, config.coinsPerRupee)
    val balanceRs = ReferralPolicy.formatRupeeValue(wallet.balance, config.coinsPerRupee)
    val minWithdrawRs = ReferralPolicy.coinsToRupees(config.minWithdrawCoins, config.coinsPerRupee)

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = R.string.title_invite_and_earn),
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onBackClick()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(id = R.string.cd_back)
                        )
                    }
                },
                actions = {
                    IconButton(onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        showRulesDialog = true
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Outlined.HelpOutline,
                            contentDescription = stringResource(id = R.string.referral_rules_title)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .navigationBarsPadding(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // 1. Hero Header + Reward Summary Card (live from appConfig/referral)
            item {
                val primary = MaterialTheme.colorScheme.primary
                val tertiary = MaterialTheme.colorScheme.tertiary
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(22.dp),
                    color = Color.Transparent
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        primary,
                                        primary.copy(alpha = 0.85f),
                                        tertiary.copy(alpha = 0.9f)
                                    )
                                )
                            )
                            .padding(20.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = Color.White.copy(alpha = 0.2f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CardGiftcard,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier
                                            .padding(8.dp)
                                            .size(20.dp)
                                    )
                                }
                                Text(
                                    text = stringResource(id = R.string.referral_hero_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }

                            Text(
                                text = stringResource(
                                    id = R.string.referral_reward_summary,
                                    config.referrerReward,
                                    inviterRs,
                                    config.inviteeReward,
                                    inviteeRs,
                                    config.coinsPerRupee
                                ),
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.94f),
                                fontWeight = FontWeight.Medium
                            )

                            if (state.isSignedIn) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column {
                                            Text(
                                                text = stringResource(id = R.string.referral_wallet_balance),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f)
                                            )
                                            Row(
                                                verticalAlignment = Alignment.Bottom,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "${wallet.balance}",
                                                    style = MaterialTheme.typography.headlineMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = Color.White
                                                )
                                                Text(
                                                    text = "Pixxel Coins ($balanceRs)",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White.copy(alpha = 0.9f),
                                                    modifier = Modifier.padding(bottom = 4.dp)
                                                )
                                            }
                                        }
                                        Column(horizontalAlignment = Alignment.End) {
                                            if (wallet.pendingCoins > 0) {
                                                Text(
                                                    text = "+${wallet.pendingCoins} pending",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = Color(0xFFFFF3B0)
                                                )
                                            }
                                            if (wallet.held > 0) {
                                                Text(
                                                    text = "${wallet.held} held",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = Color.White.copy(alpha = 0.85f)
                                                )
                                            }
                                            Text(
                                                text = "${wallet.referralCount} confirmed",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color.White.copy(alpha = 0.85f)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2. Signed-out Gate
            if (!state.isSignedIn) {
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = stringResource(id = R.string.referral_sign_in_prompt),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Button(
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                    authViewModel.signInWithGoogle(context)
                                },
                                enabled = !authState.isLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (authState.isLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Text(stringResource(id = R.string.action_sign_in_with_google))
                                }
                            }
                        }
                    }
                }
            }

            // 3. How It Works (3 steps)
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = stringResource(id = R.string.referral_how_it_works),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold
                        )
                        HowItWorksStep(
                            number = "1",
                            text = stringResource(id = R.string.referral_step_1)
                        )
                        HowItWorksStep(
                            number = "2",
                            text = stringResource(id = R.string.referral_step_2)
                        )
                        HowItWorksStep(
                            number = "3",
                            text = stringResource(
                                id = R.string.referral_step_3,
                                config.referrerReward,
                                inviterRs,
                                config.holdHours
                            )
                        )
                    }
                }
            }

            if (state.isSignedIn) {
                // 4. Share Link & Code Card
                item {
                    val code = state.profile.referralCode
                    val shareUrl = state.profile.shareUrl.ifBlank {
                        if (code.isNotBlank()) "https://pinplot.pixxelight.com/r/$code" else ""
                    }
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.referral_your_code),
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    if (state.isLoadingProfile && code.isBlank()) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp
                                        )
                                    } else {
                                        Text(
                                            text = code.ifBlank { "—" },
                                            style = MaterialTheme.typography.titleLarge,
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.ExtraBold,
                                            letterSpacing = 2.sp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    TextButton(
                                        enabled = code.isNotBlank(),
                                        onClick = {
                                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                            copyToClipboard(context, "Referral Code", code)
                                            GlobalToastManager.showToast(
                                                message = "Code $code copied!",
                                                icon = Icons.Default.CheckCircle
                                            )
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentCopy,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(id = R.string.referral_copy_code))
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    enabled = shareUrl.isNotBlank(),
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        copyToClipboard(context, "Invite Link", shareUrl)
                                        GlobalToastManager.showToast(
                                            message = "Invite link copied!",
                                            icon = Icons.Default.CheckCircle
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ContentCopy,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(id = R.string.referral_copy_link),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Button(
                                    enabled = shareUrl.isNotBlank(),
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                        val shareText = context.getString(
                                            R.string.referral_share_text,
                                            config.inviteeReward,
                                            shareUrl,
                                            code
                                        )
                                        val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                            action = Intent.ACTION_SEND
                                            putExtra(Intent.EXTRA_TEXT, shareText)
                                            type = "text/plain"
                                        }
                                        context.startActivity(Intent.createChooser(sendIntent, null))
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Share,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = stringResource(id = R.string.referral_share_link),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Own Referral Status OR Manual Code Fallback ("Have a referral code?")
                if (state.ownReferral != null) {
                    item {
                        val own = state.ownReferral!!
                        val statusMsg = when (own.status) {
                            "ATTRIBUTED" -> stringResource(
                                id = R.string.referral_own_save_plot,
                                own.inviteeRewardCoins
                            )
                            "PENDING_HOLD" -> stringResource(
                                id = R.string.referral_own_pending_hold,
                                own.inviteeRewardCoins,
                                formatShortDate(own.holdEndsAtMillis)
                            )
                            "CONFIRMED" -> stringResource(
                                id = R.string.referral_own_credited,
                                own.inviteeRewardCoins
                            )
                            else -> own.rejectionReason.ifBlank { own.status }
                        }
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(16.dp),
                            color = if (own.status == "REJECTED" || own.status == "REVOKED") {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.55f)
                            }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = "Applied Code: ${own.referrerCode}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = statusMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                } else if (state.shouldShowManualCodeBox) {
                    item {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.referral_have_code_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = manualCodeInput,
                                        onValueChange = { manualCodeInput = it.uppercase().take(16) },
                                        placeholder = { Text("PP4K8M2N") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(
                                            capitalization = KeyboardCapitalization.Characters
                                        ),
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                    Button(
                                        enabled = manualCodeInput.isNotBlank() && !state.isBusy,
                                        onClick = {
                                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                            referralViewModel.applyManualCode(manualCodeInput)
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.height(52.dp)
                                    ) {
                                        Text(stringResource(id = R.string.referral_apply))
                                    }
                                }
                            }
                        }
                    }
                }

                // 6. Use Your Coins — Redeem for PinPlot Pro (Worldwide, fixed coins)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WorkspacePremium,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(id = R.string.referral_redeem_pro_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(id = R.string.referral_redeem_pro_subtitle),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            config.proCatalog.filter { it.enabled }.forEach { option ->
                                val canAfford = wallet.balance >= option.coins
                                Surface(
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surface,
                                    border = BorderStroke(
                                        1.dp,
                                        if (canAfford) MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                                        else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = option.label,
                                                style = MaterialTheme.typography.bodyLarge,
                                                fontWeight = FontWeight.Bold
                                            )
                                            Text(
                                                text = "${option.coins} Pixxel Coins · ${option.days} days",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Button(
                                            enabled = canAfford && !state.isBusy,
                                            onClick = {
                                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                                pendingRedeemItem = option
                                            },
                                            shape = RoundedCornerShape(10.dp),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                                        ) {
                                            Text(stringResource(id = R.string.referral_redeem_btn))
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // 7. Use Your Coins — Cash Withdrawal (India Only)
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Payments,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = stringResource(id = R.string.referral_withdraw_title),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = stringResource(
                                            id = R.string.referral_withdraw_subtitle,
                                            config.minWithdrawCoins,
                                            minWithdrawRs,
                                            config.payoutWindowText
                                        ),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            if (!state.canWithdrawInUserCountry) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.referral_cashout_india_only),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else if (!config.withdrawalsEnabled) {
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.referral_cashout_coming_soon),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                }
                            } else {
                                if (!showWithdrawForm) {
                                    OutlinedButton(
                                        enabled = !state.hasPendingPayout && wallet.balance >= config.minWithdrawCoins,
                                        onClick = {
                                            withdrawCoinsInput = wallet.balance.toString()
                                            showWithdrawForm = true
                                        },
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = if (state.hasPendingPayout) {
                                                stringResource(id = R.string.referral_withdraw_pending_exists)
                                            } else if (wallet.balance < config.minWithdrawCoins) {
                                                stringResource(
                                                    id = R.string.referral_withdraw_need_more,
                                                    config.minWithdrawCoins - wallet.balance
                                                )
                                            } else {
                                                stringResource(id = R.string.referral_withdraw_open_form)
                                            }
                                        )
                                    }
                                } else {
                                    // Method selector (UPI / Bank)
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        listOf("UPI", "BANK").forEach { method ->
                                            val selected = withdrawMethod == method
                                            Surface(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .clickable { withdrawMethod = method },
                                                shape = RoundedCornerShape(10.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.surface,
                                                border = BorderStroke(
                                                    1.dp,
                                                    if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant
                                                )
                                            ) {
                                                Row(
                                                    modifier = Modifier.padding(vertical = 10.dp),
                                                    horizontalArrangement = Arrangement.Center,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Icon(
                                                        imageVector = if (method == "UPI") Icons.Outlined.Payments
                                                        else Icons.Outlined.AccountBalance,
                                                        contentDescription = null,
                                                        tint = if (selected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurface,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = if (method == "UPI") "UPI" else "Bank",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                                                        else MaterialTheme.colorScheme.onSurface
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    OutlinedTextField(
                                        value = withdrawCoinsInput,
                                        onValueChange = { withdrawCoinsInput = it.filter(Char::isDigit) },
                                        label = { Text("Pixxel Coins (min ${config.minWithdrawCoins})") },
                                        supportingText = {
                                            val c = withdrawCoinsInput.toIntOrNull() ?: 0
                                            Text("You receive ₹${ReferralPolicy.coinsToRupees(c, config.coinsPerRupee)}")
                                        },
                                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp)
                                    )

                                    if (withdrawMethod == "UPI") {
                                        OutlinedTextField(
                                            value = upiIdInput,
                                            onValueChange = { upiIdInput = it.trim() },
                                            label = { Text("UPI ID (e.g. name@upi)") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    } else {
                                        OutlinedTextField(
                                            value = bankNameInput,
                                            onValueChange = { bankNameInput = it },
                                            label = { Text("Account Holder Name") },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = bankAccountInput,
                                            onValueChange = { bankAccountInput = it.filter(Char::isDigit) },
                                            label = { Text("Bank Account Number") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                        OutlinedTextField(
                                            value = bankIfscInput,
                                            onValueChange = { bankIfscInput = it.uppercase().take(11) },
                                            label = { Text("IFSC Code (e.g. HDFC0001234)") },
                                            keyboardOptions = KeyboardOptions(
                                                capitalization = KeyboardCapitalization.Characters
                                            ),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth(),
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            onClick = { showWithdrawForm = false },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(0.35f)
                                        ) {
                                            Text(stringResource(id = R.string.action_cancel))
                                        }
                                        Button(
                                            enabled = !state.isBusy,
                                            onClick = {
                                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                                referralViewModel.submitWithdrawal(
                                                    coinsText = withdrawCoinsInput,
                                                    method = withdrawMethod,
                                                    upiId = upiIdInput,
                                                    bankAccountName = bankNameInput,
                                                    bankAccountNumber = bankAccountInput,
                                                    bankIfsc = bankIfscInput,
                                                    onSubmitted = { showWithdrawForm = false }
                                                )
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.weight(0.65f)
                                        ) {
                                            Text(stringResource(id = R.string.referral_withdraw_submit))
                                        }
                                    }
                                }
                            }

                            // Recent Payout Status List
                            if (state.payouts.isNotEmpty()) {
                                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                state.payouts.take(5).forEach { payout ->
                                    PayoutHistoryRow(payout)
                                }
                            }
                        }
                    }
                }

                // 8. History Section: Referrals & Coin Ledger
                item {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                HistoryTabChip(
                                    label = "${stringResource(id = R.string.referral_tab_referrals)} (${state.outgoingReferrals.size})",
                                    icon = Icons.Outlined.People,
                                    selected = historyTab == 0,
                                    onClick = { historyTab = 0 },
                                    modifier = Modifier.weight(1f)
                                )
                                HistoryTabChip(
                                    label = "${stringResource(id = R.string.referral_tab_ledger)} (${state.ledger.size})",
                                    icon = Icons.Outlined.History,
                                    selected = historyTab == 1,
                                    onClick = { historyTab = 1 },
                                    modifier = Modifier.weight(1f)
                                )
                            }

                            if (historyTab == 0) {
                                if (state.outgoingReferrals.isEmpty()) {
                                    Text(
                                        text = stringResource(id = R.string.referral_empty_referrals),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    state.outgoingReferrals.forEachIndexed { idx, item ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        ReferralHistoryRow(item)
                                    }
                                }
                            } else {
                                if (state.ledger.isEmpty()) {
                                    Text(
                                        text = stringResource(id = R.string.referral_empty_ledger),
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(vertical = 8.dp)
                                    )
                                } else {
                                    state.ledger.forEachIndexed { idx, entry ->
                                        if (idx > 0) HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                                        LedgerHistoryRow(entry)
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 9. Small Print Rules Link
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    TextButton(onClick = { showRulesDialog = true }) {
                        Text(
                            text = stringResource(id = R.string.referral_view_rules),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
    }

    // Redeem Pro Confirmation Dialog
    pendingRedeemItem?.let { item ->
        AlertDialog(
            onDismissRequest = { pendingRedeemItem = null },
            title = { Text("Redeem ${item.label}?") },
            text = {
                Text(
                    "Spend ${item.coins} Pixxel Coins to unlock PinPlot Pro for ${item.days} days immediately?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        val chosen = item
                        pendingRedeemItem = null
                        referralViewModel.redeemForPro(chosen)
                    }
                ) {
                    Text(stringResource(id = R.string.referral_redeem_btn))
                }
            },
            dismissButton = {
                TextButton(onClick = { pendingRedeemItem = null }) {
                    Text(stringResource(id = R.string.action_cancel))
                }
            }
        )
    }

    // Program Rules Dialog
    if (showRulesDialog) {
        AlertDialog(
            onDismissRequest = { showRulesDialog = false },
            title = { Text(stringResource(id = R.string.referral_rules_title)) },
            text = {
                Text(
                    text = stringResource(
                        id = R.string.referral_rules_body,
                        config.referrerReward,
                        config.inviteeReward,
                        config.holdHours,
                        config.monthlyCapPerUser,
                        config.minAccountAgeDays,
                        config.minWithdrawCoins,
                        minWithdrawRs
                    ),
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                TextButton(onClick = { showRulesDialog = false }) {
                    Text("OK")
                }
            }
        )
    }
}

@Composable
private fun HowItWorksStep(number: String, text: String) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(24.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = number,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun HistoryTabChip(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(10.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            1.dp,
            if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun ReferralHistoryRow(item: ReferralItem) {
    val label = item.inviteeName.ifBlank { item.inviteeEmail.ifBlank { item.inviteeKey } }
    val statusText = when (item.status) {
        "ATTRIBUTED" -> "Signed in · Waiting for 1st plot"
        "PENDING_HOLD" -> "1st plot saved · Pending 24h hold"
        "CONFIRMED" -> "Credited (+${item.referrerRewardCoins} coins)"
        "REJECTED", "REVOKED" -> "Rejected: ${item.rejectionReason.ifBlank { item.status }}"
        else -> item.status
    }
    val statusColor = when (item.status) {
        "CONFIRMED" -> MaterialTheme.colorScheme.primary
        "REJECTED", "REVOKED" -> MaterialTheme.colorScheme.error
        else -> MaterialTheme.colorScheme.tertiary
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = statusText,
                style = MaterialTheme.typography.bodySmall,
                color = statusColor
            )
            val dateStr = formatShortDate(item.creditedAtMillis ?: item.createdAtMillis)
            if (dateStr.isNotBlank()) {
                Text(
                    text = dateStr,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun LedgerHistoryRow(entry: CoinLedgerEntry) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = entry.reason.ifBlank { entry.type },
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium
            )
            Text(
                text = formatShortDate(entry.createdAtMillis),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        val signText = when {
            entry.amount > 0 -> "+${entry.amount}"
            entry.amount < 0 -> "${entry.amount}"
            else -> "Paid"
        }
        val color = when {
            entry.amount > 0 -> MaterialTheme.colorScheme.primary
            entry.amount < 0 -> MaterialTheme.colorScheme.error
            else -> MaterialTheme.colorScheme.onSurfaceVariant
        }
        Text(
            text = signText,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
private fun PayoutHistoryRow(payout: PayoutRequestItem) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "₹${payout.rupees} (${payout.coins} coins) · ${payout.method}",
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.SemiBold
            )
            val detail = when {
                payout.utr.isNotBlank() -> "UTR: ${payout.utr}"
                payout.adminNote.isNotBlank() -> payout.adminNote
                else -> formatShortDate(payout.createdAtMillis)
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = payout.status,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = when (payout.status) {
                "PAID" -> MaterialTheme.colorScheme.primary
                "REJECTED" -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.tertiary
            }
        )
    }
}

private fun copyToClipboard(context: Context, label: String, text: String) {
    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    cm.setPrimaryClip(ClipData.newPlainText(label, text))
}
