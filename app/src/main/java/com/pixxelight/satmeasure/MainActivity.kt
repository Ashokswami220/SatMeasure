package com.pixxelight.satmeasure

import android.app.Activity
import android.content.ContextWrapper
import android.content.Intent
import android.content.res.Configuration
import android.content.res.Resources
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Alignment
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.core.view.drawToBitmap
import androidx.lifecycle.lifecycleScope
import com.pixxelight.satmeasure.data.ads.ConsentManager
import com.pixxelight.satmeasure.data.ads.RewardedAdRepository
import com.pixxelight.satmeasure.data.auth.AuthRepository
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.data.settings.ThemeMode
import com.pixxelight.satmeasure.ui.components.CustomToast
import com.pixxelight.satmeasure.ui.navigation.SatMesNavApp
import com.pixxelight.satmeasure.ui.screens.OnboardingScreen
import com.pixxelight.satmeasure.ui.theme.SatMeasureTheme
import com.pixxelight.satmeasure.utils.GlobalToastManager
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.math.hypot

/** Triggers a smooth screenshot-dissolve in-app language switch with zero Activity recreation. */
val LocalOnChangeLanguage = staticCompositionLocalOf<(String) -> Unit> { {} }

/** Triggers a smooth screenshot circular-reveal theme switch with zero recomposition stutter. */
val LocalOnChangeTheme = staticCompositionLocalOf<(ThemeMode) -> Unit> { {} }

private enum class ScreenTransitionKind {
    THEME_REVEAL,
    LANGUAGE_FADE
}

private class LocalizedActivityWrapper(
    private val activity: Activity,
    private val localizedResources: Resources
) : ContextWrapper(activity) {
    override fun getResources(): Resources = localizedResources
    override fun startActivity(intent: Intent?) = activity.startActivity(intent)
    override fun startActivity(intent: Intent?, options: Bundle?) =
        activity.startActivity(intent, options)
}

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
    private val deepLinkShareToken = MutableStateFlow<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            ),
            navigationBarStyle = SystemBarStyle.auto(
                android.graphics.Color.TRANSPARENT,
                android.graphics.Color.TRANSPARENT
            )
        )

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

        val initialTheme = settingsRepository.getCachedThemeMode()
        val initialLanguage = settingsRepository.getCachedLanguage()
        val initialOnboardingDone = settingsRepository.getCachedOnboardingCompleted()

        setContent {
            val themeMode by settingsRepository.themeModeFlow.collectAsState(initial = initialTheme)
            val appLanguage by settingsRepository.appLanguageFlow.collectAsState(initial = initialLanguage)
            val isOnboardingCompleted by settingsRepository.onboardingCompletedFlow.collectAsState(
                initial = initialOnboardingDone
            )

            val isSystemDark = isSystemInDarkTheme()
            val useDarkTheme = when (themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemDark
            }

            // Build localized Configuration + Context in-place so English <-> Hindi switches
            // in 1 frame with zero OS LocaleManager IPC, zero Activity recreation, and zero black screen.
            val baseConfig = LocalConfiguration.current
            val localizedLocale = remember(appLanguage) { Locale.forLanguageTag(appLanguage) }
            LaunchedEffect(localizedLocale) {
                Locale.setDefault(localizedLocale)
            }
            val localizedConfig = remember(baseConfig, localizedLocale) {
                Configuration(baseConfig).apply {
                    setLocale(localizedLocale)
                }
            }
            val localizedContext = remember(localizedConfig) {
                val res = this@MainActivity.createConfigurationContext(localizedConfig).resources
                LocalizedActivityWrapper(this@MainActivity, res)
            }

            val (sharedPlotId, sharedOwnerId) = deepLinkParams.collectAsState().value
            val sharedToken by deepLinkShareToken.collectAsState()
            val coroutineScope = rememberCoroutineScope()

            var snapshotBitmap by remember { mutableStateOf<ImageBitmap?>(null) }
            var transitionKind by remember { mutableStateOf(ScreenTransitionKind.THEME_REVEAL) }
            val transitionProgress = remember { Animatable(0f) }
            var isTransitioning by remember { mutableStateOf(false) }

            val handleThemeChange: (ThemeMode) -> Unit = remember {
                { newMode ->
                    if (!isTransitioning) {
                        coroutineScope.launch {
                            isTransitioning = true
                            // Let the dropdown popup close cleanly before taking the snapshot
                            withFrameNanos {}
                            val captured = runCatching {
                                window.decorView.drawToBitmap().asImageBitmap()
                            }.getOrNull()

                            if (captured != null) {
                                transitionKind = ScreenTransitionKind.THEME_REVEAL
                                transitionProgress.snapTo(0f)
                                snapshotBitmap = captured
                                // Ensure the frozen snapshot is drawn on top before swapping theme
                                withFrameNanos {}
                            }

                            settingsRepository.setThemeMode(newMode)

                            if (captured != null) {
                                // Let the new theme & background map color scheme settle behind snapshot
                                withFrameNanos {}
                                withFrameNanos {}
                                delay(35)
                                transitionProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(420, easing = FastOutSlowInEasing)
                                )
                                snapshotBitmap = null
                            }
                            isTransitioning = false
                        }
                    }
                }
            }

            val handleLanguageChange: (String) -> Unit = remember {
                { langTag ->
                    if (!isTransitioning) {
                        coroutineScope.launch {
                            isTransitioning = true
                            // Let the language popup close cleanly before taking the snapshot
                            withFrameNanos {}
                            val captured = runCatching {
                                window.decorView.drawToBitmap().asImageBitmap()
                            }.getOrNull()

                            if (captured != null) {
                                transitionKind = ScreenTransitionKind.LANGUAGE_FADE
                                transitionProgress.snapTo(0f)
                                snapshotBitmap = captured
                                withFrameNanos {}
                            }

                            settingsRepository.setAppLanguage(langTag)

                            if (captured != null) {
                                // Let localized strings settle in 1-2 frames behind the frozen snapshot
                                withFrameNanos {}
                                withFrameNanos {}
                                transitionProgress.animateTo(
                                    targetValue = 1f,
                                    animationSpec = tween(320, easing = FastOutSlowInEasing)
                                )
                                snapshotBitmap = null
                            }
                            isTransitioning = false
                        }
                    }
                }
            }

            CompositionLocalProvider(
                LocalContext provides localizedContext,
                LocalConfiguration provides localizedConfig,
                LocalOnChangeLanguage provides handleLanguageChange,
                LocalOnChangeTheme provides handleThemeChange
            ) {
                SatMeasureTheme(darkTheme = useDarkTheme) {
                    val hasIncomingDeepLink = !sharedToken.isNullOrBlank() ||
                        (sharedPlotId != null && sharedOwnerId != null)
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (!isOnboardingCompleted && !hasIncomingDeepLink) {
                            OnboardingScreen(
                                selectedLanguageTag = appLanguage,
                                selectedThemeMode = themeMode,
                                onFinish = {
                                    coroutineScope.launch {
                                        settingsRepository.setOnboardingCompleted(true)
                                    }
                                }
                            )
                        } else {
                            SatMesNavApp(
                                initialShareToken = sharedToken,
                                initialPlotId = sharedPlotId,
                                initialOwnerId = sharedOwnerId,
                                useDarkTheme = useDarkTheme
                            )
                        }

                        // Global Bottom CustomToast host (floats cleanly above keyboard & bottom bars)
                        val toastState by GlobalToastManager.toastState.collectAsState()
                        val isKeyboardOpen = WindowInsets.ime.getBottom(LocalDensity.current) > 0
                        CustomToast(
                            message = toastState.message,
                            isVisible = toastState.isVisible,
                            icon = toastState.icon,
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .imePadding()
                                .padding(bottom = if (isKeyboardOpen) 16.dp else 28.dp)
                        )

                        // GPU-only transition overlay (0 Compose recompositions during animation)
                        snapshotBitmap?.let { bmp ->
                            val p = transitionProgress.value
                            when (transitionKind) {
                                ScreenTransitionKind.THEME_REVEAL -> {
                                    Canvas(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer(
                                                compositingStrategy = CompositingStrategy.Offscreen
                                            )
                                    ) {
                                        val dstSize = IntSize(
                                            size.width.toInt().coerceAtLeast(1),
                                            size.height.toInt().coerceAtLeast(1)
                                        )
                                        drawImage(image = bmp, dstSize = dstSize)

                                        val origin = Offset(size.width * 0.32f, size.height * 0.62f)
                                        val maxRadius = hypot(
                                            maxOf(origin.x, size.width - origin.x),
                                            maxOf(origin.y, size.height - origin.y)
                                        ) * 1.05f
                                        val currentRadius = maxRadius * p

                                        if (currentRadius > 0.5f) {
                                            drawCircle(
                                                color = Color.Transparent,
                                                radius = currentRadius,
                                                center = origin,
                                                blendMode = BlendMode.Clear
                                            )
                                            drawCircle(
                                                color = Color.White.copy(alpha = 0.16f * (1f - p)),
                                                radius = currentRadius,
                                                center = origin,
                                                style = Stroke(width = 6f)
                                            )
                                        }
                                    }
                                }

                                ScreenTransitionKind.LANGUAGE_FADE -> {
                                    Image(
                                        bitmap = bmp,
                                        contentDescription = null,
                                        contentScale = ContentScale.FillBounds,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .graphicsLayer {
                                                alpha = (1f - p).coerceIn(0f, 1f)
                                                val s = 1f + 0.012f * p
                                                scaleX = s
                                                scaleY = s
                                            }
                                    )
                                }
                            }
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
                val shareToken = uri.getQueryParameter("id")?.trim()
                if (!shareToken.isNullOrEmpty()) {
                    deepLinkShareToken.value = shareToken
                    return
                }
                val plotId = uri.getQueryParameter("plotId")
                val ownerId = uri.getQueryParameter("ownerId")
                if (plotId != null && ownerId != null) {
                    deepLinkParams.value = plotId to ownerId
                }
            }
        }
    }
}
