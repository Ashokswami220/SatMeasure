package com.pixxelight.satmeasure

import android.app.Application
import com.google.android.libraries.places.api.Places
import com.pixxelight.satmeasure.data.settings.SettingsRepository
import com.pixxelight.satmeasure.utils.HapticHelper
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject

@HiltAndroidApp
class SatMeasureApp : Application() {

    @Inject
    lateinit var settingsRepository: SettingsRepository

    override fun onCreate() {
        super.onCreate()
        HapticHelper.init(settingsRepository)

        if (!Places.isInitialized() && BuildConfig.MAPS_API_KEY.isNotBlank()) {
            Places.initializeWithNewPlacesApiEnabled(applicationContext, BuildConfig.MAPS_API_KEY)
        }
    }
}
