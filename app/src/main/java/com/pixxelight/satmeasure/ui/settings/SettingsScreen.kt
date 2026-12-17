package com.pixxelight.satmeasure.ui.settings

import android.app.Activity
import android.content.res.Configuration
import android.widget.Toast
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.BuildConfig
import com.pixxelight.satmeasure.LocalOnChangeTheme
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.utils.findActivity
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.domain.model.DeletionRequestType
import com.pixxelight.satmeasure.ui.auth.AuthViewModel
import com.pixxelight.satmeasure.ui.components.dialogs.DeleteAccountWarningDialog
import com.pixxelight.satmeasure.ui.components.dialogs.DeleteDataWarningDialog
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.ui.settings.components.AccountCard
import com.pixxelight.satmeasure.ui.settings.components.AppLanguageCard
import com.pixxelight.satmeasure.ui.settings.components.AppearanceCard
import com.pixxelight.satmeasure.ui.settings.components.BusinessProfileBottomSheet
import com.pixxelight.satmeasure.ui.settings.components.BusinessProfileSettingsCard
import com.pixxelight.satmeasure.ui.settings.components.DebugProPreviewCard
import com.pixxelight.satmeasure.ui.settings.components.HapticFeedbackCard
import com.pixxelight.satmeasure.ui.settings.components.RemoveAdsCard
import com.pixxelight.satmeasure.utils.HapticHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    onBackClick: () -> Unit,
    onOpenPaywall: () -> Unit = {},
    onOpenDebugTools: () -> Unit = {},
    authViewModel: AuthViewModel,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by settingsViewModel.uiState.collectAsState()
    val authState by authViewModel.uiState.collectAsState()

    val isSystemDark = isSystemInDarkTheme()
    val isDarkTheme = when (uiState.themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemDark
    }

    val (showDeleteDataDialog, setShowDeleteDataDialog) = remember { mutableStateOf(false) }
    val (showDeleteAccountDialog, setShowDeleteAccountDialog) = remember { mutableStateOf(false) }
    val (showBusinessProfileDialog, setShowBusinessProfileDialog) = remember { mutableStateOf(false) }
    val (showNoInternetDialog, setShowNoInternetDialog) = remember { mutableStateOf(false) }

    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val msgNoUserSignedIn = stringResource(id = R.string.error_no_user_signed_in)
    val msgDeletionRequested = stringResource(id = R.string.msg_deletion_request_submitted)
    val msgDeletionCancelled = stringResource(id = R.string.msg_deletion_request_cancelled)
    val msgDeletionFailed = stringResource(id = R.string.error_deletion_request_failed)
    val msgBusinessProfileSaved = stringResource(id = R.string.msg_business_profile_saved)

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
                .padding(paddingValues)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Column(
                    modifier = if (isLandscape) Modifier.fillMaxWidth(0.5f) else Modifier.fillMaxWidth()
                ) {
                    Spacer(
                        modifier = Modifier.height(dimensionResource(id = R.dimen.spacing_sm_minus))
                    )

                    AppLanguageCard(
                        isDarkTheme = isDarkTheme,
                        modifier = Modifier.padding(
                            vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
                        )
                    )

                    HapticFeedbackCard(
                        isDarkTheme = isDarkTheme,
                        hapticsEnabled = uiState.hapticsEnabled,
                        onHapticsChange = settingsViewModel::setHaptics,
                        modifier = Modifier.padding(
                            vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
                        )
                    )

                    if (!uiState.entitlement.isPro) {
                        RemoveAdsCard(
                            isDarkTheme = isDarkTheme,
                            isPro = false,
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                onOpenPaywall()
                            },
                            modifier = Modifier.padding(
                                vertical = dimensionResource(id = R.dimen.text_sm)
                            )
                        )
                    }

                    BusinessProfileSettingsCard(
                        isDarkTheme = isDarkTheme,
                        isPro = uiState.entitlement.isPro,
                        businessProfile = uiState.businessProfile,
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            if (!uiState.entitlement.isPro) {
                                onOpenPaywall()
                            } else if (authState.currentUser == null) {
                                Toast.makeText(context, msgNoUserSignedIn, Toast.LENGTH_SHORT).show()
                            } else {
                                setShowBusinessProfileDialog(true)
                            }
                        },
                        modifier = Modifier.padding(
                            vertical = dimensionResource(id = R.dimen.text_sm)
                        )
                    )

                    if (BuildConfig.DEBUG) {
                        DebugProPreviewCard(
                            entitlement = uiState.entitlement,
                            activeOverride = uiState.debugPlanOverride,
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                onOpenDebugTools()
                            },
                            modifier = Modifier.padding(
                                vertical = dimensionResource(id = R.dimen.spacing_xs)
                            )
                        )
                    }

                    val onChangeTheme = LocalOnChangeTheme.current
                    AppearanceCard(
                        dynamicColor = uiState.dynamicColor,
                        themeMode = uiState.themeMode,
                        isDarkTheme = isDarkTheme,
                        onDynamicColorChange = settingsViewModel::setDynamicColor,
                        onThemeModeChange = onChangeTheme,
                        modifier = Modifier.padding(
                            vertical = dimensionResource(id = R.dimen.spacing_sm_minus)
                        )
                    )

                    AccountCard(
                        hasPendingDataRequest = uiState.pendingDataRequest != null,
                        hasPendingAccountRequest = uiState.pendingAccountRequest != null,
                        isBusy = uiState.isSubmittingRequest,
                        showAdPrivacyOptions = uiState.isPrivacyOptionsRequired,
                        onAdPrivacyOptionsClick = {
                            context.findActivity()?.let { act ->
                                settingsViewModel.showPrivacyOptionsForm(act)
                            }
                        },
                        onDeleteDataClick = {
                            if (authState.currentUser == null) {
                                Toast.makeText(context, msgNoUserSignedIn, Toast.LENGTH_SHORT).show()
                            } else {
                                setShowDeleteDataDialog(true)
                            }
                        },
                        onCancelDataRequestClick = {
                            settingsViewModel.cancelDeletionRequest(DeletionRequestType.DATA) { ok, err ->
                                Toast.makeText(
                                    context,
                                    if (ok) msgDeletionCancelled else (err ?: msgDeletionFailed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        onDeleteAccountClick = {
                            if (authState.currentUser == null) {
                                Toast.makeText(context, msgNoUserSignedIn, Toast.LENGTH_SHORT).show()
                            } else {
                                setShowDeleteAccountDialog(true)
                            }
                        },
                        onCancelAccountRequestClick = {
                            settingsViewModel.cancelDeletionRequest(DeletionRequestType.ACCOUNT) { ok, err ->
                                Toast.makeText(
                                    context,
                                    if (ok) msgDeletionCancelled else (err ?: msgDeletionFailed),
                                    Toast.LENGTH_SHORT
                                ).show()
                            }
                        },
                        modifier = Modifier.padding(
                            vertical = dimensionResource(id = R.dimen.spacing_xs)
                        )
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

    if (showBusinessProfileDialog) {
        BusinessProfileBottomSheet(
            initialProfile = uiState.businessProfile,
            isSaving = uiState.isSubmittingRequest,
            onDismiss = { setShowBusinessProfileDialog(false) },
            onSave = { updated ->
                settingsViewModel.saveBusinessProfile(
                    profile = updated,
                    onOffline = { setShowNoInternetDialog(true) },
                    onResult = { ok, err ->
                        if (ok) {
                            setShowBusinessProfileDialog(false)
                            Toast.makeText(context, msgBusinessProfileSaved, Toast.LENGTH_SHORT).show()
                        } else {
                            Toast.makeText(
                                context,
                                err ?: msgDeletionFailed,
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        )
    }

    if (showNoInternetDialog) {
        NoInternetDialog(
            message = stringResource(id = R.string.dialog_text_no_internet_save_branding),
            onDismiss = { setShowNoInternetDialog(false) }
        )
    }

    if (showDeleteDataDialog) {
        DeleteDataWarningDialog(
            onDismiss = { setShowDeleteDataDialog(false) },
            onConfirm = {
                setShowDeleteDataDialog(false)
                settingsViewModel.submitDeletionRequest(DeletionRequestType.DATA) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) msgDeletionRequested else (err ?: msgDeletionFailed),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }

    if (showDeleteAccountDialog) {
        DeleteAccountWarningDialog(
            onDismiss = { setShowDeleteAccountDialog(false) },
            onConfirm = {
                setShowDeleteAccountDialog(false)
                settingsViewModel.submitDeletionRequest(DeletionRequestType.ACCOUNT) { ok, err ->
                    Toast.makeText(
                        context,
                        if (ok) msgDeletionRequested else (err ?: msgDeletionFailed),
                        Toast.LENGTH_LONG
                    ).show()
                }
            }
        )
    }
}
