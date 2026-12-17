package com.pixxelight.satmeasure.ui.components.sheets

import android.content.Intent
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.ButtonDefaults.outlinedButtonColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.navigation.SatMesRoutes
import com.pixxelight.satmeasure.utils.HapticHelper
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun AppSidebar(
    currentRoute: String,
    authViewModel: AuthViewModel,
    isPremium: Boolean = false,
    isDrawerVisible: Boolean = true,
    onMenuSelect: (String) -> Unit
) {
    val context = LocalContext.current
    val authState by authViewModel.uiState.collectAsState()

    LaunchedEffect(authState.error) {
        authState.error?.let {
            Toast.makeText(context, it, Toast.LENGTH_LONG)
                .show()
            authViewModel.clearError()
        }
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val widthFraction = if (isLandscape) 0.4f else 0.65f

    ModalDrawerSheet(
        modifier = Modifier.fillMaxWidth(widthFraction)
    ) {
        Column(
            modifier = Modifier.fillMaxHeight()
        ) {
            val itemColors = NavigationDrawerItemDefaults.colors(
                unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                selectedIconColor = MaterialTheme.colorScheme.primary,
                selectedTextColor = MaterialTheme.colorScheme.primary,
                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
            ) {
                Spacer(
                    modifier = Modifier.height(
                        if (isLandscape) dimensionResource(
                            id = R.dimen.spacing_xs
                        ) else dimensionResource(id = R.dimen.text_lg)
                    )
                )

                val titlePadding = if (isLandscape) {
                    Modifier.padding(
                        start = dimensionResource(id = R.dimen.dimen_22),
                        end = dimensionResource(id = R.dimen.dimen_22),
                        top = dimensionResource(id = R.dimen.dimen_10),
                        bottom = dimensionResource(id = R.dimen.dimen_10)
                    )
                } else {
                    Modifier.padding(
                        start = dimensionResource(id = R.dimen.dimen_22),
                        end = dimensionResource(id = R.dimen.dimen_22),
                        top = dimensionResource(id = R.dimen.dimen_0),
                        bottom = dimensionResource(id = R.dimen.text_lg)
                    )
                }

                if (isPremium) {
                    PremiumWarpTitle(
                        text = "PREMIUM",
                        animate = isDrawerVisible,
                        modifier = titlePadding.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onMenuSelect(SatMesRoutes.PAYWALL)
                        }
                    )
                } else {
                    Text(
                        text = "SatMeasure",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = titlePadding
                    )
                }

                HorizontalDivider()

                // Profile Section (Alive and Premium)
                val profilePadding = if (isLandscape) {
                    Modifier.padding(
                        horizontal = dimensionResource(id = R.dimen.text_lg),
                        vertical = dimensionResource(id = R.dimen.corner_sm)
                    )
                } else {
                    Modifier.padding(
                        horizontal = dimensionResource(id = R.dimen.text_lg),
                        vertical = dimensionResource(id = R.dimen.text_lg)
                    )
                }

                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(profilePadding)
                        .clip(RoundedCornerShape(dimensionResource(id = R.dimen.text_lg))),
                    color = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.4f),
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_lg))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                horizontal = dimensionResource(id = R.dimen.text_lg),
                                vertical = dimensionResource(id = R.dimen.text_sm)
                            )
                    ) {
                        // Sleek Row Layout
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(dimensionResource(id = R.dimen.icon_xl))
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.tertiary),
                                contentAlignment = Alignment.Center
                            ) {
                                if (authState.currentUser?.photoUrl != null) {
                                    AsyncImage(
                                        model = authState.currentUser?.photoUrl,
                                        contentDescription = stringResource(
                                            id = R.string.profile_picture
                                        ),
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (authState.currentUser != null) {
                                    val name = authState.currentUser?.displayName
                                        ?: authState.currentUser?.email ?: "U"
                                    val initial = name.take(1)
                                        .uppercase()
                                    Text(
                                        text = initial,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onTertiary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.Person,
                                        contentDescription = stringResource(
                                            id = R.string.profile_picture
                                        ),
                                        modifier = Modifier.size(
                                            dimensionResource(id = R.dimen.text_xxxl)
                                        ),
                                        tint = MaterialTheme.colorScheme.onTertiary
                                    )
                                }
                            }
                            Spacer(
                                modifier = Modifier.width(dimensionResource(id = R.dimen.text_lg))
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                if (authState.currentUser != null) {
                                    Text(
                                        text = authState.currentUser?.displayName ?: "User",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(
                                        modifier = Modifier.height(
                                            dimensionResource(id = R.dimen.spacing_xxs)
                                        )
                                    )
                                    Text(
                                        text = authState.currentUser?.email ?: "",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.tertiary,
                                        maxLines = 1
                                    )
                                } else {
                                    Text(
                                        text = "••••••••••",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        letterSpacing = 2.sp
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_sm)))

                        // Auth Button
                        OutlinedButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                if (authState.currentUser == null) {
                                    authViewModel.signInWithGoogle(context)
                                } else {
                                    authViewModel.signOut()
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(dimensionResource(id = R.dimen.dimen_40)),
                            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
                            border = BorderStroke(
                                dimensionResource(id = R.dimen.dimen_1),
                                MaterialTheme.colorScheme.tertiary
                            ),
                            contentPadding = PaddingValues(dimensionResource(id = R.dimen.dimen_0)),
                            colors = outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.tertiary
                            )
                        ) {
                            if (authState.isLoading) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(
                                        dimensionResource(id = R.dimen.text_xxl)
                                    ),
                                    color = MaterialTheme.colorScheme.tertiary,
                                    strokeWidth = dimensionResource(id = R.dimen.spacing_xxs)
                                )
                            } else if (authState.currentUser == null) {
                                Text(stringResource(id = R.string.action_sign_in_with_google))
                            } else {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = null,
                                    modifier = Modifier
                                        .size(dimensionResource(id = R.dimen.text_xl))
                                        .padding(end = dimensionResource(id = R.dimen.spacing_xs))
                                )
                                Text(stringResource(id = R.string.action_logout))
                            }
                        }
                    }
                }

                HorizontalDivider()
                Spacer(
                    modifier = Modifier.height(
                        if (isLandscape) dimensionResource(
                            id = R.dimen.spacing_xs
                        ) else dimensionResource(id = R.dimen.corner_sm)
                    )
                )

                val itemPadding = if (isLandscape) {
                    Modifier.padding(
                        horizontal = dimensionResource(id = R.dimen.corner_sm),
                        vertical = dimensionResource(id = R.dimen.dimen_0)
                    )
                } else {
                    Modifier.padding(
                        horizontal = dimensionResource(id = R.dimen.corner_sm),
                        vertical = dimensionResource(id = R.dimen.spacing_xxs)
                    )
                }

                NavigationDrawerItem(
                    label = {
                        Text(
                            stringResource(id = R.string.title_satmeasure_pro),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.Default.WorkspacePremium, contentDescription = null) },
                    selected = currentRoute == SatMesRoutes.PAYWALL,
                    onClick = { onMenuSelect(SatMesRoutes.PAYWALL) },
                    colors = itemColors,
                    modifier = itemPadding
                )

                NavigationDrawerItem(
                    label = {
                        Text(
                            stringResource(id = R.string.menu_saved_areas),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.AutoMirrored.Filled.List, contentDescription = null) },
                    selected = currentRoute == SatMesRoutes.HISTORY,
                    onClick = { onMenuSelect(SatMesRoutes.HISTORY) }, // Smooth navigation applied
                    colors = itemColors,
                    modifier = itemPadding
                )

                NavigationDrawerItem(
                    label = {
                        Text(
                            stringResource(id = R.string.menu_tutorial),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.Default.PlayArrow, contentDescription = null) },
                    selected = currentRoute == SatMesRoutes.TUTORIAL,
                    onClick = { onMenuSelect(SatMesRoutes.TUTORIAL) }, // Smooth navigation applied
                    colors = itemColors,
                    modifier = itemPadding
                )

                NavigationDrawerItem(
                    label = {
                        Text(
                            stringResource(id = R.string.menu_about_us),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.Default.Info, contentDescription = null) },
                    selected = currentRoute == SatMesRoutes.ABOUT_US,
                    onClick = { onMenuSelect(SatMesRoutes.ABOUT_US) }, // Smooth navigation applied
                    colors = itemColors,
                    modifier = itemPadding
                )

                val shareMessage =
                    stringResource(id = R.string.share_message, "https://satmeasure.pixxelight.com")
                NavigationDrawerItem(
                    label = {
                        Text(
                            stringResource(id = R.string.menu_share),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.Default.Share, contentDescription = null) },
                    selected = false,
                    onClick = {
                        val sendIntent: Intent = Intent().apply {
                            action = Intent.ACTION_SEND
                            putExtra(Intent.EXTRA_TEXT, shareMessage)
                            type = "text/plain"
                        }
                        val shareIntent = Intent.createChooser(sendIntent, null)
                        context.startActivity(shareIntent)
                    },
                    colors = itemColors,
                    modifier = itemPadding
                )
            }

            HorizontalDivider()
            Spacer(
                modifier = Modifier.height(
                    if (isLandscape) dimensionResource(
                        id = R.dimen.spacing_xs
                    ) else dimensionResource(id = R.dimen.corner_sm)
                )
            )

            NavigationDrawerItem(
                label = {
                    Text(
                        stringResource(id = R.string.title_settings),
                        modifier = Modifier.padding(start = dimensionResource(id = R.dimen.text_sm))
                    )
                },
                icon = { Icon(Icons.Default.Settings, contentDescription = null) },
                selected = currentRoute == SatMesRoutes.SETTINGS,
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                    onMenuSelect(SatMesRoutes.SETTINGS)
                }, // Smooth navigation applied
                colors = itemColors,
                modifier = Modifier.padding(
                    start = dimensionResource(id = R.dimen.corner_sm),
                    end = dimensionResource(id = R.dimen.corner_sm),
                    bottom = if (isLandscape) dimensionResource(
                        id = R.dimen.spacing_xs
                    ) else dimensionResource(id = R.dimen.text_lg),
                    top = if (isLandscape) dimensionResource(
                        id = R.dimen.dimen_0
                    ) else dimensionResource(id = R.dimen.spacing_xs)
                )
            )
        }
    }
}

/**
 * WARP-inspired living text-mask header for Premium members.
 * Renders flowing satellite-terrain contour ribbons, topographic bands, and an orbital light sweep
 * masked strictly inside the bold letterforms via [BlendMode.SrcIn].
 */
@Composable
private fun PremiumWarpTitle(
    text: String,
    animate: Boolean,
    modifier: Modifier = Modifier
) {
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    // Pause infinite animations when sidebar drawer is closed to save battery
    val phase: Float = if (animate) {
        val transition = rememberInfiniteTransition(label = "premium_warp_text")
        val p by transition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3800, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "warp_phase"
        )
        p
    } else {
        0.15f
    }

    // Quiet-luxury brushed champagne gold & warm bronze palette with strong metallic shadow-to-sheen
    // contrast so the flowing liquid-metal ribbons and glint inside the letters are clearly visible.
    val shadowBronze = if (isDark) Color(0xFF5C4628) else Color(0xFF3A2914)
    val antiqueGold = if (isDark) Color(0xFFA88650) else Color(0xFF7B5B2B)
    val champagne = if (isDark) Color(0xFFE3C998) else Color(0xFFC8A464)
    val specularPearl = if (isDark) Color(0xFFFFFBF0) else Color(0xFFFFF2CE)

    val ribbonPath1 = remember { Path() }
    val ribbonPath2 = remember { Path() }
    val glintPath = remember { Path() }

    Text(
        text = text,
        style = MaterialTheme.typography.headlineSmall.copy(
            fontSize = 25.sp,
            fontWeight = FontWeight.Black,
            letterSpacing = 1.8.sp
        ),
        color = Color.White,
        maxLines = 1,
        modifier = modifier
            .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
            .drawWithContent {
                // 1. Draw crisp bold letterforms into offscreen alpha mask
                drawContent()

                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val angle = phase * 2f * PI.toFloat()

                // 2. Flowing high-contrast brushed metallic gold base gradient
                val shiftX = phase * w * 2f
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            shadowBronze,
                            antiqueGold,
                            champagne,
                            specularPearl,
                            antiqueGold,
                            shadowBronze,
                            champagne,
                            shadowBronze
                        ),
                        start = Offset(shiftX - w * 2f, 0f),
                        end = Offset(shiftX + w * 0.45f, h * 1.1f)
                    ),
                    blendMode = BlendMode.SrcAtop
                )

                // 3. Sweeping dark-bronze curved contour ribbon #1 (creates clear WARP-style liquid depth)
                ribbonPath1.reset()
                val drift1 = (phase * w * 1.6f) % (w * 1.6f) - w * 0.35f
                val waveY1 = h * (0.36f + 0.18f * sin(angle))
                ribbonPath1.moveTo(-w * 0.2f, waveY1)
                ribbonPath1.cubicTo(
                    drift1, h * (0.04f + 0.24f * cos(angle)),
                    drift1 + w * 0.42f, h * (0.96f - 0.24f * sin(angle)),
                    w * 1.25f, h * (0.34f + 0.18f * cos(angle))
                )
                drawPath(
                    path = ribbonPath1,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            shadowBronze.copy(alpha = 0.82f),
                            antiqueGold.copy(alpha = 0.88f),
                            shadowBronze.copy(alpha = 0.82f)
                        )
                    ),
                    style = Stroke(width = h * 0.36f, cap = StrokeCap.Round),
                    blendMode = BlendMode.SrcAtop
                )

                // 4. Sweeping luminous champagne ribbon #2 gliding in counter-phase
                ribbonPath2.reset()
                val drift2 = ((1f - phase) * w * 1.55f) - w * 0.25f
                val waveY2 = h * (0.72f + 0.18f * cos(angle))
                ribbonPath2.moveTo(-w * 0.15f, waveY2)
                ribbonPath2.cubicTo(
                    drift2, h * (0.94f - 0.28f * sin(angle)),
                    drift2 + w * 0.38f, h * (0.06f + 0.24f * cos(angle)),
                    w * 1.2f, h * (0.68f - 0.18f * sin(angle))
                )
                drawPath(
                    path = ribbonPath2,
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            champagne.copy(alpha = 0.85f),
                            specularPearl.copy(alpha = 0.92f),
                            champagne.copy(alpha = 0.85f)
                        )
                    ),
                    style = Stroke(width = h * 0.24f, cap = StrokeCap.Round),
                    blendMode = BlendMode.SrcAtop
                )

                // 5. Crisp pearl-gold silk highlight thread
                glintPath.reset()
                val glintY = h * (0.48f + 0.22f * sin(angle + 1.2f))
                glintPath.moveTo(-w * 0.1f, glintY)
                glintPath.cubicTo(
                    w * 0.32f, h * (0.14f + 0.26f * cos(angle)),
                    w * 0.68f, h * (0.86f - 0.26f * sin(angle)),
                    w * 1.15f, h * (0.46f + 0.20f * cos(angle))
                )
                drawPath(
                    path = glintPath,
                    color = specularPearl.copy(alpha = 0.72f),
                    style = Stroke(width = h * 0.08f, cap = StrokeCap.Round),
                    blendMode = BlendMode.SrcAtop
                )

                // 6. Sharp diagonal polished-metal specular glint sweeping cleanly across letters
                val sweepCenter = (phase * 1.85f - 0.42f) * w
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color.Transparent,
                            specularPearl.copy(alpha = if (isDark) 0.88f else 0.78f),
                            Color.Transparent
                        ),
                        start = Offset(sweepCenter - h * 0.55f, 0f),
                        end = Offset(sweepCenter + h * 0.55f, h)
                    ),
                    blendMode = BlendMode.SrcAtop
                )
            }
    )
}
