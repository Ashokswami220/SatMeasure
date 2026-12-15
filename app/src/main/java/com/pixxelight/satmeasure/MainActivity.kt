package com.pixxelight.satmeasure

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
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
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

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

            SatMeasureTheme(darkTheme = useDarkTheme, dynamicColor = dynamicColor) {
                SatMesNavApp(
                    initialPlotId = sharedPlotId,
                    initialOwnerId = sharedOwnerId,
                    useDarkTheme = useDarkTheme
                )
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
