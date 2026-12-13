package com.pixxelight.satmeasure.ui.map.components

import android.annotation.SuppressLint
import android.content.Context
import android.os.Looper
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.Granularity
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import com.pixxelight.satmeasure.domain.model.GeoPoint

/**
 * Triggers an immediate high-accuracy single location fix (typically 1-3 seconds) so the
 * Google Maps blue puck and My Location button respond right away instead of waiting for a
 * slow passive/balanced interval.
 */
@SuppressLint("MissingPermission")
fun requestImmediateLocationFix(
    context: Context,
    onResult: (GeoPoint?) -> Unit
): CancellationTokenSource {
    val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()

    // First try cached lastLocation for instant response if fresh/available
    fusedClient.lastLocation.addOnSuccessListener { cached ->
        if (cached != null) {
            onResult(GeoPoint(cached.latitude, cached.longitude))
        }
    }

    // Simultaneously request an active high-accuracy current fix to wake GPS & show the puck fast
    val currentRequest = CurrentLocationRequest.Builder()
        .setPriority(Priority.PRIORITY_HIGH_ACCURACY)
        .setGranularity(Granularity.GRANULARITY_PERMISSION_LEVEL)
        .setMaxUpdateAgeMillis(5_000L)
        .setDurationMillis(10_000L)
        .build()

    try {
        fusedClient.getCurrentLocation(currentRequest, cts.token)
            .addOnSuccessListener { fresh ->
                if (fresh != null) {
                    onResult(GeoPoint(fresh.latitude, fresh.longitude))
                }
            }
            .addOnFailureListener {
                onResult(null)
            }
    } catch (_: SecurityException) {
        onResult(null)
    }

    return cts
}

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

        // Immediately wake GPS/fused sensors so the Google Maps blue location puck appears fast
        val immediateFixToken = requestImmediateLocationFix(context) { pt ->
            if (pt != null) onLocationUpdated(pt)
        }

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
            .setMinUpdateIntervalMillis(1_500L)
            .setMinUpdateDistanceMeters(2f)
            .setWaitForAccurateLocation(false)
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
            immediateFixToken.cancel()
            fusedClient.removeLocationUpdates(callback)
        }
    }
}
