package com.pixxelight.satmeasure.ui.settings.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.pixxelight.satmeasure.LocalOnChangeLanguage
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.settings.AppLanguages
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.HapticHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppLanguageCard(isDarkTheme: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val onChangeLanguage = LocalOnChangeLanguage.current
    val currentLocaleTag = LocalConfiguration.current.locales.let {
        if (!it.isEmpty) it[0]?.language.orEmpty() else "en"
    }
    val selectedLanguage = remember(currentLocaleTag) {
        AppLanguages.findByTag(currentLocaleTag)
    }
    var showLanguageSheet by remember { mutableStateOf(false) }

    Card(
        onClick = {
            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
            showLanguageSheet = true
        },
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = dimensionResource(id = R.dimen.text_sm),
                    vertical = dimensionResource(id = R.dimen.corner_sm)
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val iconBgColor =
                    if (isDarkTheme) MaterialTheme.colorScheme.inverseSurface
                    else MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f)
                val iconColor = MaterialTheme.colorScheme.surface

                Box(
                    modifier = Modifier
                        .size(dimensionResource(id = R.dimen.dimen_42))
                        .clip(CircleShape)
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Language,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxl))
                    )
                }

                Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.text_sm)))

                Text(
                    text = stringResource(id = R.string.title_app_language),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.padding(end = dimensionResource(id = R.dimen.spacing_xs))
            ) {
                Text(
                    text = selectedLanguage.nativeName,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }

    if (showLanguageSheet) {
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
            onDismissRequest = { showLanguageSheet = false },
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
                    .fillMaxHeight(0.76f)
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(id = R.string.title_app_language),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    IconButton(
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            showLanguageSheet = false
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = stringResource(id = R.string.cd_close),
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentPadding = PaddingValues(top = 8.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(9.dp)
                ) {
                    items(AppLanguages.supported, key = { it.tag }) { option ->
                        val isSelected = option.tag == selectedLanguage.tag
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
                                    showLanguageSheet = false
                                    if (!isSelected) {
                                        onChangeLanguage(option.tag)
                                    }
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Language,
                                        contentDescription = null,
                                        tint = contentColor,
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Text(
                                            text = option.nativeName,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            color = contentColor
                                        )
                                        if (option.nativeName != option.englishName) {
                                            Text(
                                                text = option.englishName,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = contentColor.copy(alpha = 0.75f)
                                            )
                                        }
                                    }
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
}

@Composable
fun HapticFeedbackCard(
    isDarkTheme: Boolean,
    hapticsEnabled: Boolean,
    onHapticsChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = CircleShape,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(
                    horizontal = dimensionResource(id = R.dimen.text_sm),
                    vertical = dimensionResource(id = R.dimen.corner_sm)
                ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                val iconBgColor = if (hapticsEnabled) {
                    if (isDarkTheme) MaterialTheme.colorScheme.inverseSurface
                    else MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f)
                } else {
                    MaterialTheme.colorScheme.background
                }
                val iconColor =
                    if (hapticsEnabled) MaterialTheme.colorScheme.surface
                    else MaterialTheme.colorScheme.onSurfaceVariant

                Box(
                    modifier = Modifier
                        .size(dimensionResource(id = R.dimen.dimen_42))
                        .clip(CircleShape)
                        .background(iconBgColor),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Vibration,
                        contentDescription = null,
                        tint = iconColor,
                        modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxl))
                    )
                }

                Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.text_sm)))

                Text(
                    text = stringResource(id = R.string.haptic_feedback),
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            val context = LocalContext.current
            Switch(
                checked = hapticsEnabled,
                onCheckedChange = {
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    onHapticsChange(it)
                },
                modifier = Modifier
                    .padding(end = dimensionResource(id = R.dimen.spacing_xs))
                    .scale(0.85f)
            )
        }
    }
}

/**
 * Debug-only entry card in Settings that opens [DebugToolsScreen] to simulate Free, Monthly,
 * Yearly, Expiring Yearly, and Lifetime subscription states.
 */
@Composable
fun DebugProPreviewCard(
    entitlement: EntitlementState,
    activeOverride: DebugPlanOverride,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val overrideLabel = when (activeOverride) {
        DebugPlanOverride.NONE -> "Off (Real)"
        DebugPlanOverride.FREE -> "Free"
        DebugPlanOverride.MONTHLY -> "Monthly"
        DebugPlanOverride.YEARLY -> "Yearly"
        DebugPlanOverride.YEARLY_EXPIRING -> "Yearly (4d)"
        DebugPlanOverride.LIFETIME -> "Lifetime"
    }

    Card(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Outlined.BugReport,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        text = "Debug: Plan Tester ($overrideLabel)",
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Plots: ${entitlement.savedPlotsCount}/${entitlement.freeCloudSaveLimit} · PDFs: ${entitlement.monthlyPdfCount}/${entitlement.freeMonthlyPdfLimit} · Tap to test plans",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
