package com.pixxelight.satmeasure.ui.calculate

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
internal fun PinsModeControls(
    connectTargetIndex: Int?,
    hasPins: Boolean,
    onConnect: () -> Unit,
    onDropPin: () -> Unit,
    onUndoPin: () -> Unit,
    onRedoPin: () -> Unit,
    onRequestWipePins: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(id = R.dimen.corner_sm)),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Button(
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                if (connectTargetIndex != null) onConnect()
            },
            enabled = connectTargetIndex != null,
            modifier = Modifier
                .height(dimensionResource(id = R.dimen.spacing_huge))
                .widthIn(min = dimensionResource(id = R.dimen.icon_xl)),
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
            colors = ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.tertiary,
                disabledContainerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            contentPadding = PaddingValues(horizontal = dimensionResource(id = R.dimen.spacing_xs)),
            border = BorderStroke(
                dimensionResource(id = R.dimen.dimen_1),
                MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f)
            )
        ) {
            if (connectTargetIndex != null) {
                Text(
                    buildAnnotatedString {
                        append(stringResource(id = R.string.action_connect) + "\n")
                        withStyle(
                            SpanStyle(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onTertiary
                            )
                        ) {
                            append(stringResource(id = R.string.label_pin_prefix) + "$connectTargetIndex")
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            } else {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        stringResource(id = R.string.action_connect),
                        style = MaterialTheme.typography.labelSmall,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        stringResource(id = R.string.label_pins),
                        style = MaterialTheme.typography.labelMedium,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }

        Button(
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onDropPin()
            },
            modifier = Modifier
                .height(dimensionResource(id = R.dimen.spacing_huge))
                .width(dimensionResource(id = R.dimen.dimen_54)),
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
            contentPadding = PaddingValues(dimensionResource(id = R.dimen.dimen_0))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    Icons.Default.PushPin,
                    contentDescription = null,
                    modifier = Modifier.size(dimensionResource(id = R.dimen.icon_md))
                )
                Text(
                    stringResource(id = R.string.action_drop),
                    style = MaterialTheme.typography.labelSmall,
                    textAlign = TextAlign.Center
                )
            }
        }

        VerticalDivider(
            Modifier.height(dimensionResource(id = R.dimen.icon_xl)),
            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
        )

        Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(id = R.dimen.spacing_xs))) {
            OverlayOutlinedActionButton(
                icon = Icons.AutoMirrored.Filled.Undo,
                label = stringResource(id = R.string.action_undo),
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onUndoPin()
                }
            )
            OverlayOutlinedActionButton(
                icon = Icons.AutoMirrored.Filled.Redo,
                label = stringResource(id = R.string.action_redo),
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onRedoPin()
                }
            )
            OverlayOutlinedActionButton(
                icon = Icons.Default.Delete,
                label = stringResource(id = R.string.action_clear_all),
                enabled = hasPins,
                iconTint = if (hasPins) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onRequestWipePins()
                }
            )
            OverlayOutlinedActionButton(
                icon = Icons.Default.Check,
                label = stringResource(id = R.string.action_done),
                enabled = hasPins,
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onDone()
                }
            )
        }
    }
}
