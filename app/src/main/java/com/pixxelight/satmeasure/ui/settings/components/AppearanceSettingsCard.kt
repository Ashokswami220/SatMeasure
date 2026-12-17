package com.pixxelight.satmeasure.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
fun AppearanceCard(
    dynamicColor: Boolean,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onDynamicColorChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_36)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column {
            Text(
                text = stringResource(id = R.string.appearance),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = dimensionResource(id = R.dimen.text_lg),
                    top = dimensionResource(id = R.dimen.text_sm),
                    bottom = dimensionResource(id = R.dimen.corner_sm)
                )
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = dimensionResource(id = R.dimen.spacing_sm_minus),
                        end = dimensionResource(id = R.dimen.spacing_sm_minus),
                        bottom = dimensionResource(id = R.dimen.spacing_sm_minus)
                    ),
                horizontalArrangement = Arrangement.spacedBy(
                    dimensionResource(id = R.dimen.corner_sm)
                )
            ) {
                SettingsToggleCard(
                    title = stringResource(id = R.string.theme_mode),
                    subtitle = when (themeMode) {
                        ThemeMode.DARK -> stringResource(id = R.string.theme_dark)
                        ThemeMode.LIGHT -> stringResource(id = R.string.theme_light)
                        ThemeMode.SYSTEM -> stringResource(id = R.string.theme_system)
                    },
                    icon = Icons.Outlined.DarkMode,
                    checked = true,
                    isDarkTheme = isDarkTheme,
                    modifier = Modifier.weight(1f),
                    actionContent = {
                        var themeMenuExpanded by remember { mutableStateOf(false) }
                        var pillSize by remember { mutableStateOf(IntSize.Zero) }

                        Box(
                            modifier = Modifier
                                .padding(
                                    end = dimensionResource(id = R.dimen.dimen_7),
                                    bottom = dimensionResource(id = R.dimen.dimen_7)
                                )
                                .onGloballyPositioned { pillSize = it.size }
                        ) {
                            if (!themeMenuExpanded) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                        .clickable {
                                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                            themeMenuExpanded = true
                                        }
                                        .padding(
                                            horizontal = dimensionResource(id = R.dimen.text_lg),
                                            vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = when (themeMode) {
                                            ThemeMode.DARK -> stringResource(id = R.string.theme_dark)
                                            ThemeMode.LIGHT -> stringResource(id = R.string.theme_light)
                                            ThemeMode.SYSTEM -> stringResource(id = R.string.theme_system)
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            } else {
                                Spacer(
                                    modifier = Modifier
                                        .width(with(LocalDensity.current) { pillSize.width.toDp() })
                                        .height(with(LocalDensity.current) { pillSize.height.toDp() })
                                )
                            }

                            if (themeMenuExpanded) {
                                Popup(
                                    alignment = Alignment.BottomCenter,
                                    onDismissRequest = { themeMenuExpanded = false },
                                    properties = PopupProperties(focusable = true)
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(with(LocalDensity.current) { pillSize.width.toDp() })
                                            .border(
                                                dimensionResource(id = R.dimen.dimen_1),
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                                RoundedCornerShape(dimensionResource(id = R.dimen.text_lg))
                                            )
                                            .clip(RoundedCornerShape(dimensionResource(id = R.dimen.text_lg)))
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .padding(dimensionResource(id = R.dimen.spacing_xs)),
                                        verticalArrangement = Arrangement.spacedBy(
                                            dimensionResource(id = R.dimen.spacing_xs)
                                        )
                                    ) {
                                        val options = listOf(
                                            ThemeMode.LIGHT, ThemeMode.DARK, ThemeMode.SYSTEM
                                        )
                                        val labels = listOf(
                                            stringResource(id = R.string.theme_light),
                                            stringResource(id = R.string.theme_dark),
                                            stringResource(id = R.string.theme_system)
                                        )
                                        options.forEachIndexed { index, mode ->
                                            val isSelected = themeMode == mode
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(CircleShape)
                                                    .clickable {
                                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                                        themeMenuExpanded = false
                                                        if (mode != themeMode) {
                                                            onThemeModeChange(mode)
                                                        }
                                                    }
                                                    .then(
                                                        if (isSelected) Modifier.background(
                                                            MaterialTheme.colorScheme.primary,
                                                            CircleShape
                                                        ) else Modifier
                                                    )
                                                    .padding(
                                                        vertical = dimensionResource(
                                                            id = R.dimen.spacing_sm_minus
                                                        )
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(
                                                    text = labels[index],
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = if (isSelected) MaterialTheme.colorScheme.onPrimary
                                                    else MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                )

                SettingsToggleCard(
                    title = stringResource(id = R.string.title_dynamic_color),
                    subtitle = stringResource(id = R.string.desc_dynamic_color),
                    icon = Icons.Default.Palette,
                    checked = dynamicColor,
                    isDarkTheme = isDarkTheme,
                    onCheckedChange = onDynamicColorChange,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}

@Composable
fun SettingsToggleCard(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean = false,
    isDarkTheme: Boolean = false,
    onCheckedChange: ((Boolean) -> Unit)? = null,
    actionContent: @Composable () -> Unit = {
        val context = LocalContext.current
        if (onCheckedChange != null) {
            Switch(
                checked = checked,
                onCheckedChange = {
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    onCheckedChange(it)
                },
                modifier = Modifier.scale(0.85f)
            )
        }
    }
) {
    val iconBgColor = if (checked) {
        if (isDarkTheme) MaterialTheme.colorScheme.inverseSurface
        else MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerHigh
    }
    val iconColor =
        if (checked) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.onSurfaceVariant

    Card(
        modifier = modifier.aspectRatio(1f),
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_36)),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Box(
                    modifier = Modifier
                        .padding(
                            start = dimensionResource(id = R.dimen.spacing_sm_minus),
                            top = dimensionResource(id = R.dimen.spacing_sm_minus)
                        )
                        .size(dimensionResource(id = R.dimen.dimen_60))
                        .clip(CircleShape)
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(dimensionResource(id = R.dimen.icon_lg))
                    )
                }
                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_sm)))
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = dimensionResource(id = R.dimen.text_sm))
                )
                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.spacing_xxs)))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = dimensionResource(id = R.dimen.text_sm))
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        start = dimensionResource(id = R.dimen.spacing_sm_minus),
                        end = dimensionResource(id = R.dimen.spacing_sm_minus),
                        bottom = dimensionResource(id = R.dimen.spacing_sm_minus)
                    ),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                actionContent()
            }
        }
    }
}
