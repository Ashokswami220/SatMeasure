package com.pixxelight.satmeasure.ui.search

import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.viewmodel.compose.viewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.places.PlacePrediction
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.utils.HapticHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBackClick: () -> Unit,
    onHowToClick: () -> Unit,
    onCoordinateSearch: (Double, Double) -> Unit,
    currentUserLocation: GeoPoint? = null,
    searchViewModel: SearchViewModel = viewModel()
) {
    val context = LocalContext.current
    val uiState by searchViewModel.uiState.collectAsState()
    val nativeSearchBarColor = SearchBarDefaults.colors().containerColor

    Scaffold { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = dimensionResource(id = R.dimen.text_lg))
        ) {
            Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

            SearchPill(
                searchQuery = uiState.query,
                isLoading = uiState.isLoading || uiState.isResolvingPlace,
                onQueryChange = { searchViewModel.onQueryChange(it, currentUserLocation) },
                onBackClick = onBackClick,
                nativeSearchBarColor = nativeSearchBarColor,
                context = context
            )

            Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_xxxl)))

            SuggestionsList(
                searchQuery = uiState.query,
                suggestions = uiState.suggestions,
                isResolvingPlace = uiState.isResolvingPlace,
                nativeSearchBarColor = nativeSearchBarColor,
                context = context,
                onSuggestionClick = { suggestion ->
                    searchViewModel.onSuggestionSelected(
                        prediction = suggestion,
                        onLocationResolved = { lat, lng -> onCoordinateSearch(lat, lng) },
                        onError = {
                            Toast.makeText(
                                context,
                                context.getString(R.string.msg_invalid_numbers),
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    )
                }
            )

            CoordinateSearchCard(
                searchQuery = uiState.query,
                coordinateInput = uiState.coordinateInput,
                onCoordinateInputChange = searchViewModel::onCoordinateInputChange,
                nativeSearchBarColor = nativeSearchBarColor,
                context = context,
                onHowToClick = onHowToClick,
                onCoordinateSearch = onCoordinateSearch
            )
        }
    }
}

@Composable
private fun SearchPill(
    searchQuery: String,
    isLoading: Boolean,
    onQueryChange: (String) -> Unit,
    onBackClick: () -> Unit,
    nativeSearchBarColor: Color,
    context: Context
) {
    TextField(
        value = searchQuery,
        onValueChange = onQueryChange,
        placeholder = { Text(stringResource(R.string.hint_search_city)) },
        leadingIcon = {
            IconButton(onClick = {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                if (searchQuery.isNotEmpty()) {
                    onQueryChange("")
                } else {
                    onBackClick()
                }
            }) {
                Icon(
                    Icons.AutoMirrored.Filled.ArrowBackIos,
                    contentDescription = stringResource(id = R.string.cd_back)
                )
            }
        },
        trailingIcon = {
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    strokeWidth = 2.dp
                )
            } else if (searchQuery.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(Icons.Default.Clear, stringResource(id = R.string.clear))
                }
            } else {
                Icon(
                    Icons.Default.Search,
                    contentDescription = stringResource(id = R.string.search)
                )
            }
        },
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
            disabledIndicatorColor = Color.Transparent,
            unfocusedContainerColor = nativeSearchBarColor,
            focusedContainerColor = nativeSearchBarColor
        ),
        modifier = Modifier.fillMaxWidth(),
        singleLine = true
    )
}

@Composable
private fun SuggestionsList(
    searchQuery: String,
    suggestions: List<PlacePrediction>,
    isResolvingPlace: Boolean,
    nativeSearchBarColor: Color,
    context: Context,
    onSuggestionClick: (PlacePrediction) -> Unit
) {
    AnimatedVisibility(
        visible = searchQuery.isNotEmpty(),
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 }
    ) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_lg)),
            color = nativeSearchBarColor
        ) {
            Column {
                if (isResolvingPlace) {
                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                }
                LazyColumn(
                    modifier = Modifier.heightIn(
                        max = dimensionResource(id = R.dimen.dimen_300)
                    )
                ) {
                    items(suggestions, key = { it.placeId }) { suggestion ->
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isResolvingPlace) {
                                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                    onSuggestionClick(suggestion)
                                }
                                .padding(dimensionResource(id = R.dimen.text_lg))
                        ) {
                            Column {
                                Text(
                                    text = suggestion.primaryText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium
                                )
                                if (suggestion.secondaryText.isNotBlank()) {
                                    Text(
                                        text = suggestion.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                        HorizontalDivider(
                            modifier = Modifier.padding(
                                horizontal = dimensionResource(id = R.dimen.text_lg)
                            )
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CoordinateSearchCard(
    searchQuery: String,
    coordinateInput: String,
    onCoordinateInputChange: (String) -> Unit,
    nativeSearchBarColor: Color,
    context: Context,
    onHowToClick: () -> Unit,
    onCoordinateSearch: (Double, Double) -> Unit
) {
    AnimatedVisibility(
        visible = searchQuery.isEmpty(),
        enter = fadeIn() + slideInVertically { it / 4 },
        exit = fadeOut() + slideOutVertically { it / 4 }
    ) {
        Card(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_xxxl)),
            colors = CardDefaults.cardColors(containerColor = nativeSearchBarColor)
        ) {
            Column(
                modifier = Modifier.padding(dimensionResource(id = R.dimen.text_xxl)),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = stringResource(R.string.title_search_by_coordinates),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.align(Alignment.Start)
                )

                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

                OutlinedTextField(
                    value = coordinateInput,
                    onValueChange = onCoordinateInputChange,
                    label = { Text(stringResource(R.string.label_lat_lng)) },
                    placeholder = { Text(stringResource(R.string.hint_lat_lng_example)) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_sm)),
                    singleLine = true,
                    trailingIcon = {
                        if (coordinateInput.isNotEmpty()) {
                            IconButton(onClick = { onCoordinateInputChange("") }) {
                                Icon(Icons.Default.Clear, stringResource(id = R.string.clear))
                            }
                        }
                    }
                )

                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

                val msgInvalidNumbers = stringResource(id = R.string.msg_invalid_numbers)
                val msgUseComma = stringResource(id = R.string.msg_use_comma_to_separate)

                Button(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        val parts = coordinateInput.split(",")
                        if (parts.size == 2) {
                            val lat = parts[0].trim().toDoubleOrNull()
                            val lng = parts[1].trim().toDoubleOrNull()
                            if (lat != null && lng != null) {
                                onCoordinateSearch(lat, lng)
                            } else {
                                Toast.makeText(context, msgInvalidNumbers, Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(context, msgUseComma, Toast.LENGTH_SHORT).show()
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(dimensionResource(id = R.dimen.button_height)),
                    shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_lg)),
                    enabled = coordinateInput.contains(",")
                ) {
                    Icon(Icons.Default.LocationOn, contentDescription = null)
                    Spacer(modifier = Modifier.width(dimensionResource(id = R.dimen.corner_sm)))
                    Text(
                        stringResource(R.string.action_go_to_coordinates),
                        style = MaterialTheme.typography.titleMedium
                    )
                }

                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_xxxl)))
                HorizontalDivider(
                    modifier = Modifier.padding(
                        horizontal = dimensionResource(id = R.dimen.text_xxxl)
                    )
                )
                Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_xxl)))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    FilledTonalButton(
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            val gmmIntentUri = "https://maps.google.com/".toUri()
                            val mapIntent = Intent(Intent.ACTION_VIEW, gmmIntentUri)
                            mapIntent.setPackage("com.google.android.apps.maps")
                            if (mapIntent.resolveActivity(context.packageManager) != null) {
                                context.startActivity(mapIntent)
                            } else {
                                context.startActivity(Intent(Intent.ACTION_VIEW, gmmIntentUri))
                            }
                        },
                        shape = CircleShape
                    ) {
                        Icon(
                            Icons.Default.Map,
                            contentDescription = null,
                            modifier = Modifier.size(dimensionResource(id = R.dimen.text_xl))
                        )
                        Spacer(
                            modifier = Modifier.width(
                                dimensionResource(id = R.dimen.spacing_sm_minus)
                            )
                        )
                        Text(stringResource(R.string.action_open_gmaps))
                    }

                    OutlinedButton(
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            onHowToClick()
                        },
                        shape = CircleShape
                    ) {
                        Icon(
                            Icons.Default.TouchApp,
                            contentDescription = null,
                            modifier = Modifier.size(dimensionResource(id = R.dimen.text_xl))
                        )
                        Spacer(
                            modifier = Modifier.width(
                                dimensionResource(id = R.dimen.spacing_sm_minus)
                            )
                        )
                        Text(stringResource(R.string.action_how_to_find))
                    }
                }
            }
        }
    }
}
