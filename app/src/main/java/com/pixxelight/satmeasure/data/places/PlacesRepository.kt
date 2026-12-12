package com.pixxelight.satmeasure.data.places

import android.content.Context
import android.location.Geocoder
import android.os.Build
import com.google.android.gms.maps.model.LatLng
import com.google.android.libraries.places.api.Places
import com.google.android.libraries.places.api.model.AutocompleteSessionToken
import com.google.android.libraries.places.api.model.CircularBounds
import com.google.android.libraries.places.api.model.Place
import com.google.android.libraries.places.api.net.FetchPlaceRequest
import com.google.android.libraries.places.api.net.FindAutocompletePredictionsRequest
import com.google.android.libraries.places.api.net.PlacesClient
import com.pixxelight.satmeasure.domain.model.GeoPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.coroutines.resume

data class PlacePrediction(
    val placeId: String,
    val primaryText: String,
    val secondaryText: String,
    val fullText: String,
    val fallbackLocation: GeoPoint? = null
)

class PlacesRepository(private val context: Context) {

    private val placesClient: PlacesClient? by lazy {
        if (Places.isInitialized()) Places.createClient(context.applicationContext) else null
    }

    private var sessionToken: AutocompleteSessionToken = AutocompleteSessionToken.newInstance()
    private val predictionCache = LinkedHashMap<String, List<PlacePrediction>>(32, 0.75f, true)

    fun resetSession() {
        sessionToken = AutocompleteSessionToken.newInstance()
    }

    suspend fun searchPredictions(
        query: String,
        biasLocation: GeoPoint?
    ): List<PlacePrediction> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 3) return@withContext emptyList()

        val cacheKey = trimmed.lowercase(Locale.ROOT)
        predictionCache[cacheKey]?.let { return@withContext it }

        val client = placesClient
        if (client != null) {
            try {
                val requestBuilder = FindAutocompletePredictionsRequest.builder()
                    .setSessionToken(sessionToken)
                    .setQuery(trimmed)

                if (biasLocation != null) {
                    val center = LatLng(biasLocation.latitude, biasLocation.longitude)
                    requestBuilder.setLocationBias(CircularBounds.newInstance(center, 50_000.0))
                }

                val response = client.findAutocompletePredictions(requestBuilder.build()).await()
                val predictions = response.autocompletePredictions.map { pred ->
                    PlacePrediction(
                        placeId = pred.placeId,
                        primaryText = pred.getPrimaryText(null).toString(),
                        secondaryText = pred.getSecondaryText(null).toString(),
                        fullText = pred.getFullText(null).toString()
                    )
                }
                cacheResult(cacheKey, predictions)
                return@withContext predictions
            } catch (_: Exception) {
                // Fall back to Android's built-in Geocoder below
            }
        }

        val fallback = searchWithGeocoder(trimmed)
        if (fallback.isNotEmpty()) {
            cacheResult(cacheKey, fallback)
        }
        fallback
    }

    /**
     * Fetches ONLY [Place.Field.LOCATION] so billing stays in Place Details Essentials
     * (70,000 free/month in India; 10,000 global) and never triggers Pro/Enterprise tiers.
     */
    suspend fun fetchPlaceLocation(prediction: PlacePrediction): GeoPoint? = withContext(Dispatchers.IO) {
        prediction.fallbackLocation?.let { return@withContext it }

        val client = placesClient ?: return@withContext null
        return@withContext try {
            val request = FetchPlaceRequest.builder(
                prediction.placeId,
                listOf(Place.Field.LOCATION)
            )
                .setSessionToken(sessionToken)
                .build()

            val response = client.fetchPlace(request).await()
            val latLng = response.place.location
            resetSession()
            latLng?.let { GeoPoint(it.latitude, it.longitude) }
        } catch (_: Exception) {
            searchWithGeocoder(prediction.fullText).firstOrNull()?.fallbackLocation
        }
    }

    private fun cacheResult(key: String, results: List<PlacePrediction>) {
        if (predictionCache.size >= 50) {
            val oldest = predictionCache.keys.firstOrNull()
            if (oldest != null) predictionCache.remove(oldest)
        }
        predictionCache[key] = results
    }

    @Suppress("DEPRECATION")
    private suspend fun searchWithGeocoder(query: String): List<PlacePrediction> {
        if (!Geocoder.isPresent()) return emptyList()
        val geocoder = Geocoder(context.applicationContext, Locale.getDefault())
        return try {
            val addresses = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                suspendCancellableCoroutine { cont ->
                    geocoder.getFromLocationName(query, 5) { list ->
                        if (cont.isActive) cont.resume(list)
                    }
                }
            } else {
                geocoder.getFromLocationName(query, 5).orEmpty()
            }

            addresses.mapIndexed { idx, addr ->
                val line = addr.getAddressLine(0) ?: listOfNotNull(
                    addr.featureName,
                    addr.locality,
                    addr.adminArea,
                    addr.countryName
                ).joinToString(", ")
                val primary = addr.featureName ?: addr.locality ?: line
                val secondary = listOfNotNull(addr.locality, addr.adminArea, addr.countryName)
                    .distinct()
                    .joinToString(", ")
                PlacePrediction(
                    placeId = "geocoder-$idx-${addr.latitude}-${addr.longitude}",
                    primaryText = primary,
                    secondaryText = secondary,
                    fullText = line,
                    fallbackLocation = GeoPoint(addr.latitude, addr.longitude)
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }
}
