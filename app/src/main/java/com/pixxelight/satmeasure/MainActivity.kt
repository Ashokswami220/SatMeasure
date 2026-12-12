package com.pixxelight.satmeasure

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import com.pixxelight.satmeasure.data.SettingsManager
import com.pixxelight.satmeasure.data.ThemeMode
import com.pixxelight.satmeasure.ui.navigation.SatMesNavApp
import com.pixxelight.satmeasure.ui.theme.SatMeasureTheme
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : AppCompatActivity() {
    private val deepLinkParams = MutableStateFlow<Pair<String?, String?>>(null to null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        handleDeepLink(intent)

        setContent {
            val settingsManager = remember { SettingsManager(applicationContext) }
            val themeMode by settingsManager.themeModeFlow.collectAsState(
                initial = ThemeMode.SYSTEM
            )
            val dynamicColor by settingsManager.dynamicColorFlow.collectAsState(initial = false)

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
