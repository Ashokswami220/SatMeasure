package com.pixxelight.satmeasure.ui.settings.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.pixxelight.satmeasure.R

data class WavyShape(
    private val periodDp: Float = 80f,
    private val amplitudeDp: Float = 2.5f,
    private val cornerRadiusDp: Float = 24f,
    private val phaseOffset: Float = 0f
) : Shape {
    override fun createOutline(
        size: androidx.compose.ui.geometry.Size,
        layoutDirection: LayoutDirection,
        density: Density
    ): Outline {
        val period = periodDp * density.density
        val amplitude = amplitudeDp * density.density
        val r = cornerRadiusDp * density.density
        val path = Path()

        val w = size.width
        val h = size.height
        val actualR = kotlin.math.min(r, kotlin.math.min(w / 2, h / 2))

        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(0f, 0f, 2 * actualR, 2 * actualR),
            startAngleDegrees = 180f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )

        val steps = 40
        val topLen = w - 2 * actualR
        val wavesX = kotlin.math.max(1, kotlin.math.round(topLen / period).toInt())
        for (i in 1..(wavesX * steps)) {
            val frac = i / (wavesX * steps).toFloat()
            val x = actualR + frac * topLen
            val env = kotlin.math.sin(frac * kotlin.math.PI).toFloat()
            val currentAmp = env * amplitude
            val y = currentAmp - currentAmp * kotlin.math.cos(
                (frac * wavesX - phaseOffset) * 2 * kotlin.math.PI
            ).toFloat()
            path.lineTo(x, y)
        }

        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(w - 2 * actualR, 0f, w, 2 * actualR),
            startAngleDegrees = 270f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )

        val rightLen = h - 2 * actualR
        val wavesY = kotlin.math.max(1, kotlin.math.round(rightLen / period).toInt())
        for (i in 1..(wavesY * steps)) {
            val frac = i / (wavesY * steps).toFloat()
            val y = actualR + frac * rightLen
            val env = kotlin.math.sin(frac * kotlin.math.PI).toFloat()
            val currentAmp = env * amplitude
            val x = w - currentAmp + currentAmp * kotlin.math.cos(
                (frac * wavesY - phaseOffset) * 2 * kotlin.math.PI
            ).toFloat()
            path.lineTo(x, y)
        }

        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(w - 2 * actualR, h - 2 * actualR, w, h),
            startAngleDegrees = 0f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )

        for (i in 1..(wavesX * steps)) {
            val frac = i / (wavesX * steps).toFloat()
            val x = w - actualR - frac * topLen
            val env = kotlin.math.sin(frac * kotlin.math.PI).toFloat()
            val currentAmp = env * amplitude
            val y = h - currentAmp + currentAmp * kotlin.math.cos(
                (frac * wavesX - phaseOffset) * 2 * kotlin.math.PI
            ).toFloat()
            path.lineTo(x, y)
        }

        path.arcTo(
            rect = androidx.compose.ui.geometry.Rect(0f, h - 2 * actualR, 2 * actualR, h),
            startAngleDegrees = 90f,
            sweepAngleDegrees = 90f,
            forceMoveTo = false
        )

        for (i in 1..(wavesY * steps)) {
            val frac = i / (wavesY * steps).toFloat()
            val y = h - actualR - frac * rightLen
            val env = kotlin.math.sin(frac * kotlin.math.PI).toFloat()
            val currentAmp = env * amplitude
            val x = currentAmp - currentAmp * kotlin.math.cos(
                (frac * wavesY - phaseOffset) * 2 * kotlin.math.PI
            ).toFloat()
            path.lineTo(x, y)
        }

        path.close()
        return Outline.Generic(path)
    }
}

@Composable
fun RemoveAdsCard(
    isDarkTheme: Boolean,
    isPro: Boolean = false,
    onClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val infiniteTransition = rememberInfiniteTransition(label = "wave_anim")
    val phase by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(2500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "wave_phase"
    )

    Card(
        modifier = modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.dimen_120))
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = WavyShape(phaseOffset = phase),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background),
        border = BorderStroke(
            dimensionResource(id = R.dimen.spacing_xs),
            MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .padding(dimensionResource(id = R.dimen.text_lg)),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(dimensionResource(id = R.dimen.icon_xl))
                        .clip(CircleShape)
                        .background(
                            if (isDarkTheme) MaterialTheme.colorScheme.inverseSurface
                            else MaterialTheme.colorScheme.inverseSurface.copy(alpha = 0.9f)
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        Icons.Outlined.Block,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxxl))
                    )
                }
                Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.spacing_md)))
                Column {
                    Text(
                        text = if (isPro) stringResource(id = R.string.title_pro_active)
                        else stringResource(id = R.string.remove_ads),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.spacing_xxs)))
                    Text(
                        text = if (isPro) stringResource(id = R.string.desc_pro_active)
                        else stringResource(id = R.string.desc_enjoy_ad_free),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Icon(
                Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
fun AccountCard(
    hasPendingDataRequest: Boolean,
    hasPendingAccountRequest: Boolean,
    isBusy: Boolean,
    showAdPrivacyOptions: Boolean = false,
    onAdPrivacyOptionsClick: () -> Unit = {},
    onDeleteDataClick: () -> Unit,
    onCancelDataRequestClick: () -> Unit,
    onDeleteAccountClick: () -> Unit,
    onCancelAccountRequestClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_lg)),
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.dimen_36)),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        )
    ) {
        Column(
            modifier = Modifier.padding(bottom = dimensionResource(id = R.dimen.spacing_sm_minus))
        ) {
            Text(
                text = stringResource(id = R.string.account),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(
                    start = dimensionResource(id = R.dimen.text_lg),
                    top = dimensionResource(id = R.dimen.text_sm),
                    bottom = dimensionResource(id = R.dimen.corner_sm)
                )
            )

            Card(
                onClick = { if (!hasPendingDataRequest && !isBusy) onDeleteDataClick() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dimensionResource(id = R.dimen.dimen_70))
                    .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                shape = CircleShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(dimensionResource(id = R.dimen.icon_xl))
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.Delete,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxxl))
                        )
                    }
                    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.spacing_md)))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasPendingDataRequest) {
                                stringResource(id = R.string.title_data_deletion_requested)
                            } else {
                                stringResource(id = R.string.title_delete_my_data)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (hasPendingDataRequest) {
                                stringResource(id = R.string.desc_deletion_in_7_working_days)
                            } else {
                                stringResource(id = R.string.desc_delete_my_data)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasPendingDataRequest) {
                        TextButton(
                            onClick = onCancelDataRequestClick,
                            enabled = !isBusy
                        ) {
                            Text(stringResource(id = R.string.action_cancel))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.corner_sm)))

            Card(
                onClick = { if (!hasPendingAccountRequest && !isBusy) onDeleteAccountClick() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(dimensionResource(id = R.dimen.dimen_70))
                    .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                shape = CircleShape,
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(dimensionResource(id = R.dimen.icon_xl))
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Outlined.PersonRemove,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxxl))
                        )
                    }
                    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.spacing_md)))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (hasPendingAccountRequest) {
                                stringResource(id = R.string.title_account_deletion_requested)
                            } else {
                                stringResource(id = R.string.title_delete_my_account)
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = if (hasPendingAccountRequest) {
                                stringResource(id = R.string.desc_deletion_in_7_working_days)
                            } else {
                                stringResource(id = R.string.desc_delete_my_account)
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (hasPendingAccountRequest) {
                        TextButton(
                            onClick = onCancelAccountRequestClick,
                            enabled = !isBusy
                        ) {
                            Text(stringResource(id = R.string.action_cancel))
                        }
                    }
                }
            }

            if (showAdPrivacyOptions) {
                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.corner_sm)))
                Card(
                    onClick = onAdPrivacyOptionsClick,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dimensionResource(id = R.dimen.dimen_70))
                        .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                    shape = CircleShape,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.background)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = dimensionResource(id = R.dimen.corner_sm)),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(dimensionResource(id = R.dimen.icon_xl))
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                Icons.Outlined.PrivacyTip,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(dimensionResource(id = R.dimen.text_xxxl))
                            )
                        }
                        Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.spacing_md)))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(id = R.string.title_ad_privacy_options),
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(id = R.string.desc_ad_privacy_options),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
