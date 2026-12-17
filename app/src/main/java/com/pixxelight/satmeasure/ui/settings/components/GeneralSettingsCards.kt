package com.pixxelight.satmeasure.ui.settings.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.Vibration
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
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.pixxelight.satmeasure.LocalOnChangeLanguage
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
fun AppLanguageCard(isDarkTheme: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val onChangeLanguage = LocalOnChangeLanguage.current
    val currentLocale = LocalConfiguration.current.locales.let {
        if (!it.isEmpty) it[0]?.language.orEmpty() else "en"
    }
    val appLanguage = if (currentLocale.contains("hi")) {
        stringResource(id = R.string.lang_hindi)
    } else {
        stringResource(id = R.string.lang_english)
    }
    var languageMenuExpanded by remember { mutableStateOf(false) }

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
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            var languagePillSize by remember { mutableStateOf(IntSize.Zero) }

            Box(
                modifier = Modifier
                    .padding(end = dimensionResource(id = R.dimen.spacing_xs))
                    .onGloballyPositioned { languagePillSize = it.size }
            ) {
                if (!languageMenuExpanded) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .border(
                                dimensionResource(id = R.dimen.dimen_1),
                                MaterialTheme.colorScheme.outline,
                                CircleShape
                            )
                            .clickable {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                languageMenuExpanded = true
                            }
                            .padding(
                                horizontal = dimensionResource(id = R.dimen.text_lg),
                                vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = appLanguage,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    Spacer(
                        modifier = Modifier
                            .width(with(LocalDensity.current) { languagePillSize.width.toDp() })
                            .height(with(LocalDensity.current) { languagePillSize.height.toDp() })
                    )
                }

                if (languageMenuExpanded) {
                    Popup(
                        alignment = Alignment.BottomCenter,
                        onDismissRequest = { languageMenuExpanded = false },
                        properties = PopupProperties(focusable = true)
                    ) {
                        Column(
                            modifier = Modifier
                                .width(
                                    with(LocalDensity.current) { languagePillSize.width.toDp() }.let {
                                        val minW = dimensionResource(id = R.dimen.dimen_100)
                                        if (it < minW) minW else it
                                    }
                                )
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
                            val options = listOf("en", "hi")
                            val labels = listOf(
                                stringResource(id = R.string.lang_english),
                                stringResource(id = R.string.lang_hindi)
                            )

                            options.forEachIndexed { index, langTag ->
                                val isSelected = currentLocale.contains(langTag) ||
                                    (langTag == "en" && !currentLocale.contains("hi"))
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(CircleShape)
                                        .clickable {
                                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                            languageMenuExpanded = false
                                            if (!isSelected) {
                                                onChangeLanguage(langTag)
                                            }
                                        }
                                        .then(
                                            if (isSelected) Modifier.background(
                                                MaterialTheme.colorScheme.primary,
                                                CircleShape
                                            ) else Modifier
                                        )
                                        .padding(
                                            vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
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
