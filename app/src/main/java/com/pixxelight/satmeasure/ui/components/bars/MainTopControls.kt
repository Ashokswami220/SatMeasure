package com.pixxelight.satmeasure.ui.components.bars

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SmallFloatingActionButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.TopBannerState

@Composable
fun MainTopControls(
    onMenuClick: () -> Unit,
    onStyleToggle: () -> Unit,
    onSearchClick: () -> Unit,
    expanded: Boolean,
    onExpandedChange: (Boolean) -> Unit,
    topBanner: TopBannerState = TopBannerState(),
    onTopBannerClick: () -> Unit = {},
    onTopBannerDismiss: () -> Unit = {},
    onMenuBoundsChanged: (Rect) -> Unit = {},
    onRightToolsBoundsChanged: (Rect) -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Smoothly rotates ExpandMore based on orientation and state
    val context = LocalContext.current
    val density = LocalDensity.current
    val buttonSize = dimensionResource(id = R.dimen.button_height)
    val targetRotation = if (isLandscape) {
        if (expanded) 270f else 90f
    } else {
        if (expanded) 180f else 0f
    }

    val rotation by animateFloatAsState(
        targetValue = targetRotation,
        label = "rotate"
    )

    // Keep the last visible banner content so collapse animation stays smooth while tucking back in
    var renderedBanner by remember { mutableStateOf(topBanner) }
    if (topBanner.isVisible) {
        renderedBanner = topBanner
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(dimensionResource(id = R.dimen.text_lg))
    ) {
        // --- LEFT: Hamburger Menu (emerges smoothly from Menu circle & tucks back into it on close) ---
        // Portrait: expands up to 12.dp before the right button.
        // Landscape: caps at half screen width (matching the 0.5f left bottom sheet).
        val leftBannerContainerModifier = if (isLandscape) {
            Modifier
                .align(Alignment.TopStart)
                .fillMaxWidth(0.5f)
        } else {
            Modifier
                .align(Alignment.TopStart)
                .padding(end = buttonSize + 12.dp)
        }

        BoxWithConstraints(
            modifier = leftBannerContainerModifier,
            contentAlignment = Alignment.TopStart
        ) {
            val expandedWidth = maxWidth.coerceAtLeast(buttonSize)

            val pillWidth by animateDpAsState(
                targetValue = if (topBanner.isVisible) expandedWidth else buttonSize,
                animationSpec = if (topBanner.isVisible) {
                    spring(
                        dampingRatio = 0.80f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                } else {
                    tween(
                        durationMillis = 320,
                        easing = FastOutSlowInEasing
                    )
                },
                label = "topBannerWidth"
            )

            val contentProgress by animateFloatAsState(
                targetValue = if (topBanner.isVisible) 1f else 0f,
                animationSpec = if (topBanner.isVisible) {
                    tween(
                        durationMillis = 260,
                        delayMillis = 80,
                        easing = FastOutSlowInEasing
                    )
                } else {
                    tween(
                        durationMillis = 160,
                        easing = FastOutSlowInEasing
                    )
                },
                label = "topBannerContentProgress"
            )

            val slideDistancePx = with(density) { 26.dp.toPx() }
            val isPillExtended = pillWidth > buttonSize + 2.dp

            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                border = if (contentProgress > 0.05f) {
                    BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f * contentProgress)
                    )
                } else {
                    null
                },
                modifier = Modifier
                    .width(pillWidth)
                    .height(buttonSize)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                ) {
                    // Sliding Notification Body — emerges from behind the Menu button & tucks back into it
                    if (isPillExtended) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = buttonSize)
                                .graphicsLayer {
                                    alpha = contentProgress
                                    translationX = -slideDistancePx * (1f - contentProgress)
                                }
                        ) {
                            VerticalDivider(
                                modifier = Modifier.height(24.dp),
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                            )

                            // Tappable Notification Body -> opens target action
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clickable(enabled = topBanner.isVisible) {
                                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                        onTopBannerClick()
                                    }
                                    .padding(start = 10.dp, end = 4.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = renderedBanner.icon,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text(
                                        text = renderedBanner.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!renderedBanner.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = renderedBanner.subtitle ?: "",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 11.sp,
                                            lineHeight = 14.sp,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            // Right Dismiss (X) Button
                            IconButton(
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                    onTopBannerDismiss()
                                },
                                enabled = topBanner.isVisible,
                                modifier = Modifier
                                    .padding(end = 4.dp)
                                    .size(36.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = stringResource(id = R.string.clear),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Menu Button Anchor — seamless inside expanded pill (no circular border/ripple when toast is open)
                    val menuInteractionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .align(Alignment.CenterStart)
                            .size(buttonSize)
                            .onGloballyPositioned { coords ->
                                onMenuBoundsChanged(coords.boundsInRoot())
                            }
                            .zIndex(2f)
                            .then(
                                if (isPillExtended) {
                                    Modifier.clickable(
                                        interactionSource = menuInteractionSource,
                                        indication = null
                                    ) {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        onMenuClick()
                                    }
                                } else {
                                    Modifier
                                        .clip(CircleShape)
                                        .clickable {
                                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                            onMenuClick()
                                        }
                                }
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(id = R.string.open_menu)
                        )
                    }
                }
            }
        }

        // --- RIGHT: Expandable Action Button ---
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .onGloballyPositioned { coords ->
                        onRightToolsBoundsChanged(coords.boundsInRoot())
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedVisibility(visible = expanded) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = dimensionResource(id = R.dimen.text_sm))
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                onExpandedChange(false)
                                onSearchClick()
                            },
                            shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_10)),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(id = R.string.search_location)
                            )
                        }

                        Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.text_sm)))

                        SmallFloatingActionButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                onExpandedChange(false)
                                onStyleToggle()
                            },
                            shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_10)),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                Icons.Default.Map,
                                contentDescription = stringResource(id = R.string.toggle_style)
                            )
                        }
                    }
                }

                FloatingActionButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onExpandedChange(!expanded)
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = stringResource(id = R.string.expand_options),
                        modifier = Modifier.rotate(rotation)
                    )
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .onGloballyPositioned { coords ->
                        onRightToolsBoundsChanged(coords.boundsInRoot())
                    },
                horizontalAlignment = Alignment.End
            ) {
                FloatingActionButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onExpandedChange(!expanded)
                    },
                    shape = CircleShape,
                    containerColor = MaterialTheme.colorScheme.surface,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(buttonSize)
                ) {
                    Icon(
                        Icons.Default.ExpandMore,
                        contentDescription = stringResource(id = R.string.expand_options),
                        modifier = Modifier.rotate(rotation)
                    )
                }

                AnimatedVisibility(visible = expanded) {
                    Column(
                        horizontalAlignment = Alignment.End,
                        modifier = Modifier.padding(top = dimensionResource(id = R.dimen.text_sm))
                    ) {
                        SmallFloatingActionButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                onExpandedChange(false)
                                onSearchClick()
                            },
                            shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_10)),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                Icons.Default.Search,
                                contentDescription = stringResource(id = R.string.search_location)
                            )
                        }

                        Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_sm)))

                        SmallFloatingActionButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                onExpandedChange(false)
                                onStyleToggle()
                            },
                            shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_10)),
                            containerColor = MaterialTheme.colorScheme.surface,
                            contentColor = MaterialTheme.colorScheme.onSurface
                        ) {
                            Icon(
                                Icons.Default.Map,
                                contentDescription = stringResource(id = R.string.toggle_style)
                            )
                        }
                    }
                }
            }
        }
    }
}
