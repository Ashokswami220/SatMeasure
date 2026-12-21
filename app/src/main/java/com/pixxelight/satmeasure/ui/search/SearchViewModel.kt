package com.pixxelight.satmeasure.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.places.PlacePrediction
import com.pixxelight.satmeasure.data.places.PlacesRepository
import com.pixxelight.satmeasure.data.places.SearchHistoryItem
import com.pixxelight.satmeasure.data.places.SearchHistoryStore
import com.pixxelight.satmeasure.domain.geo.CoordinateInputParser
import com.pixxelight.satmeasure.domain.model.GeoPoint
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.Locale
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds

data class SearchUiState(
    val query: String = "",
    val coordinateInput: String = "",
    val suggestions: List<PlacePrediction> = emptyList(),
    val searchHistory: List<SearchHistoryItem> = emptyList(),
    val hasSearchedCurrentQuery: Boolean = false,
    val isLoading: Boolean = false,
    val isResolvingPlace: Boolean = false
)

@HiltViewModel
class SearchViewModel @Inject constructor(
    private val placesRepository: PlacesRepository,
    private val historyStore: SearchHistoryStore
) : ViewModel() {

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            historyStore.historyFlow.collect { history ->
                _uiState.update { it.copy(searchHistory = history) }
            }
        }
    }

    fun onQueryChange(newQuery: String, biasLocation: GeoPoint?) {
        _uiState.update { it.copy(query = newQuery, hasSearchedCurrentQuery = false) }
        searchJob?.cancel()

        val trimmed = newQuery.trim()
        if (trimmed.length < 3) {
            _uiState.update { it.copy(suggestions = emptyList(), isLoading = false) }
            if (trimmed.isEmpty()) {
                placesRepository.resetSession()
            }
            return
        }

        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            delay(650.milliseconds)
            val results = placesRepository.searchPredictions(trimmed, biasLocation)
            _uiState.update {
                it.copy(
                    suggestions = results,
                    isLoading = false,
                    hasSearchedCurrentQuery = true
                )
            }
        }
    }

    fun onCoordinateInputChange(input: String) {
        val sanitized = CoordinateInputParser.sanitizeInput(input)
        _uiState.update { it.copy(coordinateInput = sanitized) }
    }

    fun onSuggestionSelected(
        prediction: PlacePrediction,
        onPlaceResolved: (name: String, lat: Double, lng: Double) -> Unit,
        onError: () -> Unit
    ) {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                query = prediction.fullText,
                isResolvingPlace = true
            )
        }
        viewModelScope.launch {
            val location = placesRepository.fetchPlaceLocation(prediction)
            _uiState.update { it.copy(isResolvingPlace = false) }
            if (location != null) {
                historyStore.addEntry(
                    name = prediction.primaryText,
                    secondaryText = prediction.secondaryText,
                    latitude = location.latitude,
                    longitude = location.longitude
                )
                onPlaceResolved(prediction.primaryText, location.latitude, location.longitude)
            } else {
                onError()
            }
        }
    }

    fun onHistoryItemSelected(
        item: SearchHistoryItem,
        onPlaceResolved: (name: String, lat: Double, lng: Double) -> Unit
    ) {
        viewModelScope.launch {
            historyStore.addEntry(
                name = item.name,
                secondaryText = item.secondaryText,
                latitude = item.latitude,
                longitude = item.longitude
            )
        }
        onPlaceResolved(item.name, item.latitude, item.longitude)
    }

    fun onCoordinateSubmitted(
        lat: Double,
        lng: Double,
        coordinatesSubtitle: String,
        onPlaceResolved: (name: String, lat: Double, lng: Double) -> Unit
    ) {
        val label = String.format(Locale.US, "%.5f, %.5f", lat, lng)
        viewModelScope.launch {
            historyStore.addEntry(
                name = label,
                secondaryText = coordinatesSubtitle,
                latitude = lat,
                longitude = lng
            )
        }
        onPlaceResolved(label, lat, lng)
    }

    fun removeHistoryItem(item: SearchHistoryItem) {
        viewModelScope.launch {
            historyStore.removeEntry(item)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            historyStore.clearAll()
        }
    }
}
