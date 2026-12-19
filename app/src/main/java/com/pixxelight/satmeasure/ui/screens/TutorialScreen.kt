package com.pixxelight.satmeasure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.filled.CropSquare
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.map.models.CalcMode
import com.pixxelight.satmeasure.ui.tutorial.SavedPlotsTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.TutorialVideoPlayer
import com.pixxelight.satmeasure.utils.HapticHelper

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    // All 4 cards start expanded by default; collapsing immediately stops its video
    val expandedState = remember {
        mutableStateMapOf(
            0 to true,
            1 to true,
            2 to true,
            3 to true
        )
    }

    var selectedCalcMode by remember { mutableStateOf(CalcMode.SHAPES) }

    val calcSteps = remember(selectedCalcMode) {
        when (selectedCalcMode) {
            CalcMode.SHAPES -> listOf(
                R.string.tutorial_shapes_step_1,
                R.string.tutorial_shapes_step_2,
                R.string.tutorial_shapes_step_3
            )
            CalcMode.DRAW -> listOf(
                R.string.tutorial_draw_step_1,
                R.string.tutorial_draw_step_2,
                R.string.tutorial_draw_step_3
            )
            CalcMode.PINS -> listOf(
                R.string.tutorial_pins_step_1,
                R.string.tutorial_pins_step_2,
                R.string.tutorial_pins_step_3
            )
        }
    }

    val cloudSteps = remember {
        listOf(
            R.string.tutorial_save_step_1,
            R.string.tutorial_save_step_2,
            R.string.tutorial_save_step_3
        )
    }

    val pdfSteps = remember {
        listOf(
            R.string.tutorial_pdf_step_1,
            R.string.tutorial_pdf_step_2,
            R.string.tutorial_pdf_step_3
        )
    }

    val savedSteps = remember {
        listOf(
            R.string.tutorial_access_step_1,
            R.string.tutorial_access_step_2,
            R.string.tutorial_access_step_3
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = stringResource(id = R.string.menu_tutorial),
                        fontWeight = FontWeight.Bold
                    )
                },
                navigationIcon = {
                    IconButton(onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        onBackClick()
                    }) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                            contentDescription = stringResource(id = R.string.cd_back)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        }
    ) { paddingValues ->
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding()),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = 12.dp,
                bottom = 16.dp + navBottom
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Card 1: How to Calculate (Shapes / Draw / Pins switcher inside a single card)
            item(key = "card_calculate") {
                val isExpanded = expandedState[0] ?: true
                ExpandableTutorialCard(
                    title = stringResource(id = R.string.tutorial_calculate_title),
                    expanded = isExpanded,
                    onToggleExpand = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        expandedState[0] = !isExpanded
                    },
                    topControl = {
                        CalculateModeSwitcher(
                            selectedMode = selectedCalcMode,
                            onSelectMode = { mode ->
                                if (mode != selectedCalcMode) {
                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                    selectedCalcMode = mode
                                }
                            }
                        )
                    },
                    videoContent = {
                        val rawRes = when (selectedCalcMode) {
                            CalcMode.SHAPES -> R.raw.tutorial_shapes
                            CalcMode.DRAW -> R.raw.tutorial_draw
                            CalcMode.PINS -> R.raw.tutorial_pins
                        }
                        key(rawRes) {
                            TutorialVideoPlayer(
                                rawResId = rawRes,
                                isActive = isExpanded
                            )
                        }
                    },
                    stepsRes = calcSteps
                )
            }

            // Card 2: How to Save on Cloud
            item(key = "card_cloud") {
                val isExpanded = expandedState[1] ?: true
                ExpandableTutorialCard(
                    title = stringResource(id = R.string.tutorial_save_title),
                    expanded = isExpanded,
                    onToggleExpand = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        expandedState[1] = !isExpanded
                    },
                    videoContent = {
                        TutorialVideoPlayer(
                            rawResId = R.raw.tutorial_cloud_save,
                            isActive = isExpanded
                        )
                    },
                    stepsRes = cloudSteps
                )
            }

            // Card 3: How to Export PDF
            item(key = "card_pdf") {
                val isExpanded = expandedState[2] ?: true
                ExpandableTutorialCard(
                    title = stringResource(id = R.string.tutorial_pdf_title),
                    expanded = isExpanded,
                    onToggleExpand = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        expandedState[2] = !isExpanded
                    },
                    videoContent = {
                        TutorialVideoPlayer(
                            rawResId = R.raw.tutorial_export_pdf,
                            isActive = isExpanded
                        )
                    },
                    stepsRes = pdfSteps
                )
            }

            // Card 4: How to Access Saved Plots
            item(key = "card_saved") {
                val isExpanded = expandedState[3] ?: true
                ExpandableTutorialCard(
                    title = stringResource(id = R.string.tutorial_access_title),
                    expanded = isExpanded,
                    onToggleExpand = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        expandedState[3] = !isExpanded
                    },
                    videoContent = {
                        SavedPlotsTutorialAnimation()
                    },
                    stepsRes = savedSteps
                )
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun CalculateModeSwitcher(
    selectedMode: CalcMode,
    onSelectMode: (CalcMode) -> Unit
) {
    val options: List<Triple<CalcMode, ImageVector, String>> = listOf(
        Triple(CalcMode.SHAPES, Icons.Default.CropSquare, stringResource(id = R.string.label_shapes)),
        Triple(CalcMode.DRAW, Icons.Default.Draw, stringResource(id = R.string.label_draw)),
        Triple(CalcMode.PINS, Icons.Default.LocationOn, stringResource(id = R.string.label_pins))
    )

    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            options.forEach { (mode, icon, label) ->
                val selected = mode == selectedMode
                Surface(
                    onClick = { onSelectMode(mode) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (selected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0f)
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 9.dp, horizontal = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = icon,
                            contentDescription = label,
                            tint = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExpandableTutorialCard(
    title: String,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    topControl: (@Composable () -> Unit)? = null,
    videoContent: @Composable () -> Unit,
    stepsRes: List<Int>
) {
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        label = "chevron_rot"
    )

    Card(
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Minimal Header: Title + Expand/Collapse Chevron (no badge, no description)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_expand_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(chevronRotation)
                    )
                }
            }

            // Expandable Body
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    topControl?.invoke()

                    videoContent()

                    // Clean Numbered Steps Container
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        border = BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp)
                        ) {
                            stepsRes.forEachIndexed { idx, stepRes ->
                                Row(
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .padding(top = 1.dp)
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                    Text(
                                        text = stringResource(id = stepRes),
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.weight(1f)
                                    )
                                }

                                if (idx < stepsRes.lastIndex) {
                                    HorizontalDivider(
                                        modifier = Modifier.padding(vertical = 10.dp),
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
