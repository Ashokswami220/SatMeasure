package com.pixxelight.satmeasure.ui.search

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.pixxelight.satmeasure.data.places.PlacePrediction
import com.pixxelight.satmeasure.data.places.PlacesRepository
import com.pixxelight.satmeasure.domain.model.GeoPoint
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.time.Duration.Companion.milliseconds

data class SearchUiState(
    val query: String = "",
    val coordinateInput: String = "",
    val suggestions: List<PlacePrediction> = emptyList(),
    val isLoading: Boolean = false,
    val isResolvingPlace: Boolean = false
)

class SearchViewModel(application: Application) : AndroidViewModel(application) {

    private val placesRepository = PlacesRepository(application.applicationContext)

    private val _uiState = MutableStateFlow(SearchUiState())
    val uiState: StateFlow<SearchUiState> = _uiState.asStateFlow()

    private var searchJob: Job? = null

    fun onQueryChange(newQuery: String, biasLocation: GeoPoint?) {
        _uiState.update { it.copy(query = newQuery) }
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
            _uiState.update { it.copy(suggestions = results, isLoading = false) }
        }
    }

    fun onCoordinateInputChange(input: String) {
        _uiState.update { it.copy(coordinateInput = input) }
    }

    fun onSuggestionSelected(
        prediction: PlacePrediction,
        onLocationResolved: (Double, Double) -> Unit,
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
                onLocationResolved(location.latitude, location.longitude)
            } else {
                onError()
            }
        }
    }
}
