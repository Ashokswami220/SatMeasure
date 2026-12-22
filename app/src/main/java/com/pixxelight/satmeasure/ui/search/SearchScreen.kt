package com.pixxelight.satmeasure.ui.search

import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.compose.material.icons.filled.ErrorOutline
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBackIos
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.History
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.places.PlacePrediction
import com.pixxelight.satmeasure.data.places.SearchHistoryItem
import com.pixxelight.satmeasure.domain.geo.CoordinateInputParser
import com.pixxelight.satmeasure.domain.geo.CoordinateParseResult
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.utils.HapticHelper
import com.pixxelight.satmeasure.utils.PendingDeepOpenBus
import com.pixxelight.satmeasure.utils.SearchFocusTarget
import kotlinx.coroutines.delay
import kotlin.time.Duration.Companion.milliseconds

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SearchScreen(
    onBackClick: () -> Unit,
    onHowToClick: () -> Unit,
    onPlaceSelected: (name: String, lat: Double, lng: Double) -> Unit,
    currentUserLocation: GeoPoint? = null,
    searchViewModel: SearchViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val uiState by searchViewModel.uiState.collectAsState()
    val nativeSearchBarColor = SearchBarDefaults.colors().containerColor
    var isHistoryExpanded by remember { mutableStateOf(false) }
    val placeFocusRequester = remember { FocusRequester() }
    val coordinateFocusRequester = remember { FocusRequester() }

    val pendingSearchFocus by PendingDeepOpenBus.searchFocus.collectAsState()
    LaunchedEffect(pendingSearchFocus) {
        val target = PendingDeepOpenBus.consumeSearchFocus() ?: return@LaunchedEffect
        delay(220.milliseconds)
        runCatching {
            when (target) {
                SearchFocusTarget.PLACE -> placeFocusRequester.requestFocus()
                SearchFocusTarget.COORDINATES -> coordinateFocusRequester.requestFocus()
            }
        }
    }

    // Collapse expanded history automatically if list shrinks to <= 3 or user starts typing
    LaunchedEffect(uiState.searchHistory.size, uiState.query) {
        if (uiState.searchHistory.size <= 3 || uiState.query.isNotEmpty()) {
            isHistoryExpanded = false
        }
    }

    BackHandler(enabled = isHistoryExpanded) {
        isHistoryExpanded = false
    }

    Scaffold(
        contentWindowInsets = WindowInsets.systemBars.union(WindowInsets.ime)
    ) { innerPadding ->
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
                onBackClick = {
                    if (isHistoryExpanded) {
                        isHistoryExpanded = false
                    } else {
                        onBackClick()
                    }
                },
                nativeSearchBarColor = nativeSearchBarColor,
                context = context,
                focusRequester = placeFocusRequester
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (uiState.query.isNotEmpty()) {
                // Full-screen expandable suggestions list while typing
                FullScreenSuggestionsList(
                    suggestions = uiState.suggestions,
                    isLoading = uiState.isLoading,
                    isResolvingPlace = uiState.isResolvingPlace,
                    hasSearchedCurrentQuery = uiState.hasSearchedCurrentQuery,
                    nativeSearchBarColor = nativeSearchBarColor,
                    context = context,
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 12.dp),
                    onSuggestionClick = { suggestion ->
                        searchViewModel.onSuggestionSelected(
                            prediction = suggestion,
                            onPlaceResolved = onPlaceSelected,
                            onError = {
                                GlobalToastManager.showToast(
                                    message = context.getString(R.string.msg_invalid_numbers),
                                    icon = Icons.Default.ErrorOutline
                                )
                            }
                        )
                    }
                )
            } else if (isHistoryExpanded) {
                // Expanded inline full search history (hides Search by Coordinates)
                ExpandedSearchHistoryList(
                    history = uiState.searchHistory,
                    nativeSearchBarColor = nativeSearchBarColor,
                    context = context,
                    onSelectItem = { item ->
                        searchViewModel.onHistoryItemSelected(item, onPlaceSelected)
                    },
                    onDeleteItem = searchViewModel::removeHistoryItem,
                    onClearAll = {
                        searchViewModel.clearAllHistory()
                        isHistoryExpanded = false
                    },
                    onCollapse = { isHistoryExpanded = false },
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .padding(bottom = 12.dp)
                )
            } else {
                // Idle layout: Recent Searches (up to 3 + "More >" if > 3) followed closely by Coordinate Card
                val idleScrollState = rememberScrollState()
                var isCoordinateFocused by remember { mutableStateOf(false) }
                val imeBottomPx = WindowInsets.ime.getBottom(LocalDensity.current)

                LaunchedEffect(isCoordinateFocused, idleScrollState.maxValue) {
                    if (isCoordinateFocused && imeBottomPx > 0) {
                        idleScrollState.scrollTo(idleScrollState.maxValue)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                        .verticalScroll(idleScrollState)
                        .animateContentSize()
                ) {
                    if (uiState.searchHistory.isNotEmpty()) {
                        RecentSearchesSection(
                            history = uiState.searchHistory,
                            nativeSearchBarColor = nativeSearchBarColor,
                            context = context,
                            onSelectItem = { item ->
                                searchViewModel.onHistoryItemSelected(item, onPlaceSelected)
                            },
                            onDeleteItem = searchViewModel::removeHistoryItem,
                            onMoreClick = { isHistoryExpanded = true }
                        )

                        Spacer(modifier = Modifier.height(18.dp))
                    }

                    val coordinatesSubtitle = stringResource(id = R.string.label_coordinates)
                    AnimatedVisibility(
                        visible = !isHistoryExpanded,
                        enter = fadeIn() + expandVertically(),
                        exit = fadeOut() + shrinkVertically()
                    ) {
                        CompactCoordinateSearchCard(
                            coordinateInput = uiState.coordinateInput,
                            onCoordinateInputChange = searchViewModel::onCoordinateInputChange,
                            onFieldFocusChange = { isCoordinateFocused = it },
                            focusRequester = coordinateFocusRequester,
                            nativeSearchBarColor = nativeSearchBarColor,
                            context = context,
                            onHowToClick = onHowToClick,
                            onCoordinateSearch = { lat, lng ->
                                searchViewModel.onCoordinateSubmitted(
                                    lat = lat,
                                    lng = lng,
                                    coordinatesSubtitle = coordinatesSubtitle,
                                    onPlaceResolved = onPlaceSelected
                                )
                            },
                            modifier = Modifier.padding(bottom = 16.dp)
                        )
                    }
                }
            }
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
    context: Context,
    focusRequester: FocusRequester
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
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(focusRequester),
        singleLine = true
    )
}

@Composable
private fun FullScreenSuggestionsList(
    suggestions: List<PlacePrediction>,
    isLoading: Boolean,
    isResolvingPlace: Boolean,
    hasSearchedCurrentQuery: Boolean,
    nativeSearchBarColor: Color,
    context: Context,
    modifier: Modifier = Modifier,
    onSuggestionClick: (PlacePrediction) -> Unit
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(dimensionResource(id = R.dimen.text_lg)),
        color = nativeSearchBarColor
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isResolvingPlace) {
                LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            }

            if (suggestions.isEmpty() && hasSearchedCurrentQuery && !isLoading) {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(id = R.string.msg_no_places_found),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                LazyColumn(modifier = Modifier.fillMaxSize()) {
                    items(suggestions, key = { it.placeId }) { suggestion ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(enabled = !isResolvingPlace) {
                                    HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                                    onSuggestionClick(suggestion)
                                }
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.LocationOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = suggestion.primaryText,
                                    style = MaterialTheme.typography.bodyLarge,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (suggestion.secondaryText.isNotBlank()) {
                                    Text(
                                        text = suggestion.secondaryText,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun RecentSearchesSection(
    history: List<SearchHistoryItem>,
    nativeSearchBarColor: Color,
    context: Context,
    onSelectItem: (SearchHistoryItem) -> Unit,
    onDeleteItem: (SearchHistoryItem) -> Unit,
    onMoreClick: () -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, end = 2.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(id = R.string.title_recent_searches),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = nativeSearchBarColor
        ) {
            val recentThree = history.take(3)
            Column(modifier = Modifier.fillMaxWidth()) {
                recentThree.forEachIndexed { index, item ->
                    SearchHistoryRow(
                        item = item,
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            onSelectItem(item)
                        },
                        onDelete = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onDeleteItem(item)
                        }
                    )
                    if (index < recentThree.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }

        // Only show "More >" when there are more than 3 searches
        if (history.size > 3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp)
            ) {
                TextButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onMoreClick()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                    modifier = Modifier.align(Alignment.CenterEnd)
                ) {
                    Text(
                        text = stringResource(id = R.string.action_more),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandedSearchHistoryList(
    history: List<SearchHistoryItem>,
    nativeSearchBarColor: Color,
    context: Context,
    onSelectItem: (SearchHistoryItem) -> Unit,
    onDeleteItem: (SearchHistoryItem) -> Unit,
    onClearAll: () -> Unit,
    onCollapse: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 6.dp, bottom = 6.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "${stringResource(id = R.string.title_recent_searches)} (${history.size})",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Row(verticalAlignment = Alignment.CenterVertically) {
                TextButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onClearAll()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.action_clear_history),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }

                TextButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onCollapse()
                    },
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = stringResource(id = R.string.action_show_less),
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Default.ExpandLess,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            shape = RoundedCornerShape(18.dp),
            color = nativeSearchBarColor
        ) {
            LazyColumn(modifier = Modifier.fillMaxSize()) {
                itemsIndexed(
                    items = history,
                    key = { _, item -> "${item.name}-${item.timestamp}" }
                ) { index, item ->
                    SearchHistoryRow(
                        item = item,
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            onSelectItem(item)
                        },
                        onDelete = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onDeleteItem(item)
                        }
                    )
                    if (index < history.lastIndex) {
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp))
                    }
                }
            }
        }
    }
}

@Composable
private fun SearchHistoryRow(
    item: SearchHistoryItem,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Default.History,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.name,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (item.secondaryText.isNotBlank()) {
                Text(
                    text = item.secondaryText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        IconButton(
            onClick = onDelete,
            modifier = Modifier.size(32.dp)
        ) {
            Icon(
                imageVector = Icons.Default.Close,
                contentDescription = stringResource(id = R.string.action_delete),
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.size(16.dp)
            )
        }
    }
}

@Composable
private fun CompactCoordinateSearchCard(
    coordinateInput: String,
    onCoordinateInputChange: (String) -> Unit,
    onFieldFocusChange: (Boolean) -> Unit,
    focusRequester: FocusRequester,
    nativeSearchBarColor: Color,
    context: Context,
    onHowToClick: () -> Unit,
    onCoordinateSearch: (Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = nativeSearchBarColor)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = stringResource(R.string.title_search_by_coordinates),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.align(Alignment.Start)
            )

            Spacer(modifier = Modifier.height(8.dp))

            val msgInvalidNumbers = stringResource(id = R.string.msg_invalid_numbers)
            val msgUseComma = stringResource(id = R.string.msg_use_comma_to_separate)
            val msgInvalidLat = stringResource(id = R.string.msg_invalid_latitude)
            val msgInvalidLng = stringResource(id = R.string.msg_invalid_longitude)

            val parseResult = remember(coordinateInput) {
                CoordinateInputParser.parse(coordinateInput)
            }
            val hasTwoTokens = remember(coordinateInput) {
                CoordinateInputParser.hasTwoTokens(coordinateInput)
            }
            val inlineError = when (parseResult) {
                CoordinateParseResult.Error.LATITUDE_OUT_OF_RANGE -> msgInvalidLat
                CoordinateParseResult.Error.LONGITUDE_OUT_OF_RANGE -> msgInvalidLng
                else -> null
            }

            fun submitCoordinates() {
                HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                when (val result = CoordinateInputParser.parse(coordinateInput)) {
                    is CoordinateParseResult.Valid -> {
                        onCoordinateSearch(result.latitude, result.longitude)
                    }
                    CoordinateParseResult.Error.LATITUDE_OUT_OF_RANGE -> {
                        GlobalToastManager.showToast(
                            message = msgInvalidLat,
                            icon = Icons.Default.ErrorOutline
                        )
                    }
                    CoordinateParseResult.Error.LONGITUDE_OUT_OF_RANGE -> {
                        GlobalToastManager.showToast(
                            message = msgInvalidLng,
                            icon = Icons.Default.ErrorOutline
                        )
                    }
                    CoordinateParseResult.Error.INVALID_NUMBERS -> {
                        GlobalToastManager.showToast(
                            message = msgInvalidNumbers,
                            icon = Icons.Default.ErrorOutline
                        )
                    }
                    CoordinateParseResult.Error.INCOMPLETE,
                    CoordinateParseResult.Error.EMPTY -> {
                        GlobalToastManager.showToast(
                            message = msgUseComma,
                            icon = Icons.Default.ErrorOutline
                        )
                    }
                }
            }

            OutlinedTextField(
                value = coordinateInput,
                onValueChange = onCoordinateInputChange,
                label = { Text(stringResource(R.string.label_lat_lng)) },
                placeholder = { Text(stringResource(R.string.hint_lat_lng_example)) },
                isError = inlineError != null,
                supportingText = inlineError?.let { errorText ->
                    { Text(text = errorText) }
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(
                    onGo = {
                        if (hasTwoTokens) {
                            submitCoordinates()
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .onFocusChanged { onFieldFocusChange(it.isFocused) },
                shape = RoundedCornerShape(12.dp),
                singleLine = true,
                trailingIcon = {
                    if (coordinateInput.isNotEmpty()) {
                        IconButton(onClick = { onCoordinateInputChange("") }) {
                            Icon(Icons.Default.Clear, stringResource(id = R.string.clear))
                        }
                    } else {
                        IconButton(onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            val clipboard = context.getSystemService(
                                Context.CLIPBOARD_SERVICE
                            ) as? ClipboardManager
                            val pasted = clipboard?.primaryClip
                                ?.takeIf { it.itemCount > 0 }
                                ?.getItemAt(0)
                                ?.coerceToText(context)
                                ?.toString()
                                .orEmpty()
                            if (pasted.isNotBlank()) {
                                onCoordinateInputChange(pasted)
                            }
                        }) {
                            Icon(
                                Icons.Default.ContentPaste,
                                contentDescription = stringResource(id = R.string.action_paste)
                            )
                        }
                    }
                }
            )

            Spacer(modifier = Modifier.height(10.dp))

            Button(
                onClick = { submitCoordinates() },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
                shape = RoundedCornerShape(12.dp),
                enabled = hasTwoTokens && inlineError == null
            ) {
                Icon(
                    Icons.Default.LocationOn,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    stringResource(R.string.action_go_to_coordinates),
                    style = MaterialTheme.typography.labelLarge
                )
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(modifier = Modifier.padding(horizontal = 12.dp))
            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        Icons.Default.Map,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.action_open_gmaps),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }

                OutlinedButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onHowToClick()
                    },
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(38.dp)
                ) {
                    Icon(
                        Icons.Default.TouchApp,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        stringResource(R.string.action_how_to_find),
                        style = MaterialTheme.typography.labelMedium,
                        maxLines = 1
                    )
                }
            }
        }
    }
}
