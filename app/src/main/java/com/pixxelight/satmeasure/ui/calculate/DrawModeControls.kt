package com.pixxelight.satmeasure.ui.calculate

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Redo
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
internal fun DrawModeControls(
    isDrawing: Boolean,
    hasDrawing: Boolean,
    canUndoDraw: Boolean,
    canRedoDraw: Boolean,
    onToggleDrawing: () -> Unit,
    onUndoDraw: () -> Unit,
    onRedoDraw: () -> Unit,
    onRequestWipeDraw: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    Row(horizontalArrangement = Arrangement.spacedBy(dimensionResource(id = R.dimen.corner_sm))) {
        Button(
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onToggleDrawing()
            },
            modifier = Modifier
                .height(dimensionResource(id = R.dimen.spacing_huge))
                .width(dimensionResource(id = R.dimen.dimen_75)),
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)),
            colors = ButtonDefaults.buttonColors(
                containerColor = if (isDrawing) MaterialTheme.colorScheme.errorContainer
                else ButtonDefaults.buttonColors().containerColor,
                contentColor = if (isDrawing) MaterialTheme.colorScheme.onErrorContainer
                else ButtonDefaults.buttonColors().contentColor
            ),
            contentPadding = PaddingValues(dimensionResource(id = R.dimen.dimen_0))
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = if (isDrawing) Icons.Default.Lock else Icons.Default.LockOpen,
                    contentDescription = null,
                    modifier = Modifier.size(dimensionResource(id = R.dimen.icon_md))
                )
                Text(
                    text = if (isDrawing) stringResource(id = R.string.status_locked)
                    else stringResource(id = R.string.status_lock_to_draw),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        OverlayOutlinedActionButton(
            icon = Icons.AutoMirrored.Filled.Undo,
            label = stringResource(id = R.string.action_undo),
            enabled = canUndoDraw,
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onUndoDraw()
            }
        )
        OverlayOutlinedActionButton(
            icon = Icons.AutoMirrored.Filled.Redo,
            label = stringResource(id = R.string.action_redo),
            enabled = canRedoDraw,
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onRedoDraw()
            }
        )
        OverlayOutlinedActionButton(
            icon = Icons.Default.Delete,
            label = stringResource(id = R.string.action_clear_all),
            width = dimensionResource(id = R.dimen.button_height),
            enabled = hasDrawing,
            iconTint = if (hasDrawing) MaterialTheme.colorScheme.error
            else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.38f),
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onRequestWipeDraw()
            }
        )
        OverlayOutlinedActionButton(
            icon = Icons.Default.Check,
            label = stringResource(id = R.string.action_done),
            width = dimensionResource(id = R.dimen.button_height),
            enabled = hasDrawing,
            onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                onDone()
            }
        )
    }
}
