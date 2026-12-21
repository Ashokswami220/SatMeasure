package com.pixxelight.satmeasure.ui.components.bars

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
    onTopBannerDismiss: () -> Unit = {}
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    // Smoothly rotates ExpandMore based on orientation and state
    val context = LocalContext.current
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

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(dimensionResource(id = R.dimen.text_lg))
    ) {
        // --- LEFT: Hamburger Menu (expands smoothly into Top In-App Notification Pill) ---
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

        Box(
            modifier = leftBannerContainerModifier,
            contentAlignment = Alignment.TopStart
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surface,
                contentColor = MaterialTheme.colorScheme.onSurface,
                tonalElevation = 6.dp,
                shadowElevation = 6.dp,
                border = if (topBanner.isVisible) {
                    BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                    )
                } else {
                    null
                },
                modifier = Modifier
                    .height(buttonSize)
                    .animateContentSize(
                        animationSpec = spring(
                            dampingRatio = 0.84f,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = if (topBanner.isVisible) Modifier.fillMaxWidth() else Modifier
                ) {
                    // Menu Button — always stays clickable independently
                    Box(
                        modifier = Modifier
                            .size(buttonSize)
                            .clip(CircleShape)
                            .clickable {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                onMenuClick()
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Menu,
                            contentDescription = stringResource(id = R.string.open_menu)
                        )
                    }

                    // Expandable In-App Notification Toast Content
                    AnimatedVisibility(
                        visible = topBanner.isVisible,
                        enter = expandHorizontally(expandFrom = Alignment.Start) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.Start) + fadeOut()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .fillMaxHeight()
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
                                    .clickable {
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
                                        imageVector = topBanner.icon,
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
                                        text = topBanner.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 13.sp,
                                        lineHeight = 16.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (!topBanner.subtitle.isNullOrBlank()) {
                                        Text(
                                            text = topBanner.subtitle,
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
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    onTopBannerDismiss()
                                },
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
                }
            }
        }

        // --- RIGHT: Expandable Action Button ---
        if (isLandscape) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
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
                modifier = Modifier.align(Alignment.TopEnd),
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
