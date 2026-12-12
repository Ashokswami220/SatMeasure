package com.pixxelight.satmeasure

import android.app.Application
import com.google.android.libraries.places.api.Places
import com.pixxelight.satmeasure.utils.HapticHelper

class SatMeasureApp : Application() {
    override fun onCreate() {
        super.onCreate()
        HapticHelper.init(applicationContext)

        if (!Places.isInitialized() && BuildConfig.MAPS_API_KEY.isNotBlank()) {
            Places.initializeWithNewPlacesApiEnabled(applicationContext, BuildConfig.MAPS_API_KEY)
        }
    }
}
