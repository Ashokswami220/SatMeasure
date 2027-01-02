package com.pixxelight.satmeasure

import android.app.Application
import com.google.android.libraries.places.api.Places
import com.pixxelight.satmeasure.data.billing.BillingRepository
import com.pixxelight.satmeasure.data.notifications.PinPlotNotificationHelper
import com.pixxelight.satmeasure.data.referral.InstallReferrerCapture
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.utils.HapticHelper
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SatMeasureApp : Application() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    @Inject
    lateinit var billingRepository: BillingRepository

    @Inject
    lateinit var installReferrerCapture: InstallReferrerCapture

    override fun onCreate() {
        super.onCreate()
        HapticHelper.init(settingsRepository)
        billingRepository.initialize()
        PinPlotNotificationHelper.ensureChannels(this)
        installReferrerCapture.captureFromPlayStoreIfNeeded()

        if (!Places.isInitialized() && BuildConfig.MAPS_API_KEY.isNotBlank()) {
            runCatching {
                Places.initializeWithNewPlacesApiEnabled(applicationContext, BuildConfig.MAPS_API_KEY)
            }
        }
    }
}
