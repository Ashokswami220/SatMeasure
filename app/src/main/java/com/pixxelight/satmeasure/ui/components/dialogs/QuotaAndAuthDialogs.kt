package com.pixxelight.satmeasure.ui.components.dialogs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.PlayCircleOutline
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixxelight.satmeasure.R

enum class QuotaLimitType {
    CLOUD_SAVE,
    MONTHLY_PDF
}

@Composable
fun GoogleSignInGateDialog(
    isLoading: Boolean,
    reasonText: String,
    onDismiss: () -> Unit,
    onSignInClick: () -> Unit
) {
    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = {
            Text(
                text = stringResource(id = R.string.dialog_title_sign_in_required),
                fontWeight = FontWeight.Bold
            )
        },
        text = { Text(text = reasonText) },
        confirmButton = {
            Button(
                onClick = onSignInClick,
                enabled = !isLoading
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                } else {
                    Text(stringResource(id = R.string.action_continue_with_google))
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) {
                Text(stringResource(id = R.string.action_cancel))
            }
        }
    )
}

@Composable
fun QuotaLimitDialog(
    type: QuotaLimitType,
    currentCount: Int,
    limit: Int,
    isLoadingAd: Boolean = false,
    onWatchAdToUnlock: () -> Unit,
    onUpgradePro: () -> Unit,
    onDismiss: () -> Unit
) {
    val title = when (type) {
        QuotaLimitType.CLOUD_SAVE -> stringResource(id = R.string.dialog_title_cloud_limit_reached)
        QuotaLimitType.MONTHLY_PDF -> stringResource(id = R.string.dialog_title_pdf_limit_reached)
    }
    val body = when (type) {
        QuotaLimitType.CLOUD_SAVE -> stringResource(
            id = R.string.dialog_text_cloud_limit_reached,
            currentCount,
            limit
        )
        QuotaLimitType.MONTHLY_PDF -> stringResource(
            id = R.string.dialog_text_pdf_limit_reached,
            currentCount,
            limit
        )
    }

    AlertDialog(
        onDismissRequest = { if (!isLoadingAd) onDismiss() },
        title = { Text(text = title, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(text = body)
                Spacer(modifier = Modifier.height(4.dp))
                Button(
                    onClick = onWatchAdToUnlock,
                    enabled = !isLoadingAd,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    if (isLoadingAd) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(id = R.string.msg_loading_ad))
                    } else {
                        Icon(
                            imageVector = Icons.Default.PlayCircleOutline,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(id = R.string.action_watch_ad_unlock_once))
                    }
                }
                FilledTonalButton(
                    onClick = onUpgradePro,
                    enabled = !isLoadingAd,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(
                        imageVector = Icons.Default.WorkspacePremium,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(id = R.string.action_upgrade_pro))
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoadingAd) {
                Text(stringResource(id = R.string.action_cancel))
            }
        }
    )
}
