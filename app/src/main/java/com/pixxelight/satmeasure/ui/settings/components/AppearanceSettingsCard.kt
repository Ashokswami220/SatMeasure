package com.pixxelight.satmeasure.ui.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.utils.HapticHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppearanceCard(
    hapticsEnabled: Boolean,
    themeMode: ThemeMode,
    isDarkTheme: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    onThemeModeChange: (ThemeMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var showThemeSheet by remember { mutableStateOf(false) }

    val activeThemeLabel = when (themeMode) {
        ThemeMode.DARK -> stringResource(id = R.string.theme_dark)
        ThemeMode.LIGHT -> stringResource(id = R.string.theme_light)
        ThemeMode.SYSTEM -> stringResource(id = R.string.theme_system)
    }
    val activeThemeIcon = when (themeMode) {
        ThemeMode.DARK -> Icons.Outlined.DarkMode
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    }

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
                    subtitle = activeThemeLabel,
                    icon = activeThemeIcon,
                    checked = true,
                    isDarkTheme = isDarkTheme,
                    onCardClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        showThemeSheet = true
                    },
                    modifier = Modifier.weight(1f),
                    actionContent = {
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 2.dp)
                                .height(40.dp)
                                .clip(CircleShape)
                                .clickable {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    showThemeSheet = true
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = activeThemeLabel,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                )

                SettingsToggleCard(
                    title = stringResource(id = R.string.haptic_feedback),
                    subtitle = stringResource(id = R.string.desc_haptic_feedback),
                    icon = Icons.Outlined.Vibration,
                    checked = hapticsEnabled,
                    isDarkTheme = isDarkTheme,
                    onCardClick = {
                        val next = !hapticsEnabled
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onHapticsChange(next)
                    },
                    onCheckedChange = onHapticsChange,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }

    if (showThemeSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        val sheetBg = if (isDarkTheme) {
            lerp(
                MaterialTheme.colorScheme.surfaceContainerHigh,
                MaterialTheme.colorScheme.surfaceVariant,
                0.35f
            )
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        }
        val unselectedRowBg = if (isDarkTheme) {
            MaterialTheme.colorScheme.surfaceContainerHighest
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        }
        val unselectedBorder = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(
                alpha = if (isDarkTheme) 0.6f else 0.45f
            )
        )

        ModalBottomSheet(
            onDismissRequest = { showThemeSheet = false },
            sheetState = sheetState,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            containerColor = sheetBg,
            scrimColor = Color.Black.copy(alpha = if (isDarkTheme) 0.65f else 0.45f),
            dragHandle = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp, bottom = 4.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(40.dp)
                            .height(4.dp)
                            .clip(CircleShape)
                            .background(
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                    )
                }
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 22.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.theme_mode),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            showThemeSheet = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                val themeOptions = listOf(
                    Triple(
                        ThemeMode.LIGHT,
                        stringResource(id = R.string.theme_light),
                        Icons.Outlined.LightMode
                    ),
                    Triple(
                        ThemeMode.DARK,
                        stringResource(id = R.string.theme_dark),
                        Icons.Outlined.DarkMode
                    ),
                    Triple(
                        ThemeMode.SYSTEM,
                        stringResource(id = R.string.theme_system),
                        Icons.Outlined.BrightnessAuto
                    )
                )

                themeOptions.forEach { (mode, label, modeIcon) ->
                    val isSelected = themeMode == mode
                    val itemShape = if (isSelected) CircleShape else RoundedCornerShape(16.dp)
                    val containerColor = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        unselectedRowBg
                    }
                    val contentColor = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }

                    Surface(
                        shape = itemShape,
                        color = containerColor,
                        border = if (isSelected) null else unselectedBorder,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(itemShape)
                            .clickable {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                showThemeSheet = false
                                if (mode != themeMode) {
                                    onThemeModeChange(mode)
                                }
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 18.dp, vertical = 15.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Icon(
                                    imageVector = modeIcon,
                                    contentDescription = null,
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = contentColor
                                )
                            }

                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = stringResource(id = R.string.cd_selected),
                                    tint = contentColor,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                    }
                }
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
    onCardClick: (() -> Unit)? = null,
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

    val cardShape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_36))
    Card(
        modifier = modifier
            .aspectRatio(1f)
            .clip(cardShape)
            .then(if (onCardClick != null) Modifier.clickable(onClick = onCardClick) else Modifier),
        shape = cardShape,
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
