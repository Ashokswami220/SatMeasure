package com.pixxelight.satmeasure.ui.paywall

import androidx.activity.compose.BackHandler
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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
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
 * Full-screen celebratory experience shown when a user completes a Premium subscription or
 * Lifetime purchase. Slides smoothly downward off screen on close.
 */
@Composable
fun PremiumCelebrationOverlay(
    visible: Boolean,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current

    BackHandler(enabled = visible) {
        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
        onDismiss()
    }

    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(animationSpec = tween(240)) +
            slideInVertically(
                animationSpec = tween(320, easing = FastOutSlowInEasing),
                initialOffsetY = { it / 8 }
            ),
        exit = slideOutVertically(
            animationSpec = tween(380, easing = FastOutSlowInEasing),
            targetOffsetY = { it }
        ) + fadeOut(animationSpec = tween(280))
    ) {
        val badgeScale = remember { Animatable(0.25f) }
        val contentAlpha = remember { Animatable(0f) }
        val burstProgress = remember { Animatable(0f) }
        val ringProgress = remember { Animatable(0f) }

        val infiniteTransition = rememberInfiniteTransition(label = "premiumGlow")
        val haloPulse by infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.10f,
            animationSpec = infiniteRepeatable(
                animation = tween(1450, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "haloPulse"
        )

        val baseBg = MaterialTheme.colorScheme.background
        val primaryColor = MaterialTheme.colorScheme.primary
        val isDark = baseBg.luminance() < 0.5f

        val fullScreenGradient = Brush.verticalGradient(
            colorStops = arrayOf(
                0.00f to lerp(baseBg, Color(0xFFF59E0B), if (isDark) 0.22f else 0.14f),
                0.30f to lerp(baseBg, primaryColor, if (isDark) 0.18f else 0.10f),
                0.68f to baseBg,
                1.00f to baseBg
            )
        )

        val particles = remember(primaryColor) {
            val palette = listOf(
                Color(0xFFF59E0B), // Gold
                Color(0xFFFBBF24), // Amber
                Color(0xFF10B981), // Emerald
                Color(0xFF38BDF8), // Sky
                Color(0xFFA855F7), // Violet
                primaryColor,
                Color(0xFFFB7185)  // Rose
            )
            val rng = Random(2027)
            List(64) { index ->
                val spreadAngle = ((index.toFloat() / 64f) * 2f * PI.toFloat()) +
                    (rng.nextFloat() - 0.5f) * 0.22f
                ConfettiParticle(
                    angleRad = spreadAngle,
                    speed = 0.42f + rng.nextFloat() * 0.88f,
                    sizeDp = 5.5f + rng.nextFloat() * 6f,
                    color = palette[index % palette.size],
                    isCircle = index % 3 == 0,
                    spinSpeed = (rng.nextFloat() - 0.5f) * 560f,
                    initialRotation = rng.nextFloat() * 360f,
                    gravityFactor = 0.48f + rng.nextFloat() * 0.55f
                )
            }
        }

        LaunchedEffect(visible) {
            if (!visible) return@LaunchedEffect
            HapticHelper.trigger(context, HapticHelper.Type.HEAVY)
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
                    animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing)
                )
            }
            launch {
                burstProgress.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 2400, easing = LinearEasing)
                )
            }
            launch {
                delay(160L)
                contentAlpha.animateTo(
                    targetValue = 1f,
                    animationSpec = tween(durationMillis = 380, easing = FastOutSlowInEasing)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(fullScreenGradient)
        ) {
            // Full-screen celebratory confetti & expanding glow rings
            Canvas(modifier = Modifier.fillMaxSize()) {
                val origin = Offset(size.width / 2f, size.height * 0.30f)
                val maxTravel = minOf(size.width, size.height) * 0.65f

                val ringT = ringProgress.value
                if (ringT in 0.01f..0.99f) {
                    val alpha1 = (1f - ringT).coerceIn(0f, 1f) * 0.52f
                    drawCircle(
                        color = Color(0xFFFBBF24).copy(alpha = alpha1),
                        radius = 52.dp.toPx() + (maxTravel * 0.65f * ringT),
                        center = origin,
                        style = Stroke(width = (3.5f * (1f - ringT * 0.7f)).dp.toPx())
                    )
                    val delayedT = ((ringT - 0.18f) / 0.82f).coerceIn(0f, 1f)
                    if (delayedT > 0f) {
                        val alpha2 = (1f - delayedT) * 0.40f
                        drawCircle(
                            color = primaryColor.copy(alpha = alpha2),
                            radius = 40.dp.toPx() + (maxTravel * 0.52f * delayedT),
                            center = origin,
                            style = Stroke(width = (2.5f * (1f - delayedT * 0.6f)).dp.toPx())
                        )
                    }
                }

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
                        val gravityDrop = (t * t) * 280.dp.toPx() * p.gravityFactor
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

            // Full-screen foreground content (no card outline — clean editorial layout)
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Spacer(modifier = Modifier.weight(0.85f))

                // Glowing Premium Emblem
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(128.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(118.dp)
                            .scale(haloPulse)
                            .clip(CircleShape)
                            .background(
                                Brush.radialGradient(
                                    colors = listOf(
                                        Color(0xFFF59E0B).copy(alpha = 0.36f),
                                        primaryColor.copy(alpha = 0.14f),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .size(88.dp)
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
                            modifier = Modifier.size(46.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(22.dp))

                Column(
                    modifier = Modifier
                        .widthIn(max = 360.dp)
                        .fillMaxWidth()
                        .alpha(contentAlpha.value),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = stringResource(id = R.string.msg_pro_unlocked),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onBackground,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(30.dp))

                    // Plain vertical feature list (no card boxes or outlines)
                    val perks = listOf(
                        stringResource(id = R.string.premium_point_ad_free),
                        stringResource(id = R.string.premium_point_cloud),
                        stringResource(id = R.string.premium_point_pdf),
                        stringResource(id = R.string.premium_point_no_watermark),
                        stringResource(id = R.string.premium_point_branding)
                    )
                    Column(
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp)
                    ) {
                        perks.forEach { perk ->
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = Color(0xFF10B981),
                                    modifier = Modifier.size(22.dp)
                                )
                                Text(
                                    text = perk,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.weight(1.15f))

                // Bottom text-only Close button
                TextButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onDismiss()
                    },
                    modifier = Modifier
                        .alpha(contentAlpha.value)
                        .padding(bottom = 8.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.cd_close),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
