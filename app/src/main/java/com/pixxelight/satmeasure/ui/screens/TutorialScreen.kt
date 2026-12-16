package com.pixxelight.satmeasure.ui.screens

import android.content.res.Configuration
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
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
import kotlinx.coroutines.launch

private data class TutorialSlide(
    val badgeRes: Int,
    val titleRes: Int,
    val subtitleRes: Int,
    val stepsRes: List<Int>
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun TutorialScreen(
    onBackClick: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

    val slides = listOf(
        TutorialSlide(
            badgeRes = R.string.tutorial_badge_method_1,
            titleRes = R.string.tutorial_pins_title,
            subtitleRes = R.string.tutorial_pins_subtitle,
            stepsRes = listOf(
                R.string.tutorial_pins_step_1,
                R.string.tutorial_pins_step_2,
                R.string.tutorial_pins_step_3
            )
        ),
        TutorialSlide(
            badgeRes = R.string.tutorial_badge_method_2,
            titleRes = R.string.tutorial_shapes_title,
            subtitleRes = R.string.tutorial_shapes_subtitle,
            stepsRes = listOf(
                R.string.tutorial_shapes_step_1,
                R.string.tutorial_shapes_step_2,
                R.string.tutorial_shapes_step_3
            )
        ),
        TutorialSlide(
            badgeRes = R.string.tutorial_badge_method_3,
            titleRes = R.string.tutorial_draw_title,
            subtitleRes = R.string.tutorial_draw_subtitle,
            stepsRes = listOf(
                R.string.tutorial_draw_step_1,
                R.string.tutorial_draw_step_2,
                R.string.tutorial_draw_step_3
            )
        ),
        TutorialSlide(
            badgeRes = R.string.tutorial_badge_cloud,
            titleRes = R.string.tutorial_save_title,
            subtitleRes = R.string.tutorial_save_subtitle,
            stepsRes = listOf(
                R.string.tutorial_save_step_1,
                R.string.tutorial_save_step_2,
                R.string.tutorial_save_step_3
            )
        ),
        TutorialSlide(
            badgeRes = R.string.tutorial_badge_pdf,
            titleRes = R.string.tutorial_pdf_title,
            subtitleRes = R.string.tutorial_pdf_subtitle,
            stepsRes = listOf(
                R.string.tutorial_pdf_step_1,
                R.string.tutorial_pdf_step_2,
                R.string.tutorial_pdf_step_3
            )
        ),
        TutorialSlide(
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

    val pagerState = rememberPagerState(pageCount = { slides.size })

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
                actions = {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.padding(end = 16.dp)
                    ) {
                        Text(
                            text = "${pagerState.currentPage + 1} / ${slides.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background
                )
            )
        },
        bottomBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Animated page indicator dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(slides.size) { idx ->
                        val isSelected = pagerState.currentPage == idx
                        val dotWidth by animateDpAsState(
                            targetValue = if (isSelected) 24.dp else 8.dp,
                            label = "dot_w"
                        )
                        Box(
                            modifier = Modifier
                                .height(8.dp)
                                .width(dotWidth)
                                .clip(CircleShape)
                                .background(
                                    if (isSelected) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outlineVariant
                                )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (pagerState.currentPage > 0) {
                        OutlinedButton(
                            onClick = {
                                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                }
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .weight(0.38f)
                                .height(50.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.action_previous),
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    val isLast = pagerState.currentPage == slides.lastIndex
                    Button(
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            if (isLast) {
                                onBackClick()
                            } else {
                                scope.launch {
                                    pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(if (pagerState.currentPage > 0) 0.62f else 1f)
                            .height(50.dp)
                    ) {
                        Text(
                            text = stringResource(
                                id = if (isLast) R.string.action_start_measuring else R.string.action_next
                            ),
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = if (isLast) Icons.Default.Check else Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) { page ->
            val slide = slides[page]
            val visualStage: @Composable (Modifier) -> Unit = { mod ->
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = mod
                ) {
                    when (page) {
                        0 -> PinsTutorialAnimation()
                        1 -> ShapesTutorialAnimation()
                        2 -> DrawTutorialAnimation()
                        3 -> CloudSaveTutorialAnimation()
                        4 -> ExportPdfTutorialAnimation()
                        else -> SavedPlotsTutorialAnimation()
                    }
                }
            }

            if (isLandscape) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 24.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    visualStage(
                        Modifier
                            .weight(0.48f)
                            .fillMaxHeight(0.92f)
                    )
                    TutorialSlideText(
                        slide = slide,
                        modifier = Modifier
                            .weight(0.52f)
                            .verticalScroll(rememberScrollState())
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    visualStage(
                        Modifier
                            .fillMaxWidth()
                            .height(248.dp)
                    )
                    TutorialSlideText(slide = slide, modifier = Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun TutorialSlideText(
    slide: TutorialSlide,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier) {
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.primaryContainer
        ) {
            Text(
                text = stringResource(id = slide.badgeRes),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = stringResource(id = slide.titleRes),
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onBackground
        )

        Spacer(modifier = Modifier.height(4.dp))

        Text(
            text = stringResource(id = slide.subtitleRes),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        Spacer(modifier = Modifier.height(16.dp))

        Surface(
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                slide.stepsRes.forEachIndexed { idx, stepRes ->
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(24.dp)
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
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}
