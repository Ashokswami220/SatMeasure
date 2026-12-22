package com.pixxelight.satmeasure.ui.screens

import android.content.Intent
import android.content.res.Configuration
import android.graphics.BlurMaskFilter
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBackIos
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.dimensionResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.net.toUri
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.remote.AppLegalConfig
import com.pixxelight.satmeasure.ui.settings.SettingsViewModel
import com.pixxelight.satmeasure.utils.HapticHelper

private val PIXXELIGHT_ORANGE = Color(0xFFED7338)

// Exact 5-row pixel-block wordmark matching the official Pixxelight website logo
private val PIXXELIGHT_GLYPHS: List<List<String>> = listOf(
    // P
    listOf("###.", "#..#", "###.", "#...", "#..."),
    // I
    listOf("#", "#", "#", "#", "#"),
    // X (orange)
    listOf("X...X", ".X.X.", "..X..", ".X.X.", "X...X"),
    // X (orange)
    listOf("X...X", ".X.X.", "..X..", ".X.X.", "X...X"),
    // E
    listOf("###", "#..", "###", "#..", "###"),
    // L
    listOf("#..", "#..", "#..", "#..", "###"),
    // I
    listOf("#", "#", "#", "#", "#"),
    // G
    listOf(".###", "#...", "#.##", "#..#", ".##."),
    // H
    listOf("#..#", "#..#", "####", "#..#", "#..#"),
    // T
    listOf("###", ".#.", ".#.", ".#.", ".#.")
)

private const val GLYPH_GAP_UNITS = 2.4f
private val PIXXELIGHT_TOTAL_UNITS: Float =
    PIXXELIGHT_GLYPHS.sumOf { it.first().length }.toFloat() +
        (PIXXELIGHT_GLYPHS.size - 1) * GLYPH_GAP_UNITS

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AboutUsScreen(
    onBackClick: () -> Unit,
    settingsViewModel: SettingsViewModel = hiltViewModel()
) {
    val context = LocalContext.current
    val settingsUiState by settingsViewModel.uiState.collectAsState()
    val legalConfig = settingsUiState.legalConfig

    val openLink = { url: String ->
        try {
            val intent = Intent(Intent.ACTION_VIEW, url.toUri())
            context.startActivity(intent)
        } catch (_: Exception) {
        }
    }

    Scaffold { paddingValues ->
        var pointerOffset by remember { mutableStateOf(Offset.Unspecified) }
        val primaryColor = MaterialTheme.colorScheme.primary
        val backgroundColor = MaterialTheme.colorScheme.background
        val configuration = LocalConfiguration.current
        val isLandscape = configuration.orientation == Configuration.ORIENTATION_LANDSCAPE

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            InteractiveBackground(
                pointerOffset = pointerOffset,
                onPointerChange = { pointerOffset = it },
                primaryColor = primaryColor
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                contentAlignment = Alignment.Center
            ) {
                GlassmorphicContainer(
                    isLandscape = isLandscape,
                    paddingValues = paddingValues,
                    backgroundColor = backgroundColor
                ) {
                    ProfileHeader(
                        onOrgClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            openLink(legalConfig.aboutWebsiteUrl)
                        }
                    )
                    SocialButtonsSection(
                        legalConfig = legalConfig,
                        openLink = openLink
                    )
                }
            }

            // Custom Circular Back Button
            IconButton(
                onClick = {
                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                    onBackClick()
                },
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(dimensionResource(id = R.dimen.text_lg))
                    .background(
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBackIos,
                    contentDescription = stringResource(id = R.string.cd_back),
                    modifier = Modifier.padding(start = dimensionResource(id = R.dimen.corner_sm))
                )
            }
        }
    }
}

@Composable
fun InteractiveBackground(
    pointerOffset: Offset,
    onPointerChange: (Offset) -> Unit,
    primaryColor: Color
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent(PointerEventPass.Initial)
                        val change = event.changes.firstOrNull()
                        if (change != null && change.pressed) {
                            onPointerChange(change.position)
                        } else {
                            onPointerChange(Offset.Unspecified)
                        }
                    }
                }
            }
            .drawBehind {
                val dotRadius = 0.8.dp.toPx()
                val spacing = 16.dp.toPx()
                val effectRadius = 150.dp.toPx()
                val baseAlpha = 0.15f
                val highlightAlpha = 0.8f

                val columns = (size.width / spacing).toInt() + 1
                val rows = (size.height / spacing).toInt() + 1

                for (i in 0..columns) {
                    for (j in 0..rows) {
                        val center = Offset(i * spacing, j * spacing)
                        val distance = if (pointerOffset.isSpecified) {
                            (center - pointerOffset).getDistance()
                        } else {
                            Float.MAX_VALUE
                        }

                        val factor = (1f - (distance / effectRadius)).coerceIn(0f, 1f)

                        val currentRadius = dotRadius + (factor * dotRadius * 1.5f)
                        val alpha = baseAlpha + (factor * (highlightAlpha - baseAlpha))

                        drawCircle(
                            color = primaryColor.copy(alpha = alpha),
                            radius = currentRadius,
                            center = center
                        )
                    }
                }
            }
    )
}

@Composable
fun GlassmorphicContainer(
    isLandscape: Boolean,
    paddingValues: PaddingValues,
    backgroundColor: Color,
    content: @Composable () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth(if (isLandscape) 0.5f else 1f)
            .padding(
                top = paddingValues.calculateTopPadding() + dimensionResource(id = R.dimen.text_lg),
                bottom = paddingValues.calculateBottomPadding() + dimensionResource(
                    id = R.dimen.icon_lg
                ),
                start = dimensionResource(id = R.dimen.text_lg),
                end = dimensionResource(id = R.dimen.text_lg)
            )
            .drawBehind {
                val paint = Paint().apply {
                    color = backgroundColor.copy(alpha = 0.85f)
                    asFrameworkPaint().maskFilter = BlurMaskFilter(
                        150f,
                        BlurMaskFilter.Blur.NORMAL
                    )
                }

                drawIntoCanvas { canvas ->
                    canvas.drawRoundRect(
                        left = 0f,
                        top = 0f,
                        right = size.width,
                        bottom = size.height,
                        radiusX = 100f,
                        radiusY = 100f,
                        paint = paint
                    )
                }
            }
            .padding(
                start = dimensionResource(id = R.dimen.text_xxxl),
                end = dimensionResource(id = R.dimen.text_xxxl),
                bottom = dimensionResource(id = R.dimen.text_xxxl),
                top = dimensionResource(id = R.dimen.text_xxxl)
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        content()
    }
}

@Composable
private fun PixxelightWordmark(
    modifier: Modifier = Modifier
) {
    val letterColor = MaterialTheme.colorScheme.onBackground
    Canvas(
        modifier = modifier
            .aspectRatio(PIXXELIGHT_TOTAL_UNITS / 5f)
            .semantics { contentDescription = "Pixxelight" }
    ) {
        val unit = minOf(size.width / PIXXELIGHT_TOTAL_UNITS, size.height / 5f)
        val totalW = PIXXELIGHT_TOTAL_UNITS * unit
        val totalH = 5f * unit
        val startX = (size.width - totalW) / 2f
        val startY = (size.height - totalH) / 2f
        // Slight overlap (0.5px) avoids hairline subpixel seams between adjacent blocks
        val blockSize = Size(unit + 0.5f, unit + 0.5f)

        var cursorX = startX
        for (glyph in PIXXELIGHT_GLYPHS) {
            val cols = glyph.first().length
            for (r in 0 until 5) {
                val row = glyph[r]
                for (c in 0 until cols) {
                    val ch = row[c]
                    if (ch != '.') {
                        drawRect(
                            color = if (ch == 'X') PIXXELIGHT_ORANGE else letterColor,
                            topLeft = Offset(cursorX + c * unit, startY + r * unit),
                            size = blockSize
                        )
                    }
                }
            }
            cursorX += (cols + GLYPH_GAP_UNITS) * unit
        }
    }
}

@Composable
fun ProfileHeader(
    onOrgClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = dimensionResource(id = R.dimen.spacing_xs))
            .padding(bottom = dimensionResource(id = R.dimen.icon_lg)),
        contentAlignment = Alignment.Center
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(end = 112.dp)
            ) {
                Text(
                    text = stringResource(id = R.string.developed_and),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = stringResource(id = R.string.designed_by),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(10.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .clickable(onClick = onOrgClick)
                        .padding(vertical = 2.dp)
                ) {
                    PixxelightWordmark(
                        modifier = Modifier.height(18.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(dimensionResource(id = R.dimen.dimen_100))
                    .align(Alignment.CenterEnd)
                    .clip(CircleShape)
                    .background(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        CircleShape
                    )
                    .border(
                        dimensionResource(id = R.dimen.spacing_xxs),
                        MaterialTheme.colorScheme.primary,
                        CircleShape
                    )
                    .clickable(onClick = onOrgClick),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = painterResource(R.drawable.pixxelight_logo),
                    contentDescription = "Pixxelight",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                )
            }
        }
    }
}

@Composable
fun SocialButtonsSection(
    legalConfig: AppLegalConfig,
    openLink: (String) -> Unit
) {
    val glassButtonColors = ButtonDefaults.outlinedButtonColors(
        containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.1f),
        contentColor = MaterialTheme.colorScheme.onSurface
    )
    val glassBorder = BorderStroke(
        width = dimensionResource(id = R.dimen.dimen_1),
        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)
    )

    // GitHub
    OutlinedButton(
        onClick = { openLink(legalConfig.aboutGithubUrl) },
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.icon_xl)),
        shape = CircleShape,
        colors = glassButtonColors,
        border = glassBorder
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(id = R.drawable.ic_github),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                stringResource(id = R.string.github), fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

    // Twitter (X)
    OutlinedButton(
        onClick = { openLink(legalConfig.aboutTwitterUrl) },
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.icon_xl)),
        shape = CircleShape,
        colors = glassButtonColors,
        border = glassBorder
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(id = R.drawable.ic_twitter_x),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                stringResource(id = R.string.twitter_x), fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

    // Instagram
    OutlinedButton(
        onClick = { openLink(legalConfig.aboutInstagramUrl) },
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.icon_xl)),
        shape = CircleShape,
        colors = glassButtonColors,
        border = glassBorder
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(id = R.drawable.ic_instagram),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                stringResource(id = R.string.instagram), fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

    // LinkedIn
    OutlinedButton(
        onClick = { openLink(legalConfig.aboutLinkedinUrl) },
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.icon_xl)),
        shape = CircleShape,
        colors = glassButtonColors,
        border = glassBorder
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                painter = painterResource(id = R.drawable.ic_linkedin),
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                stringResource(id = R.string.linkedin), fontSize = 16.sp,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.text_lg)))

    // Feedback (uses remote-configurable Feedback Email)
    OutlinedButton(
        onClick = {
            val mailUri =
                "mailto:${legalConfig.feedbackEmail}?subject=${Uri.encode("PinPlot Feedback")}"
            openLink(mailUri)
        },
        modifier = Modifier
            .fillMaxWidth()
            .height(dimensionResource(id = R.dimen.icon_xl)),
        shape = CircleShape,
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
            contentColor = MaterialTheme.colorScheme.primary
        ),
        border = BorderStroke(
            width = dimensionResource(id = R.dimen.dimen_1),
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Icon(
                imageVector = Icons.Rounded.Email,
                contentDescription = null,
                modifier = Modifier.align(Alignment.CenterStart)
            )
            Text(
                text = stringResource(id = R.string.send_feedback),
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.align(Alignment.Center)
            )
        }
    }

    Spacer(modifier = Modifier.height(dimensionResource(id = R.dimen.spacing_lg)))

    Text(
        text = stringResource(id = R.string.disclaimer_satellite_estimate),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth()
    )
}
