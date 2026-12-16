package com.pixxelight.satmeasure.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.ui.tutorial.CloudSaveTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.DrawTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.ExportPdfTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.PinsTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.SavedPlotsTutorialAnimation
import com.pixxelight.satmeasure.ui.tutorial.ShapesTutorialAnimation
import com.pixxelight.satmeasure.utils.HapticHelper

private data class TutorialCardItem(
    val id: Int,
    val badgeRes: Int,
    val titleRes: Int,
    val subtitleRes: Int,
    val stepsRes: List<Int>
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TutorialScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current

    val items = remember {
        listOf(
            TutorialCardItem(
                id = 0,
                badgeRes = R.string.tutorial_badge_method_1,
                titleRes = R.string.tutorial_pins_title,
                subtitleRes = R.string.tutorial_pins_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_pins_step_1,
                    R.string.tutorial_pins_step_2,
                    R.string.tutorial_pins_step_3
                )
            ),
            TutorialCardItem(
                id = 1,
                badgeRes = R.string.tutorial_badge_method_2,
                titleRes = R.string.tutorial_shapes_title,
                subtitleRes = R.string.tutorial_shapes_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_shapes_step_1,
                    R.string.tutorial_shapes_step_2,
                    R.string.tutorial_shapes_step_3
                )
            ),
            TutorialCardItem(
                id = 2,
                badgeRes = R.string.tutorial_badge_method_3,
                titleRes = R.string.tutorial_draw_title,
                subtitleRes = R.string.tutorial_draw_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_draw_step_1,
                    R.string.tutorial_draw_step_2,
                    R.string.tutorial_draw_step_3
                )
            ),
            TutorialCardItem(
                id = 3,
                badgeRes = R.string.tutorial_badge_cloud,
                titleRes = R.string.tutorial_save_title,
                subtitleRes = R.string.tutorial_save_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_save_step_1,
                    R.string.tutorial_save_step_2,
                    R.string.tutorial_save_step_3
                )
            ),
            TutorialCardItem(
                id = 4,
                badgeRes = R.string.tutorial_badge_pdf,
                titleRes = R.string.tutorial_pdf_title,
                subtitleRes = R.string.tutorial_pdf_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_pdf_step_1,
                    R.string.tutorial_pdf_step_2,
                    R.string.tutorial_pdf_step_3
                )
            ),
            TutorialCardItem(
                id = 5,
                badgeRes = R.string.tutorial_badge_saved,
                titleRes = R.string.tutorial_access_title,
                subtitleRes = R.string.tutorial_access_subtitle,
                stepsRes = listOf(
                    R.string.tutorial_access_step_1,
                    R.string.tutorial_access_step_2,
                    R.string.tutorial_access_step_3
                )
            )
        )
    }

    // All 6 cards start expanded by default; user can collapse/expand any card individually.
    val expandedState = remember {
        mutableStateMapOf<Int, Boolean>().apply {
            items.forEach { put(it.id, true) }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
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
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            itemsIndexed(items, key = { _, item -> item.id }) { index, item ->
                val isExpanded = expandedState[item.id] ?: true
                ExpandableTutorialCard(
                    item = item,
                    expanded = isExpanded,
                    onToggleExpand = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        expandedState[item.id] = !isExpanded
                    },
                    videoContent = {
                        when (index) {
                            0 -> PinsTutorialAnimation()
                            1 -> ShapesTutorialAnimation()
                            2 -> DrawTutorialAnimation()
                            3 -> CloudSaveTutorialAnimation()
                            4 -> ExportPdfTutorialAnimation()
                            else -> SavedPlotsTutorialAnimation()
                        }
                    }
                )
            }
            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

@Composable
private fun ExpandableTutorialCard(
    item: TutorialCardItem,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    videoContent: @Composable () -> Unit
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
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Card Header with Expand / Collapse button
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = stringResource(id = item.badgeRes),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(id = item.titleRes),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(id = item.subtitleRes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(onClick = onToggleExpand) {
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = stringResource(id = R.string.cd_expand_options),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.rotate(chevronRotation)
                    )
                }
            }

            // Expandable Body: Mini Live-UI Video Simulation + 3 Numbered Steps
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
                    videoContent()

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        item.stepsRes.forEachIndexed { idx, stepRes ->
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(20.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "${idx + 1}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                                Text(
                                    text = stringResource(id = stepRes),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
