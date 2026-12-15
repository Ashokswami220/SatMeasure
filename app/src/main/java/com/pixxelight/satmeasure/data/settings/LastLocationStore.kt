package com.pixxelight.satmeasure.data.settings

import android.content.Context
import androidx.core.content.edit
import com.pixxelight.satmeasure.domain.model.GeoPoint
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Lightweight synchronous local cache of the user's last known GPS coordinates.
 * Lets the map initialize immediately at the user's last location on cold start
 * (zero jump from a default city), then smoothly fly to a fresh GPS fix once locked.
 */
@Singleton
class LastLocationStore @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun getLastLocation(): GeoPoint? {
        if (!prefs.contains(KEY_LAT) || !prefs.contains(KEY_LNG)) return null
        val lat = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LAT, 0L))
        val lng = java.lang.Double.longBitsToDouble(prefs.getLong(KEY_LNG, 0L))
        if (!lat.isFinite() || !lng.isFinite() || (lat == 0.0 && lng == 0.0)) return null
        return GeoPoint(lat, lng)
    }

    fun saveLastLocation(point: GeoPoint) {
        if (!point.latitude.isFinite() || !point.longitude.isFinite()) return
        prefs.edit {
            putLong(KEY_LAT, java.lang.Double.doubleToRawLongBits(point.latitude))
            putLong(KEY_LNG, java.lang.Double.doubleToRawLongBits(point.longitude))
        }
    }

    companion object {
        private const val PREFS_NAME = "satmeasure_last_location"
        private const val KEY_LAT = "last_lat_bits"
        private const val KEY_LNG = "last_lng_bits"
    }
}
