package com.pixxelight.satmeasure.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.graphics.scale
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.model.PointData
import com.pixxelight.satmeasure.domain.model.BusinessProfile
import com.pixxelight.satmeasure.ui.components.dialogs.PdfExportOptions
import com.pixxelight.satmeasure.utils.AreaUnit
import com.pixxelight.satmeasure.utils.MeasurementConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume

class PdfExporter {

    private companion object {
        const val PAGE_WIDTH = 595
        const val PAGE_HEIGHT = 842
        const val MARGIN_X = 36f
        const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
        const val FOOTER_TOP_Y = 796f
        const val CONTENT_BOTTOM_LIMIT = 782f

        val COLOR_BRAND = Color.rgb(11, 115, 64)       // Deep survey emerald
        val COLOR_MINT_BG = Color.rgb(241, 248, 244)   // Soft sage/mint card fill
        val COLOR_MINT_BORDER = Color.rgb(203, 228, 214)
        val COLOR_INK = Color.rgb(15, 23, 42)          // Crisp dark slate
        val COLOR_MUTED = Color.rgb(71, 85, 105)       // Muted label slate
        val COLOR_SUBTLE = Color.rgb(100, 116, 139)    // Footer muted gray
        val COLOR_ROW_ALT = Color.rgb(248, 250, 252)   // Zebra table stripe
        val COLOR_BORDER = Color.rgb(226, 232, 240)    // Hairline card/table border
    }

    suspend fun generatePdf(
        context: Context,
        options: PdfExportOptions,
        areaMeters: Double,
        perimeterMeters: Double,
        points: List<PointData>,
        googleMap: GoogleMap?,
        bottomPaddingPx: Int = 0,
        isPro: Boolean = false,
        businessProfile: BusinessProfile? = null
    ): File {
        val snapshotBitmap = if (googleMap != null) {
            captureMapSnapshot(googleMap, points, bottomPaddingPx)
        } else {
            null
        }

        return withContext(Dispatchers.IO) {
            buildPdfDocument(
                context = context,
                options = options,
                areaMeters = areaMeters,
                perimeterMeters = perimeterMeters,
                points = points,
                snapshotBitmap = snapshotBitmap,
                isPro = isPro,
                businessProfile = businessProfile
            )
        }
    }

    /**
     * Captures a free native snapshot directly from the active [GoogleMap].
     * Temporarily frames the measured polygon, waits for tiles, snaps the rendered overlay
     * with pixel-exact alignment, and restores the user's previous camera position.
     */
    private suspend fun captureMapSnapshot(
        googleMap: GoogleMap,
        points: List<PointData>,
        bottomPaddingPx: Int
    ): Bitmap? = withContext(Dispatchers.Main) {
        val previousCamera = googleMap.cameraPosition
        try {
            if (points.size >= 2) {
                try {
                    val builder = LatLngBounds.Builder()
                    points.forEach { builder.include(LatLng(it.lat, it.lng)) }
                    googleMap.moveCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 100))
                } catch (_: Exception) {
                    val avgLat = points.map { it.lat }.average()
                    val avgLng = points.map { it.lng }.average()
                    googleMap.moveCamera(
                        CameraUpdateFactory.newLatLngZoom(LatLng(avgLat, avgLng), 16f)
                    )
                }

                withTimeoutOrNull(2500L) {
                    suspendCancellableCoroutine<Unit> { cont ->
                        googleMap.setOnMapLoadedCallback {
                            if (cont.isActive) cont.resume(Unit)
                        }
                    }
                }
                delay(150L)
            }

            val rawBitmap = withTimeoutOrNull(5000L) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    googleMap.snapshot { bmp ->
                        if (cont.isActive) cont.resume(bmp)
                    }
                }
            }

            rawBitmap?.let { cropVisibleMapArea(it, bottomPaddingPx) }
        } catch (_: Exception) {
            null
        } finally {
            try {
                googleMap.moveCamera(CameraUpdateFactory.newCameraPosition(previousCamera))
            } catch (_: Exception) {
            }
        }
    }

    private fun cropVisibleMapArea(bitmap: Bitmap, bottomPaddingPx: Int): Bitmap {
        val safeBottom = bottomPaddingPx.coerceIn(0, bitmap.height / 2)
        val visibleHeight = (bitmap.height - safeBottom).coerceAtLeast(1)
        // Wide 16:10 crop fits cleanly on Page 1 alongside summary cards and tables
        val targetRatio = 1.55f
        val cropWidth: Int
        val cropHeight: Int
        if (bitmap.width.toFloat() / visibleHeight > targetRatio) {
            cropHeight = visibleHeight
            cropWidth = (visibleHeight * targetRatio).toInt().coerceAtMost(bitmap.width)
        } else {
            cropWidth = bitmap.width
            cropHeight = (bitmap.width / targetRatio).toInt().coerceAtMost(visibleHeight)
        }
        val startX = ((bitmap.width - cropWidth) / 2).coerceAtLeast(0)
        val startY = ((visibleHeight - cropHeight) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(bitmap, startX, startY, cropWidth.coerceAtLeast(1), cropHeight.coerceAtLeast(1))
    }

    private fun decodeLogoBitmap(base64: String?): Bitmap? {
        if (base64.isNullOrBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (_: Exception) {
            null
        }
    }

    private fun buildPdfDocument(
        context: Context,
        options: PdfExportOptions,
        areaMeters: Double,
        perimeterMeters: Double,
        points: List<PointData>,
        snapshotBitmap: Bitmap?,
        isPro: Boolean,
        businessProfile: BusinessProfile?
    ): File {
        val appName = context.getString(R.string.app_name)
        val document = PdfDocument()

        val effectiveProfile = if (isPro) businessProfile else null
        val hasBusinessBranding = effectiveProfile != null && (
            effectiveProfile.agency.isNotBlank() ||
                effectiveProfile.name.isNotBlank() ||
                effectiveProfile.phone.isNotBlank() ||
                effectiveProfile.logoBase64.isNotBlank()
            )
        val brandedProfile = if (hasBusinessBranding) effectiveProfile else null
        val logoBitmap = decodeLogoBitmap(brandedProfile?.logoBase64)

        var pageNumber = 1
        var currentPage = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        var canvas: Canvas = currentPage.canvas
        var currentY = 0f

        fun finishCurrentPageWithChrome() {
            drawPageFooter(
                canvas = canvas,
                pageNumber = pageNumber,
                isPro = isPro,
                appName = appName,
                brandedProfile = brandedProfile
            )
            if (!isPro) {
                drawFreeWatermark(canvas, appName)
            }
            document.finishPage(currentPage)
        }

        fun ensureSpace(requiredHeight: Float) {
            if (currentY + requiredHeight > CONTENT_BOTTOM_LIMIT) {
                finishCurrentPageWithChrome()
                pageNumber += 1
                currentPage = document.startPage(
                    PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
                )
                canvas = currentPage.canvas
                // Top accent line on continuation pages
                val barPaint = Paint().apply { color = COLOR_BRAND }
                canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 4f, barPaint)
                currentY = 34f
            }
        }

        // ─── 1. MODERN HEADER BANNER ───
        currentY = drawReportHeader(
            canvas = canvas,
            appName = appName,
            isPro = isPro,
            brandedProfile = brandedProfile,
            logoBitmap = logoBitmap
        )

        // ─── 2. PLOT TITLE & METADATA STRIP ───
        val plotTitle = options.name.trim().ifBlank { "Measured Land Parcel" }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 15.5f
            isFakeBoldText = true
        }
        canvas.drawText(plotTitle, MARGIN_X, currentY, titlePaint)
        currentY += 16f

        val metaParts = buildList {
            if (points.isNotEmpty()) {
                add("${points.size} boundary points")
                val avgLat = points.map { it.lat }.average()
                val avgLng = points.map { it.lng }.average()
                add(String.format(Locale.US, "Center: %.5f, %.5f", avgLat, avgLng))
            }
        }
        if (metaParts.isNotEmpty()) {
            val metaPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 9.5f
            }
            canvas.drawText(metaParts.joinToString("   •   "), MARGIN_X, currentY, metaPaint)
            currentY += 16f
        } else {
            currentY += 6f
        }

        // ─── 3. STRUCTURED KPI SUMMARY CARDS (4 COLUMNS) ───
        val areaSqFt = areaMeters * 10.7639
        val primaryUnit = options.selectedUnits.firstOrNull { it is AreaUnit.Bigha }
            ?: options.selectedUnits.firstOrNull { it == AreaUnit.Acre }
            ?: AreaUnit.Acre

        val primaryLabel = when (primaryUnit) {
            is AreaUnit.Bigha -> "BIGHA (${context.getString(primaryUnit.state.displayNameResId).uppercase(Locale.US)})"
            else -> context.getString(primaryUnit.displayNameResId).uppercase(Locale.US)
        }
        val primaryValue = if (primaryUnit is AreaUnit.SquareMeter) {
            String.format(Locale.US, "%,.1f m²", areaMeters)
        } else {
            String.format(Locale.US, "%.2f", MeasurementConverter.convertArea(areaSqFt, primaryUnit))
        }
        val primarySub = when (primaryUnit) {
            is AreaUnit.Bigha -> {
                val bighaVal = MeasurementConverter.convertArea(areaSqFt, primaryUnit)
                val biswaVal = (bighaVal % 1.0) * 20.0
                String.format(Locale.US, "%d Bigha %.1f Biswa", bighaVal.toInt(), biswaVal)
            }

            else -> "Selected Primary"
        }

        val acreVal = MeasurementConverter.convertArea(areaSqFt, AreaUnit.Acre)
        val hectareVal = MeasurementConverter.convertArea(areaSqFt, AreaUnit.Hectare)
        val perimeterFeet = perimeterMeters * 3.28084

        data class SummaryCard(val label: String, val value: String, val sub: String, val accent: Boolean)
        val summaryCards = listOf(
            SummaryCard(primaryLabel, primaryValue, primarySub, true),
            SummaryCard(
                "ACRES",
                String.format(Locale.US, "%.3f", acreVal),
                String.format(Locale.US, "%.3f Hectare", hectareVal),
                false
            ),
            SummaryCard(
                "SQUARE METERS",
                String.format(Locale.US, "%,.1f", areaMeters),
                String.format(Locale.US, "%,.0f sq ft", areaSqFt),
                false
            ),
            SummaryCard(
                "PERIMETER",
                String.format(Locale.US, "%,.1f m", perimeterMeters),
                String.format(Locale.US, "%,.0f ft", perimeterFeet),
                false
            )
        )

        val cardGap = 8f
        val cardWidth = (CONTENT_WIDTH - cardGap * 3f) / 4f
        val cardHeight = 56f
        summaryCards.forEachIndexed { idx, card ->
            val left = MARGIN_X + idx * (cardWidth + cardGap)
            drawSummaryCard(
                canvas = canvas,
                rect = RectF(left, currentY, left + cardWidth, currentY + cardHeight),
                label = card.label,
                value = card.value,
                sub = card.sub,
                highlighted = card.accent
            )
        }
        currentY += cardHeight + 16f

        // ─── 4. FRAMED SATELLITE MAP SNAPSHOT ───
        if (snapshotBitmap != null) {
            val framePadding = 6f
            val maxImgWidth = CONTENT_WIDTH - framePadding * 2f
            val maxImgHeight = 232f
            val scale = minOf(maxImgWidth / snapshotBitmap.width, maxImgHeight / snapshotBitmap.height)
            val scaledW = (snapshotBitmap.width * scale).toInt().coerceAtLeast(1)
            val scaledH = (snapshotBitmap.height * scale).toInt().coerceAtLeast(1)
            val frameHeight = scaledH + framePadding * 2f + 16f

            ensureSpace(frameHeight + 12f)

            val frameRect = RectF(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + frameHeight)
            val frameBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
            val frameBorder = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
            canvas.drawRoundRect(frameRect, 10f, 10f, frameBg)
            canvas.drawRoundRect(frameRect, 10f, 10f, frameBorder)

            val scaledBitmap = snapshotBitmap.scale(scaledW, scaledH)
            val imgLeft = MARGIN_X + (CONTENT_WIDTH - scaledW) / 2f
            val imgTop = currentY + framePadding
            val imgRect = RectF(imgLeft, imgTop, imgLeft + scaledW, imgTop + scaledH)

            canvas.save()
            val clipPath = Path().apply { addRoundRect(imgRect, 6f, 6f, Path.Direction.CW) }
            canvas.clipPath(clipPath)
            canvas.drawBitmap(scaledBitmap, imgLeft, imgTop, Paint(Paint.ANTI_ALIAS_FLAG))
            canvas.restore()

            val captionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SUBTLE
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "Satellite imagery snapshot  •  Visual reference only (not a legal land survey)",
                PAGE_WIDTH / 2f,
                imgTop + scaledH + 13f,
                captionPaint
            )

            currentY += frameHeight + 16f
        }

        // ─── 5. STRUCTURED CONVERSION TABLES ───
        val globalUnits =
            listOf(AreaUnit.SquareMeter, AreaUnit.SquareYard, AreaUnit.Acre, AreaUnit.Hectare)
        val bighaUnits = MeasurementConverter.getAllBighaUnits()
        val localUnits = MeasurementConverter.getOtherLocalUnits().map { it.second }

        fun drawUnitTable(sectionTitle: String, rows: List<Pair<String, String>>) {
            if (rows.isEmpty()) return
            val headerH = 24f
            val rowH = 20f
            // Ensure header + at least 2 rows fit before starting section
            ensureSpace(headerH + rowH * minOf(rows.size, 2) + 14f)

            fun drawSectionHeader() {
                val hRect = RectF(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + headerH)
                canvas.drawRoundRect(hRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG })
                canvas.drawRoundRect(
                    hRect, 6f, 6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_MINT_BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                )
                val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND
                    textSize = 9.5f
                    isFakeBoldText = true
                }
                canvas.drawText(sectionTitle.uppercase(Locale.US), MARGIN_X + 10f, currentY + 15.5f, hPaint)
                currentY += headerH + 2f
            }

            drawSectionHeader()

            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 10.5f
            }
            val valPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 10.5f
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val altBg = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 0.6f
            }

            rows.forEachIndexed { idx, (label, value) ->
                if (currentY + rowH > CONTENT_BOTTOM_LIMIT) {
                    ensureSpace(headerH + rowH + 10f)
                    drawSectionHeader()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + rowH, altBg)
                }
                canvas.drawText(label, MARGIN_X + 10f, currentY + 14f, labelPaint)
                canvas.drawText(value, MARGIN_X + CONTENT_WIDTH - 10f, currentY + 14f, valPaint)
                canvas.drawLine(MARGIN_X, currentY + rowH, MARGIN_X + CONTENT_WIDTH, currentY + rowH, linePaint)
                currentY += rowH
            }
            currentY += 14f
        }

        fun formatAreaRows(units: List<AreaUnit>): List<Pair<String, String>> {
            return units.filter { options.selectedUnits.contains(it) }.map { unit ->
                val displayName = when (unit) {
                    is AreaUnit.Bigha -> "${context.getString(R.string.unit_bigha)} (${
                        context.getString(unit.state.displayNameResId)
                    })"

                    else -> context.getString(unit.displayNameResId)
                }
                val value = if (unit is AreaUnit.SquareMeter) {
                    areaMeters
                } else {
                    MeasurementConverter.convertArea(areaSqFt, unit)
                }
                displayName to String.format(Locale.US, "%,.4f", value)
            }
        }

        drawUnitTable(context.getString(R.string.tab_global), formatAreaRows(globalUnits))
        drawUnitTable(context.getString(R.string.tab_bigha), formatAreaRows(bighaUnits))
        drawUnitTable(context.getString(R.string.tab_local_units), formatAreaRows(localUnits))

        if (options.includePerimeter) {
            val perimeterRows = listOf(
                "Meters" to String.format(Locale.US, "%,.2f m", perimeterMeters),
                "Kilometers" to String.format(Locale.US, "%.4f km", perimeterMeters / 1000.0),
                "Feet" to String.format(Locale.US, "%,.2f ft", perimeterFeet),
                "Miles" to String.format(Locale.US, "%.4f mi", perimeterMeters * 0.000621371)
            )
            drawUnitTable("Perimeter Measurements", perimeterRows)
        }

        // ─── 6. COMPACT 2-COLUMN COORDINATES GRID ───
        if (options.includeCoordinates && points.isNotEmpty()) {
            val headerH = 24f
            val rowH = 18f
            val pairedRows = points.chunked(2)
            ensureSpace(headerH + rowH * minOf(pairedRows.size, 2) + 12f)

            fun drawCoordHeader() {
                val hRect = RectF(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + headerH)
                canvas.drawRoundRect(hRect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG })
                canvas.drawRoundRect(
                    hRect, 6f, 6f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_MINT_BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                )
                val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND
                    textSize = 9.5f
                    isFakeBoldText = true
                }
                canvas.drawText(
                    "BOUNDARY COORDINATES (${points.size} POINTS)",
                    MARGIN_X + 10f,
                    currentY + 15.5f,
                    hPaint
                )
                currentY += headerH + 2f
            }

            drawCoordHeader()

            val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 9.5f
            }
            val altBg = Paint().apply { color = COLOR_ROW_ALT }
            val halfW = CONTENT_WIDTH / 2f

            pairedRows.forEachIndexed { rowIdx, pair ->
                if (currentY + rowH > CONTENT_BOTTOM_LIMIT) {
                    ensureSpace(headerH + rowH + 8f)
                    drawCoordHeader()
                }
                if (rowIdx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + rowH, altBg)
                }
                val leftIdx = rowIdx * 2 + 1
                val leftPt = pair[0]
                canvas.drawText(
                    String.format(Locale.US, "P%d:  %.6f, %.6f", leftIdx, leftPt.lat, leftPt.lng),
                    MARGIN_X + 10f,
                    currentY + 13f,
                    coordPaint
                )
                if (pair.size > 1) {
                    val rightPt = pair[1]
                    canvas.drawText(
                        String.format(Locale.US, "P%d:  %.6f, %.6f", leftIdx + 1, rightPt.lat, rightPt.lng),
                        MARGIN_X + halfW + 10f,
                        currentY + 13f,
                        coordPaint
                    )
                }
                currentY += rowH
            }
        }

        finishCurrentPageWithChrome()

        val safeName = options.name.trim().ifBlank { "measurement" }.replace(' ', '_')
        val file = File(context.cacheDir, "$safeName.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        return file
    }

    private fun drawReportHeader(
        canvas: Canvas,
        appName: String,
        isPro: Boolean,
        brandedProfile: BusinessProfile?,
        logoBitmap: Bitmap?
    ): Float {
        // Full-width top emerald accent stripe
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 5f, Paint().apply { color = COLOR_BRAND })

        val topY = 24f
        val dateStr = SimpleDateFormat("dd MMM yyyy  •  hh:mm a", Locale.getDefault()).format(Date())

        // Right-aligned Report Badge + Date
        val badgeText = "MEASUREMENT REPORT"
        val badgeTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BRAND
            textSize = 8f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val badgeW = badgeTextPaint.measureText(badgeText) + 14f
        val badgeRect = RectF(PAGE_WIDTH - MARGIN_X - badgeW, topY, PAGE_WIDTH - MARGIN_X, topY + 16f)
        canvas.drawRoundRect(badgeRect, 8f, 8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG })
        canvas.drawText(badgeText, PAGE_WIDTH - MARGIN_X - 7f, topY + 11f, badgeTextPaint)

        val datePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 9f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(dateStr, PAGE_WIDTH - MARGIN_X, topY + 30f, datePaint)

        // Left side: Pro Custom Agency Branding OR Standard Header
        val bottomOfHeader: Float
        if (brandedProfile != null) {
            val textStartX = if (logoBitmap != null) {
                val logoSize = 46f
                val logoRect = RectF(MARGIN_X, topY, MARGIN_X + logoSize, topY + logoSize)
                canvas.save()
                val clip = Path().apply { addRoundRect(logoRect, 8f, 8f, Path.Direction.CW) }
                canvas.clipPath(clip)
                canvas.drawBitmap(logoBitmap, null, logoRect, Paint(Paint.ANTI_ALIAS_FLAG))
                canvas.restore()
                canvas.drawRoundRect(
                    logoRect, 8f, 8f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 0.8f
                    }
                )
                MARGIN_X + logoSize + 12f
            } else {
                MARGIN_X
            }

            var textY = topY + 17f
            val headline = brandedProfile.agency.ifBlank { brandedProfile.name }
            if (headline.isNotBlank()) {
                val agencyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND
                    textSize = 17f
                    isFakeBoldText = true
                }
                canvas.drawText(headline, textStartX, textY, agencyPaint)
                textY += 15f
            }

            val subParts = buildList {
                if (brandedProfile.agency.isNotBlank() && brandedProfile.name.isNotBlank()) {
                    add(brandedProfile.name)
                }
                if (brandedProfile.phone.isNotBlank()) {
                    add(brandedProfile.phone)
                }
            }
            if (subParts.isNotEmpty()) {
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 10f
                }
                canvas.drawText(subParts.joinToString("  •  "), textStartX, textY, subPaint)
                textY += 12f
            }

            bottomOfHeader = maxOf(textY + 4f, if (logoBitmap != null) topY + 52f else topY + 42f)
        } else {
            val headerTitle = if (isPro) "Land Measurement Report" else appName
            val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPro) COLOR_INK else COLOR_BRAND
                textSize = 20f
                isFakeBoldText = true
            }
            canvas.drawText(headerTitle, MARGIN_X, topY + 19f, brandPaint)

            if (!isPro) {
                val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 10f
                }
                canvas.drawText("Satellite Land Area Report", MARGIN_X, topY + 34f, subPaint)
            }
            bottomOfHeader = topY + 46f
        }

        // Clean hairline divider
        canvas.drawLine(
            MARGIN_X,
            bottomOfHeader,
            PAGE_WIDTH - MARGIN_X,
            bottomOfHeader,
            Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 1f
            }
        )

        return bottomOfHeader + 22f
    }

    private fun drawSummaryCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        highlighted: Boolean
    ) {
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) COLOR_MINT_BG else Color.WHITE
        }
        val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) COLOR_MINT_BORDER else COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = if (highlighted) 1.2f else 0.9f
        }
        canvas.drawRoundRect(rect, 8f, 8f, bgPaint)
        canvas.drawRoundRect(rect, 8f, 8f, borderPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) COLOR_BRAND else COLOR_SUBTLE
            textSize = 7.2f
            isFakeBoldText = true
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = if (highlighted) COLOR_BRAND else COLOR_INK
            textSize = 14f
            isFakeBoldText = true
        }
        val subPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 7.8f
        }

        val padX = 9f
        canvas.drawText(label.take(18), rect.left + padX, rect.top + 14f, labelPaint)
        canvas.drawText(value, rect.left + padX, rect.top + 33f, valuePaint)
        canvas.drawText(sub.take(22), rect.left + padX, rect.top + 47f, subPaint)
    }

    private fun drawFreeWatermark(canvas: Canvas, appName: String) {
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 15, 23, 42)
            textSize = 38f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-30f, PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f)
        canvas.drawText("Measured with $appName", PAGE_WIDTH / 2f, PAGE_HEIGHT / 2f, watermarkPaint)
        canvas.restore()
    }

    private fun drawPageFooter(
        canvas: Canvas,
        pageNumber: Int,
        isPro: Boolean,
        appName: String,
        brandedProfile: BusinessProfile?
    ) {
        canvas.drawLine(
            MARGIN_X,
            FOOTER_TOP_Y,
            PAGE_WIDTH - MARGIN_X,
            FOOTER_TOP_Y,
            Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 0.8f
            }
        )

        val leftPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_SUBTLE
            textSize = 8f
        }
        canvas.drawText(
            "Estimate only — not a legal land survey  •  Page $pageNumber",
            MARGIN_X,
            FOOTER_TOP_Y + 15f,
            leftPaint
        )

        val rightText = when {
            !isPro -> "Measured with $appName  •  satmeasure.pixxelight.com"
            brandedProfile != null -> listOf(
                brandedProfile.agency,
                brandedProfile.name,
                brandedProfile.phone
            ).filter { it.isNotBlank() }.joinToString("  •  ")

            else -> ""
        }
        if (rightText.isNotBlank()) {
            val rightPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (isPro) COLOR_MUTED else COLOR_BRAND
                textSize = 8f
                isFakeBoldText = !isPro
                textAlign = Paint.Align.RIGHT
            }
            canvas.drawText(rightText, PAGE_WIDTH - MARGIN_X, FOOTER_TOP_Y + 15f, rightPaint)
        }
    }
}
