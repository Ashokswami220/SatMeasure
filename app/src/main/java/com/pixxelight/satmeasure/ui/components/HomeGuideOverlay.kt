package com.pixxelight.satmeasure.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.HapticHelper

enum class HomeGuideTarget {
    MENU,
    TOP_RIGHT_TOOLS,
    CALCULATE_AREA,
    BOTTOM_SHEET
}

private data class HomeGuideStepSpec(
    val target: HomeGuideTarget,
    val icon: ImageVector,
    val titleRes: Int,
    val descRes: Int,
    val isCircular: Boolean
)

private val HOME_GUIDE_STEPS = listOf(
    HomeGuideStepSpec(
        target = HomeGuideTarget.MENU,
        icon = Icons.Default.Menu,
        titleRes = R.string.onboarding_guide_menu_title,
        descRes = R.string.onboarding_guide_menu_desc,
        isCircular = true
    ),
    HomeGuideStepSpec(
        target = HomeGuideTarget.TOP_RIGHT_TOOLS,
        icon = Icons.Default.ExpandMore,
        titleRes = R.string.onboarding_guide_top_right_title,
        descRes = R.string.onboarding_guide_top_right_desc,
        isCircular = false
    ),
    HomeGuideStepSpec(
        target = HomeGuideTarget.CALCULATE_AREA,
        icon = Icons.Default.Architecture,
        titleRes = R.string.onboarding_guide_calc_title,
        descRes = R.string.onboarding_guide_calc_desc,
        isCircular = false
    ),
    HomeGuideStepSpec(
        target = HomeGuideTarget.BOTTOM_SHEET,
        icon = Icons.Rounded.Layers,
        titleRes = R.string.onboarding_guide_sheet_title,
        descRes = R.string.onboarding_guide_sheet_desc,
        isCircular = false
    )
)

@Composable
fun HomeGuideOverlay(
    visible: Boolean,
    targetBounds: Map<HomeGuideTarget, Rect>,
    onComplete: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    var stepIndex by remember { mutableIntStateOf(0) }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(260)),
        exit = fadeOut(tween(220)),
        modifier = modifier.fillMaxSize()
    ) {
        val step = HOME_GUIDE_STEPS[stepIndex.coerceIn(0, HOME_GUIDE_STEPS.lastIndex)]
        val rawRect = targetBounds[step.target]
        val padPx = with(density) { 8.dp.toPx() }
        val primaryColor = MaterialTheme.colorScheme.primary

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(Unit) {
                    detectTapGestures { /* absorb background taps during coach-mark guide */ }
                }
        ) {
            val containerWidthPx = with(density) { maxWidth.toPx() }
            val containerHeightPx = with(density) { maxHeight.toPx() }

            val targetLeft = ((rawRect?.left ?: (containerWidthPx * 0.4f)) - padPx)
                .coerceIn(0f, containerWidthPx)
            val targetTop = ((rawRect?.top ?: (containerHeightPx * 0.4f)) - padPx)
                .coerceIn(0f, containerHeightPx)
            val targetRight = ((rawRect?.right ?: (containerWidthPx * 0.6f)) + padPx)
                .coerceIn(targetLeft + 1f, containerWidthPx)
            val targetBottom = ((rawRect?.bottom ?: (containerHeightPx * 0.5f)) + padPx)
                .coerceIn(targetTop + 1f, containerHeightPx)

            val animSpec = tween<Float>(durationMillis = 300, easing = FastOutSlowInEasing)
            val animLeft by animateFloatAsState(targetLeft, animSpec, label = "guideLeft")
            val animTop by animateFloatAsState(targetTop, animSpec, label = "guideTop")
            val animRight by animateFloatAsState(targetRight, animSpec, label = "guideRight")
            val animBottom by animateFloatAsState(targetBottom, animSpec, label = "guideBottom")

            // Dimmed backdrop with smooth transparent spotlight cutout around the real UI element
            Canvas(
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            ) {
                drawRect(color = Color.Black.copy(alpha = 0.72f))

                if (rawRect != null) {
                    val rectW = (animRight - animLeft).coerceAtLeast(1f)
                    val rectH = (animBottom - animTop).coerceAtLeast(1f)
                    val radiusPx = if (step.isCircular) {
                        minOf(rectW, rectH) / 2f
                    } else {
                        20.dp.toPx()
                    }
                    val corner = CornerRadius(radiusPx, radiusPx)
                    val topLeft = Offset(animLeft, animTop)
                    val rectSize = Size(rectW, rectH)

                    drawRoundRect(
                        color = Color.Transparent,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = corner,
                        blendMode = BlendMode.Clear
                    )
                    drawRoundRect(
                        color = primaryColor,
                        topLeft = topLeft,
                        size = rectSize,
                        cornerRadius = corner,
                        style = Stroke(width = 2.5.dp.toPx())
                    )
                }
            }

            // Place tooltip card in the opposite vertical half from the highlighted control
            val targetCenterY = (targetTop + targetBottom) / 2f
            val showCardNearBottom = targetCenterY < containerHeightPx * 0.48f

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(horizontal = 20.dp, vertical = 20.dp)
            ) {
                val cardAlignment = if (showCardNearBottom) {
                    Alignment.BottomCenter
                } else {
                    Alignment.TopCenter
                }
                val extraVerticalPadding = if (showCardNearBottom) {
                    Modifier.padding(bottom = 128.dp)
                } else {
                    Modifier.padding(top = 84.dp)
                }

                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 8.dp,
                    shadowElevation = 14.dp,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    ),
                    modifier = Modifier
                        .align(cardAlignment)
                        .then(extraVerticalPadding)
                        .widthIn(max = 380.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = step.icon,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = stringResource(id = step.titleRes),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = stringResource(id = step.descRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 18.sp
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            // Step indicator dots
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                repeat(HOME_GUIDE_STEPS.size) { idx ->
                                    val active = idx == stepIndex
                                    val dotW by animateDpAsState(
                                        targetValue = if (active) 20.dp else 7.dp,
                                        label = "guideDotW"
                                    )
                                    Box(
                                        modifier = Modifier
                                            .height(7.dp)
                                            .width(dotW)
                                            .clip(CircleShape)
                                            .background(
                                                if (active) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant
                                            )
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                TextButton(
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        onComplete()
                                    },
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = stringResource(id = R.string.onboarding_skip),
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                val isLast = stepIndex == HOME_GUIDE_STEPS.lastIndex
                                Button(
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                        if (isLast) {
                                            onComplete()
                                        } else {
                                            stepIndex += 1
                                        }
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
                                ) {
                                    Text(
                                        text = stringResource(
                                            id = if (isLast) R.string.onboarding_start else R.string.onboarding_next
                                        ),
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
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
