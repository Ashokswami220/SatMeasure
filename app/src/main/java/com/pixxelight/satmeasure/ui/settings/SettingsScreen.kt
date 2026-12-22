package com.pixxelight.satmeasure.ui.settings

import android.content.Intent
import android.content.res.Configuration
import android.net.Uri
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ErrorOutline
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.BrightnessAuto
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.DarkMode
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.LightMode
import androidx.compose.material.icons.outlined.PersonRemove
import androidx.compose.material.icons.outlined.PrivacyTip
import androidx.compose.material.icons.outlined.SupportAgent
import androidx.compose.material.icons.outlined.Vibration
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.LocalOnChangeLanguage
import com.pixxelight.satmeasure.LocalOnChangeTheme
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.settings.AppLanguages
import com.pixxelight.satmeasure.data.settings.DebugPlanOverride
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.domain.model.DeletionRequestType
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.dialogs.DeleteAccountWarningDialog
import com.pixxelight.satmeasure.ui.components.dialogs.DeleteDataWarningDialog
import com.pixxelight.satmeasure.ui.settings.components.BusinessProfileSettingsCard
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.PendingDeepOpenBus
import com.pixxelight.satmeasure.utils.SettingsSheetTarget
import com.pixxelight.satmeasure.utils.findActivity

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onOpenPaywall: () -> Unit = {},
    onOpenBusinessBranding: () -> Unit = {},
    onOpenDebugTools: () -> Unit = {},
    authViewModel: AuthViewModel,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by settingsViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()
    val onChangeLanguage = LocalOnChangeLanguage.current
    val onChangeTheme = LocalOnChangeTheme.current

    val isSystemDark = isSystemInDarkTheme()
    val isDarkTheme = when (uiState.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemDark
    }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
    val currentLocaleTag = configuration.locales.let {
        if (!it.isEmpty) it[0]?.language.orEmpty() else "en"
    }
    val selectedLanguage = remember(currentLocaleTag) {
        AppLanguages.findByTag(currentLocaleTag)
    }

    var showDeleteDataDialog by remember { mutableStateOf(false) }
    var showDeleteAccountDialog by remember { mutableStateOf(false) }
    var showLanguageSheet by remember { mutableStateOf(false) }
    var showThemeSheet by remember { mutableStateOf(false) }

    // Deep-open Language or Theme bottom sheet when launched from Upper Toast
    val pendingSheet by PendingDeepOpenBus.settingsSheet.collectAsState()
    LaunchedEffect(pendingSheet) {
        when (PendingDeepOpenBus.consumeSettingsSheet()) {
            SettingsSheetTarget.LANGUAGE -> showLanguageSheet = true
            SettingsSheetTarget.THEME -> showThemeSheet = true
            null -> Unit
        }
    }

    val msgNoUserSignedIn = stringResource(id = R.string.error_no_user_signed_in)
    val msgDeletionRequested = stringResource(id = R.string.msg_deletion_request_submitted)
    val msgDeletionCancelled = stringResource(id = R.string.msg_deletion_request_cancelled)
    val msgDeletionFailed = stringResource(id = R.string.error_deletion_request_failed)

    val activeThemeLabel = when (uiState.themeMode) {
        ThemeMode.DARK -> stringResource(id = R.string.theme_dark)
        ThemeMode.LIGHT -> stringResource(id = R.string.theme_light)
        ThemeMode.SYSTEM -> stringResource(id = R.string.theme_system)
    }
    val activeThemeIcon = when (uiState.themeMode) {
        ThemeMode.DARK -> Icons.Outlined.DarkMode
        ThemeMode.LIGHT -> Icons.Outlined.LightMode
        ThemeMode.SYSTEM -> Icons.Outlined.BrightnessAuto
    }

    fun openExternalUri(uriString: String) {
        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(uriString)))
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            if (!isLandscape) {
                TopAppBar(
                    title = {
                        Text(
                            text = stringResource(id = R.string.title_settings),
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background
                    ),
                    navigationIcon = {
                        IconButton(onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onBackClick()
                        }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.ArrowBackIos,
                                contentDescription = stringResource(id = R.string.cd_back)
                            )
                        }
                    }
                )
            }
        }
    ) { paddingValues ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = if (isLandscape) Modifier.fillMaxWidth(0.55f) else Modifier.fillMaxWidth()
                ) {
                    Spacer(modifier = Modifier.height(6.dp))

                    // 1. Hero Card: PDF Business Branding
                    BusinessProfileSettingsCard(
                        isDarkTheme = isDarkTheme,
                        isPro = uiState.entitlement.isPro,
                        businessProfile = uiState.businessProfile,
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            if (!uiState.entitlement.isPro) {
                                onOpenPaywall()
                            } else if (authState.currentUser == null) {
                                GlobalToastManager.showToast(
                                    message = msgNoUserSignedIn,
                                    icon = Icons.Default.ErrorOutline
                                )
                            } else {
                                onOpenBusinessBranding()
                            }
                        }
                    )

                    // 2. PREFERENCES (compact flat grouped list — no nested cards!)
                    SettingsSectionHeader(text = stringResource(id = R.string.section_preferences))
                    SettingsGroupedSection {
                        SettingsActionRow(
                            icon = Icons.Outlined.Language,
                            title = stringResource(id = R.string.title_app_language),
                            trailingValue = selectedLanguage.nativeName,
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                showLanguageSheet = true
                            }
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = activeThemeIcon,
                            title = stringResource(id = R.string.theme_mode),
                            trailingValue = activeThemeLabel,
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                showThemeSheet = true
                            }
                        )
                        SettingsRowDivider()
                        SettingsSwitchRow(
                            icon = Icons.Outlined.Vibration,
                            title = stringResource(id = R.string.haptic_feedback),
                            checked = uiState.hapticsEnabled,
                            onCheckedChange = { enabled ->
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                settingsViewModel.setHaptics(enabled)
                            }
                        )
                    }

                    // 3. SUPPORT & LEGAL (Support, Feedback, Privacy Policy, Terms & Conditions — live via Web Admin)
                    SettingsSectionHeader(text = stringResource(id = R.string.section_support_legal))
                    SettingsGroupedSection {
                        SettingsActionRow(
                            icon = Icons.Outlined.SupportAgent,
                            title = stringResource(id = R.string.title_support),
                            onClick = {
                                openExternalUri("mailto:${uiState.legalConfig.supportEmail}?subject=SatMeasure%20Support")
                            }
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Feedback,
                            title = stringResource(id = R.string.send_feedback),
                            onClick = {
                                openExternalUri("mailto:${uiState.legalConfig.supportEmail}?subject=SatMeasure%20Feedback")
                            }
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.PrivacyTip,
                            title = stringResource(id = R.string.title_privacy_policy),
                            onClick = { openExternalUri(uiState.legalConfig.privacyPolicyUrl) }
                        )
                        SettingsRowDivider()
                        SettingsActionRow(
                            icon = Icons.Outlined.Description,
                            title = stringResource(id = R.string.title_terms_conditions),
                            onClick = { openExternalUri(uiState.legalConfig.termsUrl) }
                        )
                    }

                    // 4. ACCOUNT (Delete Data, Delete Account, optional EEA Ad Privacy)
                    SettingsSectionHeader(text = stringResource(id = R.string.account).uppercase())
                    SettingsGroupedSection {
                        SettingsDangerRow(
                            icon = Icons.Outlined.Delete,
                            title = if (uiState.pendingDataRequest != null) {
                                stringResource(id = R.string.title_data_deletion_requested)
                            } else {
                                stringResource(id = R.string.title_delete_my_data)
                            },
                            subtitle = if (uiState.pendingDataRequest != null) {
                                stringResource(id = R.string.desc_deletion_in_7_working_days)
                            } else {
                                stringResource(id = R.string.desc_delete_my_data)
                            },
                            hasPendingRequest = uiState.pendingDataRequest != null,
                            isBusy = uiState.isSubmittingRequest,
                            onClick = {
                                if (authState.currentUser == null) {
                                    GlobalToastManager.showToast(
                                        message = msgNoUserSignedIn,
                                        icon = Icons.Default.ErrorOutline
                                    )
                                } else {
                                    showDeleteDataDialog = true
                                }
                            },
                            onCancelRequest = {
                                settingsViewModel.cancelDeletionRequest(DeletionRequestType.DATA) { ok, err ->
                                    GlobalToastManager.showToast(
                                        message = if (ok) msgDeletionCancelled else (err ?: msgDeletionFailed),
                                        icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                                    )
                                }
                            }
                        )
                        SettingsRowDivider()
                        SettingsDangerRow(
                            icon = Icons.Outlined.PersonRemove,
                            title = if (uiState.pendingAccountRequest != null) {
                                stringResource(id = R.string.title_account_deletion_requested)
                            } else {
                                stringResource(id = R.string.title_delete_my_account)
                            },
                            subtitle = if (uiState.pendingAccountRequest != null) {
                                stringResource(id = R.string.desc_deletion_in_7_working_days)
                            } else {
                                stringResource(id = R.string.desc_delete_my_account)
                            },
                            hasPendingRequest = uiState.pendingAccountRequest != null,
                            isBusy = uiState.isSubmittingRequest,
                            onClick = {
                                if (authState.currentUser == null) {
                                    GlobalToastManager.showToast(
                                        message = msgNoUserSignedIn,
                                        icon = Icons.Default.ErrorOutline
                                    )
                                } else {
                                    showDeleteAccountDialog = true
                                }
                            },
                            onCancelRequest = {
                                settingsViewModel.cancelDeletionRequest(DeletionRequestType.ACCOUNT) { ok, err ->
                                    GlobalToastManager.showToast(
                                        message = if (ok) msgDeletionCancelled else (err ?: msgDeletionFailed),
                                        icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline
                                    )
                                }
                            }
                        )
                        if (uiState.isPrivacyOptionsRequired) {
                            SettingsRowDivider()
                            SettingsActionRow(
                                icon = Icons.Outlined.PrivacyTip,
                                title = stringResource(id = R.string.title_ad_privacy_options),
                                onClick = {
                                    context.findActivity()?.let { act ->
                                        settingsViewModel.showPrivacyOptionsForm(act)
                                    }
                                }
                            )
                        }
                    }

                    // 5. Debug-only Plan Tester row
                    if (BuildConfig.DEBUG) {
                        val overrideLabel = when (uiState.debugPlanOverride) {
                            DebugPlanOverride.NONE -> "Real"
                            DebugPlanOverride.FREE -> "Free"
                            DebugPlanOverride.MONTHLY -> "Monthly"
                            DebugPlanOverride.YEARLY -> "Yearly"
                            DebugPlanOverride.YEARLY_EXPIRING -> "Yearly (4d)"
                            DebugPlanOverride.LIFETIME -> "Lifetime"
                        }
                        SettingsSectionHeader(text = "DEVELOPER")
                        SettingsGroupedSection {
                            SettingsActionRow(
                                icon = Icons.Outlined.BugReport,
                                title = "Debug: Plan Tester",
                                trailingValue = overrideLabel,
                                onClick = {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    onOpenDebugTools()
                                }
                            )
                        }
                    }

                    Spacer(
                        modifier = Modifier
                            .navigationBarsPadding()
                            .height(24.dp)
                    )
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .padding(
                            horizontal = dimensionResource(id = R.dimen.spacing_xs),
                            vertical = dimensionResource(id = R.dimen.corner_sm)
                        )
                        .align(Alignment.TopStart),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onBackClick()
                    }) {
                        Icon(
                            Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = stringResource(id = R.string.cd_back)
                        )
                    }
                    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.corner_sm)))
                    Text(
                        text = stringResource(id = R.string.title_settings),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
            }
        }
    }

    if (showLanguageSheet) {
        LanguagePickerBottomSheet(
            selectedTag = selectedLanguage.tag,
            isDarkTheme = isDarkTheme,
            onDismiss = { showLanguageSheet = false },
            onSelect = { tag ->
                showLanguageSheet = false
                if (tag != selectedLanguage.tag) {
                    onChangeLanguage(tag)
                }
            }
        )
    }

    if (showThemeSheet) {
        ThemeModeBottomSheet(
            selectedMode = uiState.themeMode,
            isDarkTheme = isDarkTheme,
            onDismiss = { showThemeSheet = false },
            onSelect = { mode ->
                showThemeSheet = false
                if (mode != uiState.themeMode) {
                    onChangeTheme(mode)
                }
            }
        )
    }

    if (showDeleteDataDialog) {
        DeleteDataWarningDialog(
            onDismiss = { showDeleteDataDialog = false },
            onConfirm = {
                showDeleteDataDialog = false
                settingsViewModel.submitDeletionRequest(DeletionRequestType.DATA) { ok, err ->
                    GlobalToastManager.showToast(
                        message = if (ok) msgDeletionRequested else (err ?: msgDeletionFailed),
                        icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        durationMillis = 3800L
                    )
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountWarningDialog(
            onDismiss = { showDeleteAccountDialog = false },
            onConfirm = {
                showDeleteAccountDialog = false
                settingsViewModel.submitDeletionRequest(DeletionRequestType.ACCOUNT) { ok, err ->
                    GlobalToastManager.showToast(
                        message = if (ok) msgDeletionRequested else (err ?: msgDeletionFailed),
                        icon = if (ok) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        durationMillis = 3800L
                    )
                }
            }
        )
    }
}

@Composable
private fun SettingsSectionHeader(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.SemiBold,
        letterSpacing = 0.8.sp,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(start = 24.dp, end = 24.dp, top = 18.dp, bottom = 7.dp)
    )
}

@Composable
private fun SettingsGroupedSection(
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

@Composable
private fun SettingsRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 52.dp, end = 16.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    )
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    title: String,
    trailingValue: String? = null,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(15.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            if (!trailingValue.isNullOrBlank()) {
                Text(
                    text = trailingValue,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(19.dp)
            )
        }
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(21.dp)
            )
            Spacer(modifier = Modifier.width(15.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.scale(0.84f)
        )
    }
}

@Composable
private fun SettingsDangerRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    hasPendingRequest: Boolean,
    isBusy: Boolean,
    onClick: () -> Unit,
    onCancelRequest: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = !hasPendingRequest && !isBusy, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.error.copy(alpha = 0.85f),
            modifier = Modifier.size(21.dp)
        )
        Spacer(modifier = Modifier.width(15.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.error,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (hasPendingRequest) {
            TextButton(
                onClick = onCancelRequest,
                enabled = !isBusy
            ) {
                Text(stringResource(id = R.string.action_cancel))
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LanguagePickerBottomSheet(
    selectedTag: String,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit
) {
    val context = LocalContext.current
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
        onDismissRequest = onDismiss,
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
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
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
                        onDismiss()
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
                    val isSelected = option.tag == selectedTag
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
                                onSelect(option.tag)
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ThemeModeBottomSheet(
    selectedMode: ThemeMode,
    isDarkTheme: Boolean,
    onDismiss: () -> Unit,
    onSelect: (ThemeMode) -> Unit
) {
    val context = LocalContext.current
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
        onDismissRequest = onDismiss,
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
                        .background(MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f))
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
                        onDismiss()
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
                Triple(ThemeMode.LIGHT, stringResource(id = R.string.theme_light), Icons.Outlined.LightMode),
                Triple(ThemeMode.DARK, stringResource(id = R.string.theme_dark), Icons.Outlined.DarkMode),
                Triple(ThemeMode.SYSTEM, stringResource(id = R.string.theme_system), Icons.Outlined.BrightnessAuto)
            )

            themeOptions.forEach { (mode, label, modeIcon) ->
                val isSelected = selectedMode == mode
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
                            onSelect(mode)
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
