package com.pixxelight.satmeasure.ui.paywall

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.HapticHelper
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val color: Color,
    val isCircle: Boolean,
    val spinSpeed: Float,
    val initialRotation: Float,
    val gravityFactor: Float
)

/**
 * Full-screen celebratory animation shown when a user completes a Premium subscription or
 * Lifetime purchase, replacing the plain toast with a smooth confetti burst, glowing badge,
 * and unlocked perks summary.
 */
@Composable
fun PremiumCelebrationOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(240)),
        exit = fadeOut(animationSpec = tween(220))
    ) {
        val badgeScale = remember { Animatable(0.25f) }
        val cardScale = remember { Animatable(0.88f) }
        val contentAlpha = remember { Animatable(0f) }
        val burstProgress = remember { Animatable(0f) }
        val ringProgress = remember { Animatable(0f) }

        val infiniteTransition = rememberInfiniteTransition(label = "premiumGlow")
        val haloPulse by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1400, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "haloPulse"
        )

        val primaryColor = MaterialTheme.colorScheme.primary
        val particles = remember(primaryColor) {
            val palette = listOf(
                Color(0xFFF59E0B), // Gold
                Color(0xFFFBBF24), // Amber
                Color(0xFF10B981), // Emerald
                Color(0xFF38BDF8), // Sky
                Color(0xFFA855F7), // Violet
                primaryColor,
                Color(0xFFFFFFFF)
            )
            val rng = Random(2026)
            List(56) { index ->
                val spreadAngle = ((index.toFloat() / 56f) * 2f * PI.toFloat()) +
                    (rng.nextFloat() - 0.5f) * 0.22f
                ConfettiParticle(
                    angleRad = spreadAngle,
                    speed = 0.42f + rng.nextFloat() * 0.85f,
                    sizeDp = 5f + rng.nextFloat() * 6f,
                    color = palette[index % palette.size],
                    isCircle = index % 3 == 0,
                    spinSpeed = (rng.nextFloat() - 0.5f) * 540f,
                    initialRotation = rng.nextFloat() * 360f,
                    gravityFactor = 0.45f + rng.nextFloat() * 0.55f
                )
            }
        }

        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            HapticHelper.trigger(context, HapticHelper.Type.HEAVY)
            launch {
                cardScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            }
            launch {
                badgeScale.animateTo(
                    targetValue = 1f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessLow
                    )
                )
            }
            launch {
                ringProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 1050, easing = FastOutSlowInEasing)
                )
            }
            launch {
                burstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2200, easing = LinearEasing)
                )
            }
            launch {
                delay(140L)
                contentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 360, easing = FastOutSlowInEasing)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.62f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {
                        if (contentAlpha.value > 0.8f) {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onDismiss()
                        }
                    }
                ),
            contentAlignment = Alignment.Center
        ) {
            // Full-screen celebratory confetti & ripple canvas
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width / 2f, size.height * 0.42f)
                val maxTravel = minOf(size.width, size.height) * 0.56f

                // Expanding glow rings
                val ringT = ringProgress.value
                if (ringT in 0.01f..0.99f) {
                    val alpha1 = (1f - ringT).coerceIn(0f, 1f) * 0.55f
                    drawCircle(
                        color = Color(0xFFFBBF24).copy(alpha = alpha1),
                        radius = 48.dp.toPx() + (maxTravel * 0.62f * ringT),
                        center = origin,
                        style = Stroke(width = (3.5f * (1f - ringT * 0.7f)).dp.toPx())
                    )
                    val delayedT = ((ringT - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    if (delayedT > 0f) {
                        val alpha2 = (1f - delayedT) * 0.42f
                        drawCircle(
                            color = primaryColor.copy(alpha = alpha2),
                            radius = 38.dp.toPx() + (maxTravel * 0.50f * delayedT),
                            center = origin,
                            style = Stroke(width = (2.5f * (1f - delayedT * 0.6f)).dp.toPx())
                        )
                    }
                }

                // Confetti particles
                val t = burstProgress.value
                if (t in 0.001f..0.999f) {
                    val easedOut = 1f - (1f - t) * (1f - t) * (1f - t)
                    val fade = when {
                        t < 0.08f -> t / 0.08f
                        t > 0.68f -> ((1f - t) / 0.32f).coerceIn(0f, 1f)
                        else -> 1f
                    }
                    particles.forEach { p ->
                        val distance = maxTravel * p.speed * easedOut
                        val gravityDrop = (t * t) * 230.dp.toPx() * p.gravityFactor
                        val x = origin.x + cos(p.angleRad) * distance
                        val y = origin.y + sin(p.angleRad) * distance + gravityDrop
                        val pxSize = p.sizeDp.dp.toPx()
                        val particleColor = p.color.copy(alpha = fade * 0.95f)

                        if (p.isCircle) {
                            drawCircle(
                                color = particleColor,
                                radius = pxSize * 0.45f,
                                center = Offset(x, y)
                            )
                        } else {
                            rotate(
                                degrees = p.initialRotation + p.spinSpeed * t,
                                pivot = Offset(x, y)
                            ) {
                                drawRoundRect(
                                    color = particleColor,
                                    topLeft = Offset(x - pxSize * 0.65f, y - pxSize * 0.32f),
                                    size = Size(pxSize * 1.3f, pxSize * 0.64f),
                                    cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx())
                                )
                            }
                        }
                    }
                }
            }

            // Centered Celebration Card
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(
                    1.dp,
                    MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                ),
                shadowElevation = 16.dp,
                modifier = Modifier
                    .padding(horizontal = 28.dp)
                    .widthIn(max = 360.dp)
                    .fillMaxWidth()
                    .scale(cardScale.value)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = {}
                    )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    // Glowing Premium Emblem
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(104.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(96.dp)
                                .scale(haloPulse)
                                .clip(CircleShape)
                                .background(
                                    Brush.radialGradient(
                                        colors = listOf(
                                            Color(0xFFF59E0B).copy(alpha = 0.34f),
                                            primaryColor.copy(alpha = 0.14f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Box(
                            modifier = Modifier
                                .size(76.dp)
                                .scale(badgeScale.value)
                                .clip(CircleShape)
                                .background(
                                    Brush.linearGradient(
                                        colors = listOf(
                                            Color(0xFFF59E0B),
                                            Color(0xFFD97706)
                                        )
                                    )
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WorkspacePremium,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .alpha(contentAlpha.value),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = stringResource(id = R.string.msg_pro_unlocked),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )

                        Spacer(modifier = Modifier.height(18.dp))

                        val perks = listOf(
                            stringResource(id = R.string.premium_point_ad_free),
                            stringResource(id = R.string.premium_point_cloud),
                            stringResource(id = R.string.premium_point_no_watermark)
                        )
                        Column(
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            perks.forEach { perk ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            MaterialTheme.colorScheme.surfaceContainerLow
                                        )
                                        .padding(horizontal = 14.dp, vertical = 10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = null,
                                        tint = Color(0xFF10B981),
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = perk,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(22.dp))

                        Button(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                onDismiss()
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.action_done),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
