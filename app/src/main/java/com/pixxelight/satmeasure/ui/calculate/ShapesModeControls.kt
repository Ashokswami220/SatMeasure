package com.pixxelight.satmeasure.ui.calculate

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.material.icons.filled.AddLocation
import androidx.compose.material.icons.filled.ChangeHistory
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Circle
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.map.models.ShapeType
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
internal fun ShapesModeControls(
    selectedShape: ShapeType,
    onSelectedShapeChange: (ShapeType) -> Unit,
    isShapeDropped: Boolean,
    onDropShape: () -> Unit,
    onUndoShape: () -> Unit,
    onRedoShape: () -> Unit,
    canUndoShape: Boolean,
    canRedoShape: Boolean,
    onRequestWipeShape: () -> Unit,
    onDone: () -> Unit
) {
    val context = LocalContext.current

    AnimatedContent(
        targetState = isShapeDropped,
        contentAlignment = Alignment.CenterEnd,
        transitionSpec = {
            val dir = if (targetState) 1 else -1
            (slideInVertically(tween(260, easing = FastOutSlowInEasing)) { dir * it / 3 } +
                fadeIn(tween(240, delayMillis = 30, easing = FastOutSlowInEasing)))
                .togetherWith(
                    slideOutVertically(tween(180, easing = FastOutSlowInEasing)) { -dir * it / 3 } +
                        fadeOut(tween(160, easing = FastOutSlowInEasing))
                )
                .using(
                    SizeTransform(clip = true) { _, _ ->
                        tween(260, easing = FastOutSlowInEasing)
                    }
                )
        },
        label = "Shapes Drop Controls Transition"
    ) { dropped ->
        Row(
            horizontalArrangement = Arrangement.spacedBy(dimensionResource(id = R.dimen.text_sm)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (!dropped) {
                val shapes = listOf(
                    ShapeType.HEXAGON to Icons.Default.Hexagon,
                    ShapeType.SQUARE to Icons.Default.CropSquare,
                    ShapeType.CIRCLE to Icons.Default.Circle,
                    ShapeType.TRIANGLE to Icons.Default.ChangeHistory
                )
                shapes.forEach { (shapeType, icon) ->
                    ShapeIconButton(
                        icon = icon,
                        isSelected = selectedShape == shapeType,
                        modifier = Modifier
                            .height(dimensionResource(id = R.dimen.spacing_huge))
                            .width(dimensionResource(id = R.dimen.dimen_45))
                    ) {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onSelectedShapeChange(shapeType)
                    }
                }

                VerticalDivider(
                    Modifier.height(dimensionResource(id = R.dimen.icon_xl)),
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                )

                Button(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onDropShape()
                    },
                    modifier = Modifier
                        .height(dimensionResource(id = R.dimen.spacing_huge))
                        .width(dimensionResource(id = R.dimen.spacing_xxxl)),
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)),
                    contentPadding = PaddingValues(dimensionResource(id = R.dimen.dimen_0))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Icon(
                            Icons.Default.AddLocation,
                            contentDescription = null,
                            modifier = Modifier.size(dimensionResource(id = R.dimen.icon_md))
                        )
                        Text(
                            stringResource(id = R.string.action_drop),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            } else {
                OverlayOutlinedActionButton(
                    icon = Icons.AutoMirrored.Filled.Undo,
                    label = stringResource(id = R.string.action_undo),
                    enabled = canUndoShape,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onUndoShape()
                    }
                )
                OverlayOutlinedActionButton(
                    icon = Icons.AutoMirrored.Filled.Redo,
                    label = stringResource(id = R.string.action_redo),
                    enabled = canRedoShape,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onRedoShape()
                    }
                )
                OverlayOutlinedActionButton(
                    icon = Icons.Default.Delete,
                    label = stringResource(id = R.string.action_clear_all),
                    width = dimensionResource(id = R.dimen.button_height),
                    iconTint = MaterialTheme.colorScheme.error,
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onRequestWipeShape()
                    }
                )
                OverlayOutlinedActionButton(
                    icon = Icons.Default.Check,
                    label = stringResource(id = R.string.action_done),
                    width = dimensionResource(id = R.dimen.button_height),
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onDone()
                    }
                )
            }
        }
    }
}

@Composable
fun ShapeIconButton(
    icon: ImageVector,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val bgColor =
        if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface
    val iconColor =
        if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface

    Box(
        modifier = modifier
            .clip(RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)))
            .background(bgColor)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconColor,
            modifier = Modifier.size(dimensionResource(id = R.dimen.spacing_xl))
        )
    }
}
