package com.pixxelight.satmeasure.ui.components.sheets

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.material.icons.filled.ErrorOutline
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material.icons.outlined.Cloud
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.ButtonDefaults.outlinedButtonColors
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.domain.model.EntitlementState
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.navigation.SatMesRoutes
import com.pixxelight.satmeasure.utils.HapticHelper

@Composable
fun AppSidebar(
    currentRoute: String,
    authViewModel: AuthViewModel,
    entitlementState: EntitlementState = EntitlementState(),
    onMenuSelect: (String) -> Unit
) {
    val isPremium = entitlementState.isPro
    val context = LocalContext.current
    val authState by authViewModel.uiState.collectAsState()

    LaunchedEffect(authState.error) {
        authState.error?.let {
            GlobalToastManager.showToast(
                message = it,
                icon = Icons.Default.ErrorOutline,
                durationMillis = 3800L
            )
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
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = titlePadding.clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onMenuSelect(SatMesRoutes.PAYWALL)
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = "Premium",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                } else {
                    val isDarkSidebar = MaterialTheme.colorScheme.surface.luminance() < 0.5f
                    Image(
                        painter = painterResource(
                            id = if (isDarkSidebar) {
                                R.drawable.pinplot_wordmark_dark
                            } else {
                                R.drawable.pinplot_wordmark_light
                            }
                        ),
                        contentDescription = stringResource(id = R.string.app_name),
                        contentScale = ContentScale.FillHeight,
                        modifier = titlePadding.height(26.dp)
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

                // Minimal Free Credits strip (Cloud slots & Monthly PDFs used + 1 small info button)
                if (!isPremium) {
                    val cloudUsed = entitlementState.savedPlotsCount.coerceAtLeast(0)
                    val cloudLimit = entitlementState.freeCloudSaveLimit
                    val isCloudLimitReached = cloudUsed >= cloudLimit

                    val pdfUsed = entitlementState.monthlyPdfCount.coerceAtLeast(0)
                    val pdfLimit = entitlementState.freeMonthlyPdfLimit
                    val isPdfLimitReached = pdfUsed >= pdfLimit

                    var showCreditsInfo by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = dimensionResource(id = R.dimen.text_lg),
                                end = dimensionResource(id = R.dimen.text_lg),
                                bottom = if (isLandscape) 8.dp else 12.dp
                            )
                    ) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    showCreditsInfo = true
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(36.dp)
                                    .padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.Cloud,
                                        contentDescription = null,
                                        tint = if (isCloudLimitReached) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${stringResource(id = R.string.label_credit_cloud)} $cloudUsed/$cloudLimit",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isCloudLimitReached) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                VerticalDivider(
                                    modifier = Modifier.height(16.dp),
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
                                )

                                Row(
                                    modifier = Modifier.weight(1f),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.PictureAsPdf,
                                        contentDescription = null,
                                        tint = if (isPdfLimitReached) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = "${stringResource(id = R.string.label_credit_pdf)} $pdfUsed/$pdfLimit",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = if (isPdfLimitReached) MaterialTheme.colorScheme.error
                                        else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Icon(
                                    imageVector = Icons.Outlined.Info,
                                    contentDescription = stringResource(id = R.string.title_free_plan_credits),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .padding(start = 4.dp)
                                        .size(15.dp)
                                )
                            }
                        }

                        DropdownMenu(
                            expanded = showCreditsInfo,
                            onDismissRequest = { showCreditsInfo = false },
                            offset = DpOffset(x = 0.dp, y = 6.dp),
                            shape = RoundedCornerShape(16.dp),
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Column(
                                modifier = Modifier
                                    .width(232.dp)
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.spacedBy(7.dp)
                            ) {
                                Text(
                                    text = stringResource(id = R.string.title_free_plan_credits),
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )

                                val items = listOf(
                                    R.string.free_info_cloud,
                                    R.string.free_info_pdf,
                                    R.string.free_info_ads
                                )
                                items.forEach { infoRes ->
                                    Text(
                                        text = "• ${stringResource(id = infoRes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                )

                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                            showCreditsInfo = false
                                            onMenuSelect(SatMesRoutes.PAYWALL)
                                        }
                                        .padding(vertical = 2.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(15.dp)
                                        )
                                        Text(
                                            text = stringResource(id = R.string.action_upgrade_to_premium),
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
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
                            stringResource(id = R.string.menu_invite_and_earn),
                            modifier = Modifier.padding(
                                start = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    },
                    icon = { Icon(Icons.Default.CardGiftcard, contentDescription = null) },
                    selected = currentRoute == SatMesRoutes.REFERRAL,
                    onClick = { onMenuSelect(SatMesRoutes.REFERRAL) },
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
                    stringResource(id = R.string.share_message, "https://pinplot.pixxelight.com/open")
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
