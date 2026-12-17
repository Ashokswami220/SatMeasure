package com.pixxelight.satmeasure

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.core.os.LocaleListCompat
import androidx.lifecycle.lifecycleScope
import com.pixxelight.satmeasure.data.ads.ConsentManager
import com.pixxelight.satmeasure.data.ads.RewardedAdRepository
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.ui.navigation.SatMesNavApp
import com.pixxelight.satmeasure.ui.theme.SatMeasureTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Triggers a smooth animated in-place app language switch without Activity recreation or black flash. */
val LocalOnChangeLanguage = staticCompositionLocalOf<(String) -> Unit> { {} }

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var authRepository: AuthRepository

    @Inject
    lateinit var consentManager: ConsentManager

    @Inject
    lateinit var rewardedAdRepository: RewardedAdRepository

    @Inject
    lateinit var billingRepository: BillingRepository

    private val deepLinkParams = MutableStateFlow<Pair<String?, String?>>(null to null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleDeepLink(intent)

        // Gather UMP consent (EEA/UK GDPR) and initialize/preload AdMob rewarded ads once allowed.
        consentManager.gatherConsent(this) { canRequestAds ->
            if (canRequestAds) {
                rewardedAdRepository.initializeAndPreload()
            }
        }
        if (consentManager.canRequestAds) {
            rewardedAdRepository.initializeAndPreload()
        }

        setContent {
            val themeMode by settingsRepository.themeModeFlow.collectAsState(
                initial = ThemeMode.SYSTEM
            )
            val dynamicColor by settingsRepository.dynamicColorFlow.collectAsState(initial = false)

            val isSystemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemDark
            }

            val (sharedPlotId, sharedOwnerId) = deepLinkParams.collectAsState().value
            val coroutineScope = rememberCoroutineScope()
            val languageCurtainAlpha = remember { Animatable(0f) }

            val handleLanguageChange: (String) -> Unit = remember {
                { langTag ->
                    coroutineScope.launch {
                        // Smoothly cover screen with themed background (prevents black flash & map peek-through)
                        languageCurtainAlpha.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(150, easing = FastOutSlowInEasing)
                        )

                        // Apply locale in-place (android:configChanges prevents Activity recreate)
                        AppCompatDelegate.setApplicationLocales(
                            LocaleListCompat.forLanguageTags(langTag)
                        )
                        delay(50)

                        // Smoothly reveal the newly localized UI
                        languageCurtainAlpha.animateTo(
                            targetValue = 0f,
                            animationSpec = tween(250, easing = FastOutSlowInEasing)
                        )
                    }
                }
            }

            SatMeasureTheme(darkTheme = useDarkTheme, dynamicColor = dynamicColor) {
                CompositionLocalProvider(LocalOnChangeLanguage provides handleLanguageChange) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        SatMesNavApp(
                            initialPlotId = sharedPlotId,
                            initialOwnerId = sharedOwnerId,
                            useDarkTheme = useDarkTheme
                        )

                        if (languageCurtainAlpha.value > 0.001f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .graphicsLayer { alpha = languageCurtainAlpha.value }
                                    .background(MaterialTheme.colorScheme.background)
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        billingRepository.syncCustomerInfo()
        lifecycleScope.launch {
            authRepository.validateSession(emitRevokedNotice = true)
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleDeepLink(intent)
    }

    private fun handleDeepLink(incomingIntent: Intent?) {
        if (Intent.ACTION_VIEW == incomingIntent?.action) {
            val uri = incomingIntent.data
            if (uri != null) {
                val plotId = uri.getQueryParameter("plotId")
                val ownerId = uri.getQueryParameter("ownerId")
                if (plotId != null && ownerId != null) {
                    deepLinkParams.value = plotId to ownerId
                }
            }
        }
    }
}
