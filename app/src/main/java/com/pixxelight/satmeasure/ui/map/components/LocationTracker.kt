package com.pixxelight.satmeasure.ui.map.components

import android.annotation.SuppressLint
import android.content.Context
import android.location.Location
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
import com.google.android.gms.maps.LocationSource
import com.google.android.gms.tasks.CancellationTokenSource
import com.pixxelight.satmeasure.domain.model.GeoPoint

/**
 * Custom Google Maps [LocationSource] backed by our active FusedLocationProviderClient updates.
 * Pushing [lastLocation] + active high-accuracy fixes directly into Google Maps makes the blue
 * location puck appear almost instantaneously (<100ms when cached) instead of waiting 8-20s for
 * Google Maps' internal passive provider.
 */
class FastMapLocationSource : LocationSource {
    private var listener: LocationSource.OnLocationChangedListener? = null
    private var latestLocation: Location? = null

    fun pushLocation(location: Location) {
        latestLocation = location
        listener?.onLocationChanged(location)
    }

    override fun activate(onLocationChangedListener: LocationSource.OnLocationChangedListener) {
        listener = onLocationChangedListener
        latestLocation?.let { onLocationChangedListener.onLocationChanged(it) }
    }

    override fun deactivate() {
        listener = null
    }
}

/**
 * Triggers an immediate high-accuracy single location fix (typically 1-3 seconds) so the
 * Google Maps blue puck and My Location button respond right away instead of waiting for a
 * slow passive/balanced interval.
 */
@SuppressLint("MissingPermission")
fun requestImmediateLocationFix(
    context: Context,
    onLocation: (Location) -> Unit = {},
    onResult: (GeoPoint?) -> Unit
): CancellationTokenSource {
    val fusedClient = LocationServices.getFusedLocationProviderClient(context)
    val cts = CancellationTokenSource()

    // First try cached lastLocation for instant response (<100ms)
    try {
        fusedClient.lastLocation.addOnSuccessListener { cached ->
            if (cached != null) {
                onLocation(cached)
                onResult(GeoPoint(cached.latitude, cached.longitude))
            }
        }
    } catch (_: SecurityException) {
        // Permission not granted
    }

    // Simultaneously request an active high-accuracy current fix to wake GPS & refine position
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
                    onLocation(fresh)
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
    locationSource: FastMapLocationSource? = null,
    onLocationUpdated: (GeoPoint) -> Unit
) {
    val context = LocalContext.current

    DisposableEffect(hasLocationPermission, locationSource) {
        if (!hasLocationPermission) {
            return@DisposableEffect onDispose {}
        }

        val fusedClient = LocationServices.getFusedLocationProviderClient(context)

        // Immediately push cached lastLocation + wake GPS/fused sensors so the blue puck appears fast
        val immediateFixToken = requestImmediateLocationFix(
            context = context,
            onLocation = { loc -> locationSource?.pushLocation(loc) },
            onResult = { pt -> if (pt != null) onLocationUpdated(pt) }
        )

        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, 3_000L)
            .setMinUpdateIntervalMillis(1_500L)
            .setMinUpdateDistanceMeters(2f)
            .setWaitForAccurateLocation(false)
            .build()

        val callback = object : LocationCallback() {
            override fun onLocationResult(result: LocationResult) {
                val loc = result.lastLocation ?: return
                locationSource?.pushLocation(loc)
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
