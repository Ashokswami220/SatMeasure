package com.pixxelight.satmeasure.ui.map.components

import android.annotation.SuppressLint
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.pixxelight.satmeasure.domain.model.GeoPoint

@SuppressLint("MissingPermission")
@Composable
fun LocationTracker(
    hasLocationPermission: Boolean,
    onLocationUpdated: (GeoPoint) -> Unit
) {
    val context = LocalContext.current

    DisposableEffect(hasLocationPermission) {
        if (!hasLocationPermission) {
            return@DisposableEffect onDispose {}
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        fusedClient.lastLocation.addOnSuccessListener { location ->
            if (location != null) {
                onLocationUpdated(GeoPoint(location.latitude, location.longitude))
            }
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_BALANCED_POWER_ACCURACY, 5_000L)
            .setMinUpdateDistanceMeters(5f)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                onLocationUpdated(GeoPoint(loc.latitude, loc.longitude))
            }
        }

        try {
            fusedClient.requestLocationUpdates(request, callback, Looper.getMainLooper())
        } catch (_: SecurityException) {
            // Permission revoked mid-flight
        }

        onDispose {
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
