package com.pixxelight.satmeasure.ui.saved

import android.content.Intent
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.material.icons.filled.ErrorOutline
import com.pixxelight.satmeasure.utils.GlobalToastManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.filled.ArrowBackIosNew
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.DpOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.model.MeasurementRecord
import com.pixxelight.satmeasure.data.model.PointData
import com.pixxelight.satmeasure.ui.components.dialogs.NoInternetDialog
import com.pixxelight.satmeasure.ui.map.MapViewModel
import com.pixxelight.satmeasure.utils.HapticHelper
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedScreen(
    onNavigateBack: () -> Unit,
    onNavigateToMap: () -> Unit,
    onOpenPaywall: () -> Unit = {},
    onOpenTutorial: () -> Unit = {},
    mapViewModel: MapViewModel,
    savedViewModel: SavedViewModel = hiltViewModel()
) {
    val savedMeasurements by savedViewModel.savedPlots.collectAsState()
    val entitlement by savedViewModel.entitlementState.collectAsState()

    LaunchedEffect(Unit) {
        mapViewModel.markSavedScreenVisited()
    }

    val context = LocalContext.current
    var showNoInternetDialog by remember { mutableStateOf(false) }
    var showPremiumMenu by remember { mutableStateOf(false) }
    val msgShareFailed = stringResource(id = R.string.error_deletion_request_failed)

    if (showNoInternetDialog) {
        NoInternetDialog(
            message = stringResource(id = R.string.dialog_text_no_internet_generic),
            onDismiss = { showNoInternetDialog = false }
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = stringResource(id = R.string.title_saved_measurements),
                                fontWeight = FontWeight.Bold
                            )
                            if (entitlement.isSignedIn && !entitlement.isPro) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant
                                ) {
                                    Text(
                                        text = stringResource(
                                            id = R.string.badge_free_slots,
                                            savedMeasurements.size,
                                            entitlement.freeCloudSaveLimit
                                        ),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    },
                    navigationIcon = {
                        IconButton(onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            onNavigateBack()
                        }) {
                            Icon(
                                imageVector = Icons.Default.ArrowBackIosNew,
                                contentDescription = stringResource(id = R.string.cd_back)
                            )
                        }
                    },
                    actions = {
                        if (entitlement.isPro) {
                            Box {
                                IconButton(
                                    onClick = {
                                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                        showPremiumMenu = true
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = "Premium",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(21.dp)
                                    )
                                }

                                DropdownMenu(
                                    expanded = showPremiumMenu,
                                    onDismissRequest = { showPremiumMenu = false },
                                    offset = DpOffset(x = (-8).dp, y = 4.dp),
                                    shape = RoundedCornerShape(18.dp),
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .width(236.dp)
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(7.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(17.dp)
                                            )
                                            Text(
                                                text = "Premium",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }

                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )

                                        val perks = listOf(
                                            R.string.premium_perk_ad_free,
                                            R.string.premium_perk_cloud,
                                            R.string.premium_perk_pdf,
                                            R.string.premium_perk_edit_share
                                        )
                                        perks.forEach { perkRes ->
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Check,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = stringResource(id = perkRes),
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 12.5.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }

                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                        )

                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clickable {
                                                    HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                                                    showPremiumMenu = false
                                                    onOpenPaywall()
                                                }
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = stringResource(id = R.string.action_manage_plan),
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                        titleContentColor = MaterialTheme.colorScheme.onBackground,
                        navigationIconContentColor = MaterialTheme.colorScheme.onBackground
                    )
                )
                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                )
            }
        }
    ) { paddingValues ->
        val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = paddingValues.calculateTopPadding())
                .background(MaterialTheme.colorScheme.background)
        ) {
            if (savedMeasurements.isEmpty()) {
                EmptySavedAreasState(
                    onOpenTutorial = {
                        HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                        onOpenTutorial()
                    },
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp, vertical = 24.dp)
                )
            } else {
                val sharePlotMessageTemplate = stringResource(id = R.string.share_plot_message)
                val fallbackPlotName = stringResource(id = R.string.default_unnamed_measurement)
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 14.dp,
                        bottom = 14.dp + navBottom
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(savedMeasurements, key = { it.id }) { record ->
                        val isPdfQuotaExhausted = !entitlement.isPro &&
                            entitlement.monthlyPdfCount >= entitlement.freeMonthlyPdfLimit
                        MeasurementCard(
                            record = record,
                            isPremium = entitlement.isPro,
                            isPdfLocked = isPdfQuotaExhausted,
                            onOpen = {
                                mapViewModel.loadRecordIntoMap(record, isEditable = false)
                                onNavigateToMap()
                            },
                            onExportPdf = {
                                mapViewModel.loadRecordForPdfExport(record)
                                onNavigateToMap()
                            },
                            onEdit = {
                                mapViewModel.loadRecordIntoMap(record, isEditable = true)
                                onNavigateToMap()
                            },
                            onShare = {
                                savedViewModel.createShareLink(
                                    record = record,
                                    onOffline = { showNoInternetDialog = true },
                                    onResult = { shareUrl, err ->
                                        if (shareUrl != null) {
                                            val plotName = record.name.ifBlank { fallbackPlotName }
                                            val sendIntent = Intent().apply {
                                                action = Intent.ACTION_SEND
                                                putExtra(
                                                    Intent.EXTRA_TEXT,
                                                    sharePlotMessageTemplate.format(plotName, shareUrl)
                                                )
                                                type = "text/plain"
                                            }
                                            context.startActivity(
                                                Intent.createChooser(sendIntent, null)
                                            )
                                        } else {
                                            GlobalToastManager.showToast(
                                                message = err ?: msgShareFailed,
                                                icon = Icons.Default.ErrorOutline
                                            )
                                        }
                                    }
                                )
                            },
                            onRequirePremium = {
                                onOpenPaywall()
                            },
                            onDelete = {
                                savedViewModel.deletePlot(record.id)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MeasurementCard(
    record: MeasurementRecord,
    isPremium: Boolean,
    isPdfLocked: Boolean,
    onOpen: () -> Unit,
    onExportPdf: () -> Unit,
    onEdit: () -> Unit,
    onShare: () -> Unit,
    onRequirePremium: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    var cardMenuExpanded by remember { mutableStateOf(false) }

    val formattedDate = remember(record.timestamp) {
        if (record.timestamp > 0L) {
            SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
                .format(Date(record.timestamp))
        } else {
            "—"
        }
    }
    val formattedArea = remember(record.areaSqMeters) {
        formatSavedArea(record.areaSqMeters)
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable {
                HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                onOpen()
            },
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
        ),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Rounded-square satellite thumbnail (or vector polygon preview fallback)
            PlotThumbnail(
                thumbnailBase64 = record.thumbnailBase64,
                points = record.points,
                modifier = Modifier.size(84.dp)
            )

            Spacer(modifier = Modifier.width(14.dp))

            // Middle: Name, Date & Time, Area
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = record.name.ifBlank { "Untitled Plot" },
                    style = MaterialTheme.typography.titleMedium,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Text(
                    text = stringResource(id = R.string.label_saved_date, formattedDate),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (record.points.isNotEmpty()) {
                    Text(
                        text = stringResource(id = R.string.label_saved_points, record.points.size),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                        maxLines = 1
                    )
                }

                Spacer(modifier = Modifier.height(2.dp))

                Text(
                    text = stringResource(id = R.string.label_saved_area, formattedArea),
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Right: 3-dot overflow menu (Edit, Share, Delete)
            Box(
                modifier = Modifier.align(Alignment.Top)
            ) {
                IconButton(
                    onClick = {
                        HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                        cardMenuExpanded = true
                    },
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = stringResource(id = R.string.cd_menu),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = cardMenuExpanded,
                    onDismissRequest = { cardMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.dialog_title_export_pdf)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.PictureAsPdf,
                                contentDescription = null
                            )
                        },
                        trailingIcon = if (isPdfLocked) {
                            {
                                Icon(
                                    imageVector = Icons.Outlined.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        } else {
                            null
                        },
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            cardMenuExpanded = false
                            onExportPdf()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.action_edit)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Edit,
                                contentDescription = null
                            )
                        },
                        trailingIcon = if (!isPremium) {
                            { PremiumLockBadge() }
                        } else {
                            null
                        },
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.MEDIUM)
                            cardMenuExpanded = false
                            if (isPremium) onEdit() else onRequirePremium()
                        }
                    )

                    DropdownMenuItem(
                        text = { Text(stringResource(id = R.string.action_share_plot)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Share,
                                contentDescription = null
                            )
                        },
                        trailingIcon = if (!isPremium) {
                            { PremiumLockBadge() }
                        } else {
                            null
                        },
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.LIGHT)
                            cardMenuExpanded = false
                            if (isPremium) onShare() else onRequirePremium()
                        }
                    )

                    HorizontalDivider(
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    )

                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(id = R.string.action_delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Outlined.Delete,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            HapticHelper.trigger(context, HapticHelper.Type.HEAVY)
                            cardMenuExpanded = false
                            onDelete()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun PlotThumbnail(
    thumbnailBase64: String,
    points: List<PointData>,
    modifier: Modifier = Modifier
) {
    val decodedBitmap = remember(thumbnailBase64) {
        if (thumbnailBase64.isBlank()) null
        else try {
            val bytes = Base64.decode(thumbnailBase64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    val shape = RoundedCornerShape(14.dp)
    val accentColor = MaterialTheme.colorScheme.primary

    Box(
        modifier = modifier
            .clip(shape)
            .background(Color(0xFF14211E)),
        contentAlignment = Alignment.Center
    ) {
        if (decodedBitmap != null) {
            Image(
                bitmap = decodedBitmap.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            // Crisp topographic vector polygon preview for older plots without a saved snapshot
            Canvas(modifier = Modifier.fillMaxSize()) {
                val gridColor = Color.White.copy(alpha = 0.08f)
                val step = size.width / 4f
                for (i in 1..3) {
                    val pos = step * i
                    drawLine(gridColor, Offset(pos, 0f), Offset(pos, size.height), strokeWidth = 1f)
                    drawLine(gridColor, Offset(0f, pos), Offset(size.width, pos), strokeWidth = 1f)
                }

                if (points.size >= 3) {
                    val minLat = points.minOf { it.lat }
                    val maxLat = points.maxOf { it.lat }
                    val minLng = points.minOf { it.lng }
                    val maxLng = points.maxOf { it.lng }

                    val latSpan = (maxLat - minLat).coerceAtLeast(1e-6)
                    val lngSpan = (maxLng - minLng).coerceAtLeast(1e-6)
                    val pad = size.minDimension * 0.18f
                    val drawW = size.width - pad * 2f
                    val drawH = size.height - pad * 2f
                    val scale = minOf(drawW / lngSpan, drawH / latSpan)
                    val offsetX = pad + (drawW - (lngSpan * scale).toFloat()) / 2f
                    val offsetY = pad + (drawH - (latSpan * scale).toFloat()) / 2f

                    val screenPts = points.map { pt ->
                        val x = offsetX + ((pt.lng - minLng) * scale).toFloat()
                        val y = offsetY + ((maxLat - pt.lat) * scale).toFloat()
                        Offset(x, y)
                    }

                    val path = Path().apply {
                        moveTo(screenPts.first().x, screenPts.first().y)
                        for (i in 1 until screenPts.size) {
                            lineTo(screenPts[i].x, screenPts[i].y)
                        }
                        close()
                    }

                    drawPath(
                        path = path,
                        color = accentColor.copy(alpha = 0.30f)
                    )
                    drawPath(
                        path = path,
                        color = Color(0xFF4ADE80),
                        style = Stroke(
                            width = 2.4.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )
                    screenPts.forEach { pt ->
                        drawCircle(
                            color = Color.White,
                            radius = 2.5.dp.toPx(),
                            center = pt
                        )
                    }
                }
            }
        }
    }
}

private fun formatSavedArea(areaSqMeters: Double): String {
    if (areaSqMeters <= 0.0) return "0 m²"
    val nf = NumberFormat.getNumberInstance(Locale.getDefault()).apply {
        maximumFractionDigits = if (areaSqMeters >= 100.0) 1 else 2
        minimumFractionDigits = 0
    }
    val acres = areaSqMeters / 4046.8564224
    return if (acres >= 0.1) {
        val acreStr = String.format(Locale.getDefault(), "%.2f", acres)
        "${nf.format(areaSqMeters)} m² · $acreStr ac"
    } else {
        "${nf.format(areaSqMeters)} m²"
    }
}

@Composable
private fun PremiumLockBadge() {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = MaterialTheme.colorScheme.primaryContainer
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.Lock,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(11.dp)
            )
            Text(
                text = "PRO",
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
        }
    }
}

@Composable
private fun EmptySavedAreasState(
    onOpenTutorial: () -> Unit,
    modifier: Modifier = Modifier
) {
    val primary = MaterialTheme.colorScheme.primary
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

    Column(
        modifier = modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        // Custom minimal satellite-plot + 4 pins + cloud sync illustration
        Box(
            modifier = Modifier.size(164.dp),
            contentAlignment = Alignment.Center
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Soft circular studio backdrop
                drawCircle(
                    color = surfaceVariant.copy(alpha = 0.55f),
                    radius = w * 0.44f,
                    center = Offset(w * 0.5f, h * 0.52f)
                )

                // Subtle map grid lines inside backdrop
                val gridStroke = Stroke(
                    width = 1.6f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                )
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.14f),
                    start = Offset(w * 0.16f, h * 0.42f),
                    end = Offset(w * 0.84f, h * 0.42f),
                    strokeWidth = 1.6f,
                    pathEffect = gridStroke.pathEffect
                )
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.14f),
                    start = Offset(w * 0.16f, h * 0.64f),
                    end = Offset(w * 0.84f, h * 0.64f),
                    strokeWidth = 1.6f,
                    pathEffect = gridStroke.pathEffect
                )
                drawLine(
                    color = onSurfaceVariant.copy(alpha = 0.14f),
                    start = Offset(w * 0.48f, h * 0.18f),
                    end = Offset(w * 0.48f, h * 0.86f),
                    strokeWidth = 1.6f,
                    pathEffect = gridStroke.pathEffect
                )

                // Land plot quadrilateral
                val p1 = Offset(w * 0.30f, h * 0.36f)
                val p2 = Offset(w * 0.72f, h * 0.28f)
                val p3 = Offset(w * 0.78f, h * 0.67f)
                val p4 = Offset(w * 0.24f, h * 0.72f)

                val plotPath = Path().apply {
                    moveTo(p1.x, p1.y)
                    lineTo(p2.x, p2.y)
                    lineTo(p3.x, p3.y)
                    lineTo(p4.x, p4.y)
                    close()
                }

                drawPath(
                    path = plotPath,
                    color = primary.copy(alpha = 0.20f)
                )
                drawPath(
                    path = plotPath,
                    color = primary,
                    style = Stroke(width = 4.2f)
                )

                // 4 corner survey pin dots
                listOf(p1, p2, p3, p4).forEach { pt ->
                    drawCircle(
                        color = secondaryContainer,
                        radius = 10f,
                        center = pt
                    )
                    drawCircle(
                        color = primary,
                        radius = 6f,
                        center = pt
                    )
                }

                // Floating cloud silhouette at top-right
                val cx = w * 0.73f
                val cy = h * 0.22f
                drawCircle(color = secondaryContainer, radius = 14f, center = Offset(cx - 10f, cy + 4f))
                drawCircle(color = secondaryContainer, radius = 18f, center = Offset(cx + 4f, cy - 2f))
                drawCircle(color = secondaryContainer, radius = 13f, center = Offset(cx + 18f, cy + 5f))
                drawCircle(color = primary, radius = 4.5f, center = Offset(cx + 4f, cy + 2f))
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        Text(
            text = stringResource(id = R.string.msg_no_saved_measurements),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = onSurface,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = stringResource(id = R.string.msg_dont_know_how_to_calculate),
            style = MaterialTheme.typography.bodyMedium,
            color = onSurfaceVariant,
            textAlign = TextAlign.Center
        )

        Spacer(modifier = Modifier.height(16.dp))

        FilledTonalButton(
            onClick = onOpenTutorial,
            shape = RoundedCornerShape(14.dp),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayCircleOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = stringResource(id = R.string.action_see_tutorial),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
