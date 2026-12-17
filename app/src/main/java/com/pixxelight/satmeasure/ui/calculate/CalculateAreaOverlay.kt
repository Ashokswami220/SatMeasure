package com.pixxelight.satmeasure.ui.calculate

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DividerDefaults
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.components.dialogs.WipeWarningDialog
import com.pixxelight.satmeasure.ui.map.models.CalcMode
import com.pixxelight.satmeasure.ui.map.models.ShapeType
import com.pixxelight.satmeasure.utils.HapticHelper

enum class OverlayState {
    COLLAPSED,
    COMPLETED,
    EXPANDED
}

@Composable
fun CalculateAreaOverlay(
    isExpanded: Boolean,
    onExpandToggle: () -> Unit,
    activeMode: CalcMode?,
    onActiveModeChange: (CalcMode?) -> Unit,
    completedMode: CalcMode?,
    onCompletedModeChange: (CalcMode?) -> Unit,
    onClearAll: () -> Unit,
    selectedShape: ShapeType,
    onSelectedShapeChange: (ShapeType) -> Unit,
    isShapeDropped: Boolean,
    onDropShape: () -> Unit,
    onClearShape: () -> Unit,
    isDrawing: Boolean,
    onToggleDrawing: () -> Unit,
    onClearDrawing: () -> Unit,
    onUndoPin: () -> Unit,
    onRedoPin: () -> Unit,
    onDropPin: () -> Unit,
    onClearPins: () -> Unit = {},
    hasPins: Boolean = false,
    onUndoShape: () -> Unit = {},
    onRedoShape: () -> Unit = {},
    canUndoShape: Boolean = false,
    canRedoShape: Boolean = false,
    onUndoDraw: () -> Unit = {},
    onRedoDraw: () -> Unit = {},
    canUndoDraw: Boolean = false,
    canRedoDraw: Boolean = false,
    connectTargetIndex: Int?,
    onConnect: () -> Unit,
    hasDrawing: Boolean = false,
    onBackRequest: () -> Unit,
    isReadOnly: Boolean = false,
    onDoneReadOnly: () -> Unit = {}
) {
    val context = LocalContext.current
    val currentState = when {
        activeMode != null -> OverlayState.EXPANDED
        completedMode != null -> OverlayState.COMPLETED
        isExpanded -> OverlayState.EXPANDED
        else -> OverlayState.COLLAPSED
    }

    val (showWipeDialog, setShowWipeDialog) = remember { mutableStateOf(false) }
    val (wipeAction, setWipeAction) = remember { mutableStateOf<(() -> Unit)?>(null) }

    if (showWipeDialog) {
        WipeWarningDialog(
            onDismiss = { setShowWipeDialog(false) },
            onConfirm = {
                wipeAction?.invoke()
                setShowWipeDialog(false)
            }
        )
    }

    AnimatedContent(
        targetState = currentState,
        contentAlignment = Alignment.CenterEnd,
        transitionSpec = {
            (fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                slideInHorizontally(tween(280, easing = FastOutSlowInEasing)) { it / 4 } +
                scaleIn(
                    initialScale = 0.92f,
                    transformOrigin = TransformOrigin(1f, 0.5f),
                    animationSpec = tween(260, easing = FastOutSlowInEasing)
                ))
                .togetherWith(
                    fadeOut(tween(180, easing = FastOutSlowInEasing)) +
                        scaleOut(
                            targetScale = 0.92f,
                            transformOrigin = TransformOrigin(1f, 0.5f),
                            animationSpec = tween(180, easing = FastOutSlowInEasing)
                        )
                )
                .using(
                    SizeTransform(clip = false) { _, _ ->
                        tween(280, easing = FastOutSlowInEasing)
                    }
                )
        },
        label = "Calculate UI Transition"
    ) { state ->
        when (state) {
            OverlayState.COLLAPSED -> CollapsedFab(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onExpandToggle()
                }
            )

            OverlayState.COMPLETED -> CompletedControls(
                isReadOnly = isReadOnly,
                onDoneReadOnly = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onDoneReadOnly()
                },
                onEdit = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onActiveModeChange(completedMode)
                },
                onClearAll = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onClearAll()
                }
            )

            OverlayState.EXPANDED -> Card(
                shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_lg)),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                ),
                elevation = CardDefaults.cardElevation(
                    defaultElevation = dimensionResource(id = R.dimen.spacing_sm_minus)
                )
            ) {
                Row(
                    modifier = Modifier.padding(dimensionResource(id = R.dimen.corner_sm)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedContent(
                        targetState = activeMode,
                        contentAlignment = Alignment.CenterEnd,
                        transitionSpec = {
                            if (targetState != null) {
                                (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { it / 3 } +
                                    fadeIn(tween(260, delayMillis = 30, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                        slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { -it / 3 } +
                                            fadeOut(tween(170, easing = FastOutSlowInEasing))
                                    )
                            } else {
                                (slideInVertically(tween(280, easing = FastOutSlowInEasing)) { -it / 3 } +
                                    fadeIn(tween(260, delayMillis = 30, easing = FastOutSlowInEasing)))
                                    .togetherWith(
                                        slideOutVertically(tween(200, easing = FastOutSlowInEasing)) { it / 3 } +
                                            fadeOut(tween(170, easing = FastOutSlowInEasing))
                                    )
                            }.using(
                                SizeTransform(clip = true) { _, _ ->
                                    tween(280, easing = FastOutSlowInEasing)
                                }
                            )
                        },
                        label = "Menu Transition"
                    ) { mode ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (mode == null) {
                                ModePickerMenu(
                                    onSelectMode = { m ->
                                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                        onActiveModeChange(m)
                                    },
                                    onClose = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        onActiveModeChange(null)
                                        onExpandToggle()
                                    }
                                )
                            } else {
                                when (mode) {
                                    CalcMode.PINS -> PinsModeControls(
                                        connectTargetIndex = connectTargetIndex,
                                        hasPins = hasPins,
                                        onConnect = onConnect,
                                        onDropPin = onDropPin,
                                        onUndoPin = onUndoPin,
                                        onRedoPin = onRedoPin,
                                        onRequestWipePins = {
                                            setWipeAction(onClearPins)
                                            setShowWipeDialog(true)
                                        },
                                        onDone = {
                                            onCompletedModeChange(mode)
                                            onActiveModeChange(null)
                                        }
                                    )

                                    CalcMode.SHAPES -> ShapesModeControls(
                                        selectedShape = selectedShape,
                                        onSelectedShapeChange = onSelectedShapeChange,
                                        isShapeDropped = isShapeDropped,
                                        onDropShape = onDropShape,
                                        onUndoShape = onUndoShape,
                                        onRedoShape = onRedoShape,
                                        canUndoShape = canUndoShape,
                                        canRedoShape = canRedoShape,
                                        onRequestWipeShape = {
                                            setWipeAction(onClearShape)
                                            setShowWipeDialog(true)
                                        },
                                        onDone = {
                                            onCompletedModeChange(mode)
                                            onActiveModeChange(null)
                                        }
                                    )

                                    CalcMode.DRAW -> DrawModeControls(
                                        isDrawing = isDrawing,
                                        hasDrawing = hasDrawing,
                                        canUndoDraw = canUndoDraw,
                                        canRedoDraw = canRedoDraw,
                                        onToggleDrawing = onToggleDrawing,
                                        onUndoDraw = onUndoDraw,
                                        onRedoDraw = onRedoDraw,
                                        onRequestWipeDraw = {
                                            setWipeAction(onClearDrawing)
                                            setShowWipeDialog(true)
                                        },
                                        onDone = {
                                            if (isDrawing) onToggleDrawing()
                                            onCompletedModeChange(mode)
                                            onActiveModeChange(null)
                                        }
                                    )
                                }

                                Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.corner_sm)))
                                VerticalDivider(
                                    Modifier.height(dimensionResource(id = R.dimen.icon_xl)),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
                                )
                                Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.spacing_xs)))

                                IconButton(
                                    onClick = onBackRequest,
                                    modifier = Modifier.size(dimensionResource(id = R.dimen.icon_xl))
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.ArrowBack,
                                        contentDescription = stringResource(id = R.string.cd_back)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CollapsedFab(onClick: () -> Unit) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        icon = { Icon(Icons.Default.Architecture, contentDescription = null) },
        text = {
            Text(
                stringResource(id = R.string.action_calculate_area),
                fontWeight = FontWeight.Bold
            )
        },
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)),
        modifier = Modifier.size(
            width = dimensionResource(id = R.dimen.dimen_170),
            height = dimensionResource(id = R.dimen.spacing_xxxl)
        )
    )
}

@Composable
private fun CompletedControls(
    isReadOnly: Boolean,
    onDoneReadOnly: () -> Unit,
    onEdit: () -> Unit,
    onClearAll: () -> Unit
) {
    if (isReadOnly) {
        ExtendedFloatingActionButton(
            onClick = onDoneReadOnly,
            icon = { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = null) },
            text = { Text(stringResource(id = R.string.action_done), fontWeight = FontWeight.Bold) },
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.corner_md)),
            modifier = Modifier.size(
                width = dimensionResource(id = R.dimen.dimen_170),
                height = dimensionResource(id = R.dimen.spacing_xxxl)
            )
        )
    } else {
        Surface(
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
            color = MaterialTheme.colorScheme.surface,
            contentColor = MaterialTheme.colorScheme.onSurface,
            shadowElevation = dimensionResource(id = R.dimen.spacing_sm_minus),
            modifier = Modifier.size(
                width = dimensionResource(id = R.dimen.dimen_170),
                height = dimensionResource(id = R.dimen.spacing_xxxl)
            )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = dimensionResource(id = R.dimen.spacing_xs)),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onEdit),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Edit,
                        contentDescription = stringResource(id = R.string.action_edit),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.width(dimensionResource(id = R.dimen.spacing_sm)))
                    Text(
                        stringResource(id = R.string.action_edit),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                VerticalDivider(
                    Modifier.height(dimensionResource(id = R.dimen.text_xxxl)),
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.2f)
                )

                Row(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clickable(onClick = onClearAll),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        Icons.Default.Delete,
                        contentDescription = stringResource(id = R.string.action_clear_all),
                        tint = MaterialTheme.colorScheme.error
                    )
                    Spacer(Modifier.width(dimensionResource(id = R.dimen.spacing_sm)))
                    Text(
                        stringResource(id = R.string.action_clear_all),
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun ModePickerMenu(
    onSelectMode: (CalcMode) -> Unit,
    onClose: () -> Unit
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(dimensionResource(id = R.dimen.spacing_md_minus))
    ) {
        val modes = listOf(
            Triple(CalcMode.SHAPES, Icons.Default.CropSquare, stringResource(id = R.string.label_shapes)),
            Triple(CalcMode.DRAW, Icons.Default.Draw, stringResource(id = R.string.label_draw)),
            Triple(CalcMode.PINS, Icons.Default.LocationOn, stringResource(id = R.string.label_pins))
        )
        modes.forEach { (m, icon, label) ->
            Surface(
                onClick = { onSelectMode(m) },
                shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.size(dimensionResource(id = R.dimen.spacing_huge))
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        icon,
                        contentDescription = label,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(Modifier.height(dimensionResource(id = R.dimen.spacing_xs)))
                    Text(
                        label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }

    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.text_lg)))
    VerticalDivider(
        Modifier.height(dimensionResource(id = R.dimen.icon_xl)),
        DividerDefaults.Thickness,
        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.2f)
    )
    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.corner_sm)))

    IconButton(
        onClick = onClose,
        modifier = Modifier.size(dimensionResource(id = R.dimen.icon_xl))
    ) {
        Icon(Icons.Default.Clear, contentDescription = stringResource(id = R.string.cd_close))
    }
}
