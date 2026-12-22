package com.pixxelight.satmeasure.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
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
        const val MARGIN_X = 32f
        const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_X * 2f)
        const val FOOTER_TOP_Y = 804f
        const val CONTENT_BOTTOM_LIMIT = 790f

        // Replace with final Google Play Store URL once live
        const val APP_DOWNLOAD_URL = "https://pinplot.pixxelight.com/open"

        val COLOR_BRAND = Color.rgb(11, 115, 64)        // Deep survey emerald
        val COLOR_BRAND_DARK = Color.rgb(6, 78, 44)     // Rich dark emerald
        val COLOR_MINT_BG = Color.rgb(241, 248, 244)    // Soft sage tint
        val COLOR_MINT_BORDER = Color.rgb(198, 226, 211)
        val COLOR_INK = Color.rgb(15, 23, 42)           // Crisp charcoal ink
        val COLOR_MUTED = Color.rgb(71, 85, 105)        // Slate gray
        val COLOR_SUBTLE = Color.rgb(100, 116, 139)     // Footer muted
        val COLOR_ROW_ALT = Color.rgb(248, 250, 252)    // Subtle zebra stripe
        val COLOR_BORDER = Color.rgb(226, 232, 240)     // Hairline border
        val COLOR_SURFACE = Color.rgb(252, 253, 252)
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
     * Captures a high-resolution native snapshot directly from the active [GoogleMap].
     * Preserves full native pixel density (no downscaling) and crops cleanly to match
     * the tall Page 1 map showcase frame.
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
                    googleMap.moveCamera(CameraUpdateFactory.newLatLngBounds(builder.build(), 120))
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
                delay(180L)
            }

            val rawBitmap = withTimeoutOrNull(5000L) {
                suspendCancellableCoroutine<Bitmap?> { cont ->
                    googleMap.snapshot { bmp ->
                        if (cont.isActive) cont.resume(bmp)
                    }
                }
            }

            rawBitmap?.let { cropForFullPageMap(it, bottomPaddingPx) }
        } catch (_: Exception) {
            null
        } finally {
            try {
                googleMap.moveCamera(CameraUpdateFactory.newCameraPosition(previousCamera))
            } catch (_: Exception) {
            }
        }
    }

    /**
     * Keeps full native pixel resolution and matches the tall portrait aspect ratio
     * of Page 1's map frame (~0.84 width/height) so the satellite image stays razor-sharp.
     */
    private fun cropForFullPageMap(bitmap: Bitmap, bottomPaddingPx: Int): Bitmap {
        val safeBottom = bottomPaddingPx.coerceIn(0, bitmap.height / 2)
        val visibleHeight = (bitmap.height - safeBottom).coerceAtLeast(1)
        val targetAspect = 0.84f
        val currentAspect = bitmap.width.toFloat() / visibleHeight.toFloat()

        val cropW: Int
        val cropH: Int
        if (currentAspect > targetAspect) {
            cropH = visibleHeight
            cropW = (visibleHeight * targetAspect).toInt().coerceAtMost(bitmap.width)
        } else {
            cropW = bitmap.width
            cropH = (bitmap.width / targetAspect).toInt().coerceAtMost(visibleHeight)
        }

        val startX = ((bitmap.width - cropW) / 2).coerceAtLeast(0)
        val startY = ((visibleHeight - cropH) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(
            bitmap,
            startX,
            startY,
            cropW.coerceAtLeast(1),
            cropH.coerceAtLeast(1)
        )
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

        // Strip redundant closing vertex (when last == first) so PDF shows only unique corners
        val uniquePoints = if (points.size >= 4 && points.first() == points.last()) {
            points.dropLast(1)
        } else {
            points
        }

        val now = Date()
        val dateStr = SimpleDateFormat("dd MMM yyyy", Locale.getDefault()).format(now)
        val timeStr = SimpleDateFormat("hh:mm a", Locale.getDefault()).format(now)
        val plotName = options.name.trim().ifBlank { "Measured Land Parcel" }

        val effectiveProfile = if (isPro) businessProfile else null
        val hasBusinessBranding = effectiveProfile != null && (
            effectiveProfile.agency.isNotBlank() ||
                effectiveProfile.name.isNotBlank() ||
                effectiveProfile.phone.isNotBlank() ||
                effectiveProfile.logoBase64.isNotBlank()
            )
        val brandedProfile = if (hasBusinessBranding) effectiveProfile else null
        val logoBitmap = decodeLogoBitmap(brandedProfile?.logoBase64)
        val appIconBitmap = runCatching {
            ContextCompat.getDrawable(context, R.mipmap.ic_launcher)?.toBitmap(144, 144)
        }.getOrNull()

        val areaSqFt = areaMeters * 10.7639
        val primaryUnit = options.selectedUnits.firstOrNull { it is AreaUnit.Bigha }
            ?: options.selectedUnits.firstOrNull { it == AreaUnit.Acre }
            ?: AreaUnit.Acre
        val primaryTitle = when (primaryUnit) {
            is AreaUnit.Bigha -> "Bigha (${context.getString(primaryUnit.state.displayNameResId)})"
            else -> context.getString(primaryUnit.displayNameResId)
        }
        val primaryVal = if (primaryUnit is AreaUnit.SquareMeter) {
            String.format(Locale.US, "%,.1f m²", areaMeters)
        } else {
            String.format(Locale.US, "%.2f", MeasurementConverter.convertArea(areaSqFt, primaryUnit))
        }
        val primarySub = when (primaryUnit) {
            is AreaUnit.Bigha -> {
                val bigha = MeasurementConverter.convertArea(areaSqFt, primaryUnit)
                val biswa = (bigha % 1.0) * 20.0
                String.format(Locale.US, "%d Bigha %.1f Biswa", bigha.toInt(), biswa)
            }

            else -> "Primary Area"
        }
        val acreVal = MeasurementConverter.convertArea(areaSqFt, AreaUnit.Acre)
        val hectareVal = MeasurementConverter.convertArea(areaSqFt, AreaUnit.Hectare)
        val perimeterFeet = perimeterMeters * 3.28084

        // ═══════════════════════════════════════════════════════════════════════
        // PAGE 1: BRANDED HEADER + FULL-SIZE HIGH-QUALITY SATELLITE MAP & SUMMARY
        // ═══════════════════════════════════════════════════════════════════════
        var pageNumber = 1
        var currentPage = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        var canvas = currentPage.canvas

        val page1HeaderBottom = drawPage1Header(
            canvas = canvas,
            appName = appName,
            isPro = isPro,
            brandedProfile = brandedProfile,
            logoBitmap = logoBitmap ?: appIconBitmap,
            plotName = plotName,
            dateStr = dateStr,
            timeStr = timeStr
        )

        // Full-size high-quality map container filling the rest of Page 1 cleanly
        val mapCardTop = page1HeaderBottom + 14f
        val mapCardBottom = FOOTER_TOP_Y - 14f
        val mapCardRect = RectF(MARGIN_X, mapCardTop, MARGIN_X + CONTENT_WIDTH, mapCardBottom)

        // Outer elevated card frame
        canvas.drawRoundRect(
            mapCardRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            mapCardRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
        )

        // Calculation bar anchored cleanly at the bottom of the Page 1 map card
        val calcStripHeight = 72f
        val pad = 8f
        val imgRect = RectF(
            mapCardRect.left + pad,
            mapCardRect.top + pad,
            mapCardRect.right - pad,
            mapCardRect.bottom - calcStripHeight - pad
        )

        if (snapshotBitmap != null) {
            canvas.save()
            val clip = Path().apply { addRoundRect(imgRect, 10f, 10f, Path.Direction.CW) }
            canvas.clipPath(clip)

            // Draw full-resolution bitmap center-cropped into imgRect with filtering ON (crisp quality)
            val srcRect = computeCenterCropSrcRect(snapshotBitmap, imgRect.width() / imgRect.height())
            val bmpPaint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            canvas.drawBitmap(snapshotBitmap, srcRect, imgRect, bmpPaint)
            canvas.restore()

            // Subtle border around satellite photo
            canvas.drawRoundRect(
                imgRect, 10f, 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = Color.argb(60, 15, 23, 42)
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
            )

            // Crisp floating coordinate pill in top-left corner of satellite photo
            if (uniquePoints.isNotEmpty()) {
                val avgLat = uniquePoints.map { it.lat }.average()
                val avgLng = uniquePoints.map { it.lng }.average()
                val coordText = String.format(
                    Locale.US,
                    "%.5f° N, %.5f° E  •  %d pts",
                    avgLat,
                    avgLng,
                    uniquePoints.size
                )
                val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_INK
                    textSize = 9f
                    isFakeBoldText = true
                }
                val pillW = pillTextPaint.measureText(coordText) + 18f
                val pillRect = RectF(imgRect.left + 10f, imgRect.top + 10f, imgRect.left + 10f + pillW, imgRect.top + 30f)
                canvas.drawRoundRect(
                    pillRect, 10f, 10f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(230, 255, 255, 255) }
                )
                canvas.drawText(coordText, pillRect.left + 9f, pillRect.top + 13.5f, pillTextPaint)
            }
        } else {
            canvas.drawRoundRect(
                imgRect, 10f, 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG }
            )
            val emptyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 12f
                textAlign = Paint.Align.CENTER
            }
            canvas.drawText(
                "Map preview unavailable",
                imgRect.centerX(),
                imgRect.centerY(),
                emptyPaint
            )
        }

        // Headline Calculations Strip inside the bottom of Page 1's map card
        val stripTop = imgRect.bottom + 8f
        val stripRect = RectF(
            mapCardRect.left + pad,
            stripTop,
            mapCardRect.right - pad,
            mapCardRect.bottom - pad
        )
        drawPage1CalculationStrip(
            canvas = canvas,
            rect = stripRect,
            primaryTitle = primaryTitle,
            primaryVal = primaryVal,
            primarySub = primarySub,
            acreText = String.format(Locale.US, "%.3f ac", acreVal),
            hectareText = String.format(Locale.US, "%.3f ha", hectareVal),
            sqmText = String.format(Locale.US, "%,.1f m²", areaMeters),
            sqftText = String.format(Locale.US, "%,.0f sq ft", areaSqFt),
            perimeterM = String.format(Locale.US, "%,.1f m", perimeterMeters),
            perimeterFt = String.format(Locale.US, "%,.0f ft", perimeterFeet)
        )

        drawPageFooter(canvas, pageNumber, isPro, appName, brandedProfile)
        if (!isPro) drawFreeWatermark(canvas, appName)
        document.finishPage(currentPage)

        // ═══════════════════════════════════════════════════════════════════════
        // PAGE 2+: STRUCTURED MEASUREMENTS, CONVERSION TABLES & COORDINATES
        // ═══════════════════════════════════════════════════════════════════════
        fun startContinuationPage(): Float {
            pageNumber += 1
            currentPage = document.startPage(
                PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
            )
            canvas = currentPage.canvas
            return drawPage2Header(
                canvas = canvas,
                plotName = plotName,
                dateStr = dateStr,
                timeStr = timeStr,
                pageNumber = pageNumber,
                brandedProfile = brandedProfile,
                appName = appName,
                isPro = isPro
            )
        }

        fun finishContinuationPage() {
            drawPageFooter(canvas, pageNumber, isPro, appName, brandedProfile)
            if (!isPro) drawFreeWatermark(canvas, appName)
            document.finishPage(currentPage)
        }

        var currentY = startContinuationPage()

        fun ensureSpace(requiredHeight: Float) {
            if (currentY + requiredHeight > CONTENT_BOTTOM_LIMIT) {
                finishContinuationPage()
                currentY = startContinuationPage()
            }
        }

        // Top 4-Card Summary Strip on Page 2
        val cardGap = 8f
        val cardW = (CONTENT_WIDTH - cardGap * 3f) / 4f
        val cardH = 58f
        val kpis = listOf(
            Quad(primaryTitle.uppercase(Locale.US), primaryVal, primarySub, true),
            Quad("ACRES", String.format(Locale.US, "%.3f", acreVal), String.format(Locale.US, "%.3f Hectare", hectareVal), false),
            Quad("SQUARE METERS", String.format(Locale.US, "%,.1f", areaMeters), String.format(Locale.US, "%,.0f sq ft", areaSqFt), false),
            Quad("PERIMETER", String.format(Locale.US, "%,.1f m", perimeterMeters), String.format(Locale.US, "%,.0f ft", perimeterFeet), false)
        )
        kpis.forEachIndexed { i, kpi ->
            val left = MARGIN_X + i * (cardW + cardGap)
            drawKpiCard(
                canvas = canvas,
                rect = RectF(left, currentY, left + cardW, currentY + cardH),
                label = kpi.first,
                value = kpi.second,
                sub = kpi.third,
                highlighted = kpi.fourth
            )
        }
        currentY += cardH + 18f

        val globalUnits = MeasurementConverter.getGlobalUnits()
        val bighaUnits = MeasurementConverter.getAllBighaUnits()
        val localUnits = MeasurementConverter.getOtherLocalUnits().map { it.second }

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

        val globalRows = formatAreaRows(globalUnits)
        val perimeterRows = if (options.includePerimeter) {
            listOf(
                "Meters" to String.format(Locale.US, "%,.2f m", perimeterMeters),
                "Kilometers" to String.format(Locale.US, "%.4f km", perimeterMeters / 1000.0),
                "Feet" to String.format(Locale.US, "%,.2f ft", perimeterFeet),
                "Yards" to String.format(Locale.US, "%,.2f yd", perimeterMeters * 1.0936133),
                "Miles" to String.format(Locale.US, "%.4f mi", perimeterMeters * 0.000621371)
            )
        } else {
            emptyList()
        }

        // Side-by-side 2-column cards for Global Units + Perimeter when both are present
        if (globalRows.isNotEmpty() && perimeterRows.isNotEmpty()) {
            val colGap = 12f
            val colW = (CONTENT_WIDTH - colGap) / 2f
            val maxRows = maxOf(globalRows.size, perimeterRows.size)
            val blockH = 28f + maxRows * 22f + 6f
            ensureSpace(blockH + 14f)

            drawCardTable(
                canvas = canvas,
                left = MARGIN_X,
                top = currentY,
                width = colW,
                title = context.getString(R.string.tab_global),
                rows = globalRows
            )
            drawCardTable(
                canvas = canvas,
                left = MARGIN_X + colW + colGap,
                top = currentY,
                width = colW,
                title = "Perimeter",
                rows = perimeterRows
            )
            currentY += blockH + 14f
        } else {
            if (globalRows.isNotEmpty()) {
                val h = 28f + globalRows.size * 22f + 6f
                ensureSpace(h + 14f)
                drawCardTable(canvas, MARGIN_X, currentY, CONTENT_WIDTH, context.getString(R.string.tab_global), globalRows)
                currentY += h + 14f
            }
            if (perimeterRows.isNotEmpty()) {
                val h = 28f + perimeterRows.size * 22f + 6f
                ensureSpace(h + 14f)
                drawCardTable(canvas, MARGIN_X, currentY, CONTENT_WIDTH, "Perimeter", perimeterRows)
                currentY += h + 14f
            }
        }

        // Multi-column table helper for larger lists (State Bigha, Local Units)
        fun drawTwoColumnGridTable(title: String, rows: List<Pair<String, String>>) {
            if (rows.isEmpty()) return
            val paired = rows.chunked(2)
            val headerH = 24f
            val rowH = 19.5f
            ensureSpace(headerH + rowH * minOf(paired.size, 2) + 12f)

            fun drawHeaderBand() {
                val hRect = RectF(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + headerH)
                canvas.drawRoundRect(hRect, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG })
                canvas.drawRoundRect(
                    hRect, 7f, 7f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_MINT_BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                )
                val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND
                    textSize = 9.5f
                    isFakeBoldText = true
                }
                canvas.drawText(title.uppercase(Locale.US), MARGIN_X + 12f, currentY + 16.5f, hPaint)
                currentY += headerH + 2f
            }

            drawHeaderBand()

            val halfW = CONTENT_WIDTH / 2f
            val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; textSize = 9.8f }
            val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 10f
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
            val altBg = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }

            paired.forEachIndexed { idx, pair ->
                if (currentY + rowH > CONTENT_BOTTOM_LIMIT) {
                    ensureSpace(headerH + rowH + 10f)
                    drawHeaderBand()
                }
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + rowH, altBg)
                }

                // Left cell
                canvas.drawText(pair[0].first, MARGIN_X + 12f, currentY + 14.5f, labelPaint)
                canvas.drawText(pair[0].second, MARGIN_X + halfW - 14f, currentY + 14.5f, valuePaint)

                // Center vertical divider
                canvas.drawLine(MARGIN_X + halfW, currentY + 3f, MARGIN_X + halfW, currentY + rowH - 3f, linePaint)

                // Right cell
                if (pair.size > 1) {
                    canvas.drawText(pair[1].first, MARGIN_X + halfW + 12f, currentY + 14.5f, labelPaint)
                    canvas.drawText(pair[1].second, MARGIN_X + CONTENT_WIDTH - 12f, currentY + 14.5f, valuePaint)
                }

                canvas.drawLine(MARGIN_X, currentY + rowH, MARGIN_X + CONTENT_WIDTH, currentY + rowH, linePaint)
                currentY += rowH
            }
            currentY += 11f
        }

        drawTwoColumnGridTable(context.getString(R.string.tab_bigha), formatAreaRows(bighaUnits))
        drawTwoColumnGridTable(context.getString(R.string.tab_local_units), formatAreaRows(localUnits))

        // Boundary Coordinates Section (2-column pill-badged grid)
        if (options.includeCoordinates && uniquePoints.isNotEmpty()) {
            val headerH = 24f
            val rowH = 19.5f
            val paired = uniquePoints.chunked(2)
            ensureSpace(headerH + rowH * minOf(paired.size, 2) + 12f)

            fun drawCoordHeader() {
                val hRect = RectF(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + headerH)
                canvas.drawRoundRect(hRect, 7f, 7f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG })
                canvas.drawRoundRect(
                    hRect, 7f, 7f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_MINT_BORDER
                        style = Paint.Style.STROKE
                        strokeWidth = 0.9f
                    }
                )
                val hPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND
                    textSize = 9.5f
                    isFakeBoldText = true
                }
                canvas.drawText(
                    "BOUNDARY COORDINATES (${uniquePoints.size} VERTICES)",
                    MARGIN_X + 12f,
                    currentY + 15.5f,
                    hPaint
                )
                currentY += headerH + 2f
            }

            drawCoordHeader()

            val halfW = CONTENT_WIDTH / 2f
            val badgeBg = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG }
            val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BRAND
                textSize = 8f
                isFakeBoldText = true
                textAlign = Paint.Align.CENTER
            }
            val coordPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 9.2f
                typeface = Typeface.MONOSPACE
            }
            val altBg = Paint().apply { color = COLOR_ROW_ALT }
            val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }

            paired.forEachIndexed { rIdx, pair ->
                if (currentY + rowH > CONTENT_BOTTOM_LIMIT) {
                    ensureSpace(headerH + rowH + 8f)
                    drawCoordHeader()
                }
                if (rIdx % 2 == 1) {
                    canvas.drawRect(MARGIN_X, currentY, MARGIN_X + CONTENT_WIDTH, currentY + rowH, altBg)
                }

                val leftNum = rIdx * 2 + 1
                val bLeft = RectF(MARGIN_X + 10f, currentY + 4f, MARGIN_X + 34f, currentY + 17f)
                canvas.drawRoundRect(bLeft, 4f, 4f, badgeBg)
                canvas.drawText("P$leftNum", bLeft.centerX(), currentY + 13.5f, badgeText)
                canvas.drawText(
                    String.format(Locale.US, "%.6f, %.6f", pair[0].lat, pair[0].lng),
                    bLeft.right + 8f,
                    currentY + 14f,
                    coordPaint
                )

                if (pair.size > 1) {
                    val rightNum = leftNum + 1
                    val bRight = RectF(MARGIN_X + halfW + 10f, currentY + 4f, MARGIN_X + halfW + 34f, currentY + 17f)
                    canvas.drawRoundRect(bRight, 4f, 4f, badgeBg)
                    canvas.drawText("P$rightNum", bRight.centerX(), currentY + 13.5f, badgeText)
                    canvas.drawText(
                        String.format(Locale.US, "%.6f, %.6f", pair[1].lat, pair[1].lng),
                        bRight.right + 8f,
                        currentY + 14f,
                        coordPaint
                    )
                }

                canvas.drawLine(MARGIN_X, currentY + rowH, MARGIN_X + CONTENT_WIDTH, currentY + rowH, linePaint)
                currentY += rowH
            }
        }

        finishContinuationPage()

        // ═══════════════════════════════════════════════════════════════════════
        // EXTRA FINAL PAGE (PAGE 3): APP PROMO CARD (~38% PAGE HEIGHT)
        // "Want to create / Just Scan it" + QR Scanner + App Logo + Download Now
        // ═══════════════════════════════════════════════════════════════════════
        pageNumber += 1
        currentPage = document.startPage(
            PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pageNumber).create()
        )
        canvas = currentPage.canvas
        drawAppPromoPage(
            canvas = canvas,
            appName = appName,
            appIconBitmap = appIconBitmap,
            pageNumber = pageNumber,
            isPro = isPro,
            brandedProfile = brandedProfile
        )
        document.finishPage(currentPage)

        val safeName = options.name.trim().ifBlank { "measurement" }.replace(' ', '_')
        val file = File(context.cacheDir, "$safeName.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        return file
    }

    private fun drawPage1Header(
        canvas: Canvas,
        appName: String,
        isPro: Boolean,
        brandedProfile: BusinessProfile?,
        logoBitmap: Bitmap?,
        plotName: String,
        dateStr: String,
        timeStr: String
    ): Float {
        // Rich top emerald banner strip
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 6f, Paint().apply { color = COLOR_BRAND })

        val topY = 22f
        val headerCardHeight = 84f
        val headerRect = RectF(MARGIN_X, topY, MARGIN_X + CONTENT_WIDTH, topY + headerCardHeight)

        // Subtle tinted header card
        canvas.drawRoundRect(
            headerRect, 12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE }
        )
        canvas.drawRoundRect(
            headerRect, 12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1f
            }
        )

        // ─── LEFT SIDE: LOGO + BRAND NAME + PERSON NAME + PHONE ───
        val innerPad = 14f
        var leftX = headerRect.left + innerPad

        if (logoBitmap != null) {
            val logoSize = 56f
            val logoTop = headerRect.top + (headerCardHeight - logoSize) / 2f
            val logoRect = RectF(leftX, logoTop, leftX + logoSize, logoTop + logoSize)
            canvas.save()
            val clip = Path().apply { addRoundRect(logoRect, 10f, 10f, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(
                logoBitmap,
                null,
                logoRect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
            canvas.drawRoundRect(
                logoRect, 10f, 10f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BORDER
                    style = Paint.Style.STROKE
                    strokeWidth = 0.8f
                }
            )
            leftX += logoSize + 14f
        }

        if (brandedProfile != null) {
            val brandTitle = brandedProfile.agency.ifBlank { appName }
            val personName = brandedProfile.name
            val phone = brandedProfile.phone

            var textY = headerRect.top + 28f
            canvas.drawText(
                brandTitle.take(30),
                leftX,
                textY,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND_DARK
                    textSize = 17f
                    isFakeBoldText = true
                }
            )
            textY += 18f

            if (personName.isNotBlank()) {
                canvas.drawText(
                    personName.take(34),
                    leftX,
                    textY,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_INK
                        textSize = 11.5f
                        isFakeBoldText = true
                    }
                )
                textY += 16f
            }

            if (phone.isNotBlank()) {
                canvas.drawText(
                    phone.take(28),
                    leftX,
                    textY,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = COLOR_MUTED
                        textSize = 10.5f
                    }
                )
            }
        } else {
            val brandTitle = if (isPro) "Land Measurement Report" else appName
            canvas.drawText(
                brandTitle,
                leftX,
                headerRect.top + 36f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_BRAND_DARK
                    textSize = 19f
                    isFakeBoldText = true
                }
            )
            canvas.drawText(
                if (isPro) "Satellite Area Survey" else "Satellite Land Area Measurement",
                leftX,
                headerRect.top + 54f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = COLOR_MUTED
                    textSize = 10.5f
                }
            )
        }

        // ─── RIGHT SIDE: JUST FILE NAME, DATE, TIME ───
        val rightX = headerRect.right - innerPad
        val dividerX = headerRect.right - 188f
        canvas.drawLine(
            dividerX,
            headerRect.top + 14f,
            dividerX,
            headerRect.bottom - 14f,
            Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 0.9f
            }
        )

        canvas.drawText(
            plotName.take(24),
            rightX,
            headerRect.top + 31f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 13.5f
                isFakeBoldText = true
                textAlign = Paint.Align.RIGHT
            }
        )

        canvas.drawText(
            dateStr,
            rightX,
            headerRect.top + 49f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 10f
                textAlign = Paint.Align.RIGHT
            }
        )

        canvas.drawText(
            timeStr,
            rightX,
            headerRect.top + 65f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SUBTLE
                textSize = 9.5f
                textAlign = Paint.Align.RIGHT
            }
        )

        return headerRect.bottom
    }

    private fun drawPage1CalculationStrip(
        canvas: Canvas,
        rect: RectF,
        primaryTitle: String,
        primaryVal: String,
        primarySub: String,
        acreText: String,
        hectareText: String,
        sqmText: String,
        sqftText: String,
        perimeterM: String,
        perimeterFt: String
    ) {
        val gap = 7f
        val colW = (rect.width() - gap * 3f) / 4f

        val items = listOf(
            Quad(primaryTitle.uppercase(Locale.US), primaryVal, primarySub, true),
            Quad("ACRES / HA", acreText, hectareText, false),
            Quad("AREA (M² / SQ FT)", sqmText, sqftText, false),
            Quad("PERIMETER", perimeterM, perimeterFt, false)
        )

        items.forEachIndexed { i, item ->
            val left = rect.left + i * (colW + gap)
            drawKpiCard(
                canvas = canvas,
                rect = RectF(left, rect.top, left + colW, rect.bottom),
                label = item.first,
                value = item.second,
                sub = item.third,
                highlighted = item.fourth
            )
        }
    }

    private fun drawPage2Header(
        canvas: Canvas,
        plotName: String,
        dateStr: String,
        timeStr: String,
        pageNumber: Int,
        brandedProfile: BusinessProfile?,
        appName: String,
        isPro: Boolean
    ): Float {
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 5f, Paint().apply { color = COLOR_BRAND })

        val topY = 24f
        val headerLabel = brandedProfile?.agency?.ifBlank { brandedProfile.name }
            ?: if (isPro) "Detailed Measurements" else "$appName  •  Detailed Measurements"

        canvas.drawText(
            headerLabel.uppercase(Locale.US),
            MARGIN_X,
            topY + 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BRAND
                textSize = 8.5f
                isFakeBoldText = true
            }
        )

        canvas.drawText(
            plotName,
            MARGIN_X,
            topY + 29f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 17f
                isFakeBoldText = true
            }
        )

        canvas.drawText(
            "$dateStr  •  $timeStr  •  Page $pageNumber",
            PAGE_WIDTH - MARGIN_X,
            topY + 26f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 9.5f
                textAlign = Paint.Align.RIGHT
            }
        )

        val lineY = topY + 40f
        canvas.drawLine(
            MARGIN_X,
            lineY,
            PAGE_WIDTH - MARGIN_X,
            lineY,
            Paint().apply {
                color = COLOR_BORDER
                strokeWidth = 1f
            }
        )
        return lineY + 16f
    }

    private fun drawKpiCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        highlighted: Boolean
    ) {
        canvas.drawRoundRect(
            rect, 9f, 9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (highlighted) COLOR_MINT_BG else COLOR_SURFACE
            }
        )
        canvas.drawRoundRect(
            rect, 9f, 9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (highlighted) COLOR_MINT_BORDER else COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = if (highlighted) 1.2f else 0.9f
            }
        )

        val padX = 9f
        canvas.drawText(
            label.take(18),
            rect.left + padX,
            rect.top + 15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (highlighted) COLOR_BRAND else COLOR_SUBTLE
                textSize = 7.2f
                isFakeBoldText = true
            }
        )
        canvas.drawText(
            value.take(14),
            rect.left + padX,
            rect.top + 35f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = if (highlighted) COLOR_BRAND_DARK else COLOR_INK
                textSize = 14.5f
                isFakeBoldText = true
            }
        )
        canvas.drawText(
            sub.take(22),
            rect.left + padX,
            rect.top + 50f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 8f
            }
        )
    }

    private fun drawCardTable(
        canvas: Canvas,
        left: Float,
        top: Float,
        width: Float,
        title: String,
        rows: List<Pair<String, String>>
    ) {
        val headerH = 26f
        val rowH = 22f
        val totalH = headerH + rows.size * rowH + 4f
        val cardRect = RectF(left, top, left + width, top + totalH)

        canvas.drawRoundRect(
            cardRect, 9f, 9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            cardRect, 9f, 9f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.9f
            }
        )

        // Header strip clipped to top rounded corners
        canvas.save()
        val cardClip = Path().apply { addRoundRect(cardRect, 9f, 9f, Path.Direction.CW) }
        canvas.clipPath(cardClip)
        canvas.drawRect(left, top, left + width, top + headerH, Paint().apply { color = COLOR_MINT_BG })
        canvas.drawText(
            title.uppercase(Locale.US),
            left + 12f,
            top + 16.5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BRAND
                textSize = 9f
                isFakeBoldText = true
            }
        )

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MUTED; textSize = 9.8f }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_INK
            textSize = 10f
            isFakeBoldText = true
            textAlign = Paint.Align.RIGHT
        }
        val altBg = Paint().apply { color = COLOR_ROW_ALT }
        val linePaint = Paint().apply { color = COLOR_BORDER; strokeWidth = 0.6f }

        var y = top + headerH
        rows.forEachIndexed { idx, (k, v) ->
            if (idx % 2 == 1) {
                canvas.drawRect(left, y, left + width, y + rowH, altBg)
            }
            canvas.drawText(k, left + 12f, y + 14.5f, labelPaint)
            canvas.drawText(v, left + width - 12f, y + 14.5f, valuePaint)
            if (idx < rows.lastIndex) {
                canvas.drawLine(left + 10f, y + rowH, left + width - 10f, y + rowH, linePaint)
            }
            y += rowH
        }
        canvas.restore()
    }

    private fun computeCenterCropSrcRect(bitmap: Bitmap, targetAspect: Float): android.graphics.Rect {
        val bw = bitmap.width
        val bh = bitmap.height
        val srcAspect = bw.toFloat() / bh.toFloat()
        return if (srcAspect > targetAspect) {
            val newW = (bh * targetAspect).toInt().coerceAtMost(bw)
            val left = (bw - newW) / 2
            android.graphics.Rect(left, 0, left + newW, bh)
        } else {
            val newH = (bw / targetAspect).toInt().coerceAtMost(bh)
            val top = (bh - newH) / 2
            android.graphics.Rect(0, top, bw, top + newH)
        }
    }

    private fun drawFreeWatermark(canvas: Canvas, appName: String) {
        val watermarkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(24, 15, 23, 42)
            textSize = 40f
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

        canvas.drawText(
            "Estimate only — not a legal land survey  •  Page $pageNumber",
            MARGIN_X,
            FOOTER_TOP_Y + 15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SUBTLE
                textSize = 8f
            }
        )

        val rightText = when {
            !isPro -> "Measured with $appName  •  pinplot.pixxelight.com"
            brandedProfile != null -> listOf(
                brandedProfile.agency,
                brandedProfile.name,
                brandedProfile.phone
            ).filter { it.isNotBlank() }.joinToString("  •  ")

            else -> ""
        }
        if (rightText.isNotBlank()) {
            canvas.drawText(
                rightText,
                PAGE_WIDTH - MARGIN_X,
                FOOTER_TOP_Y + 15f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = if (isPro) COLOR_MUTED else COLOR_BRAND
                    textSize = 8f
                    isFakeBoldText = !isPro
                    textAlign = Paint.Align.RIGHT
                }
            )
        }
    }

    private fun drawAppPromoPage(
        canvas: Canvas,
        appName: String,
        appIconBitmap: Bitmap?,
        pageNumber: Int,
        isPro: Boolean,
        brandedProfile: BusinessProfile?
    ) {
        // Subtle top emerald accent bar
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), 5f, Paint().apply { color = COLOR_BRAND })

        // Promo card occupying ~36% of the A4 page height (~304pt)
        val cardHeight = 304f
        val cardTop = 44f
        val cardRect = RectF(MARGIN_X, cardTop, MARGIN_X + CONTENT_WIDTH, cardTop + cardHeight)

        // Soft sage/mint showcase container
        canvas.drawRoundRect(
            cardRect, 18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_MINT_BG }
        )
        canvas.drawRoundRect(
            cardRect, 18f, 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MINT_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1.4f
            }
        )

        val pad = 26f
        val leftColX = cardRect.left + pad

        // ─── TOP HALF: "Want to create" / "Just Scan it" (Left) + QR Scanner (Right) ───
        canvas.drawText(
            "Want to create?",
            leftColX,
            cardRect.top + 64f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 26f
                isFakeBoldText = true
            }
        )

        canvas.drawText(
            "Just Scan it",
            leftColX,
            cardRect.top + 96f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BRAND
                textSize = 22f
                isFakeBoldText = true
            }
        )

        val descPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_MUTED
            textSize = 11f
        }
        canvas.drawText(
            "Measure any land plot from Google satellite view",
            leftColX,
            cardRect.top + 126f,
            descPaint
        )
        canvas.drawText(
            "in Bigha, Biswa, Acre & Sq.m — export clean PDFs.",
            leftColX,
            cardRect.top + 143f,
            descPaint
        )

        // Right-side QR Scanner Box
        val qrBoxSize = 136f
        val qrLeft = cardRect.right - pad - qrBoxSize
        val qrTop = cardRect.top + 26f
        val qrOuterRect = RectF(qrLeft, qrTop, qrLeft + qrBoxSize, qrTop + qrBoxSize)

        canvas.drawRoundRect(
            qrOuterRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
        )
        canvas.drawRoundRect(
            qrOuterRect, 14f, 14f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MINT_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 1.2f
            }
        )

        // Draw crisp decorative QR matrix (replace with real Play Store QR once link is ready)
        drawStylizedQrMatrix(
            canvas = canvas,
            rect = RectF(qrOuterRect.left + 14f, qrOuterRect.top + 14f, qrOuterRect.right - 14f, qrOuterRect.bottom - 14f)
        )

        // Caption below QR
        canvas.drawText(
            APP_DOWNLOAD_URL.removePrefix("https://"),
            qrOuterRect.centerX(),
            qrOuterRect.bottom + 15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_SUBTLE
                textSize = 8.5f
                textAlign = Paint.Align.CENTER
            }
        )

        // ─── DIVIDER BETWEEN TOP & BOTTOM ROW ───
        val dividerY = cardRect.bottom - 94f
        canvas.drawLine(
            cardRect.left + pad,
            dividerY,
            cardRect.right - pad,
            dividerY,
            Paint().apply {
                color = COLOR_MINT_BORDER
                strokeWidth = 1f
            }
        )

        // ─── BOTTOM ROW: APP LOGO (Left) + PLAY STORE "Download Now" BUTTON (Right) ───
        val rowCenterY = dividerY + (cardRect.bottom - dividerY) / 2f
        val iconSize = 46f
        val iconRect = RectF(leftColX, rowCenterY - iconSize / 2f, leftColX + iconSize, rowCenterY + iconSize / 2f)

        if (appIconBitmap != null) {
            canvas.save()
            val clip = Path().apply { addRoundRect(iconRect, 11f, 11f, Path.Direction.CW) }
            canvas.clipPath(clip)
            canvas.drawBitmap(
                appIconBitmap,
                null,
                iconRect,
                Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            )
            canvas.restore()
        } else {
            canvas.drawRoundRect(
                iconRect, 11f, 11f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRAND }
            )
        }

        val appNameX = iconRect.right + 14f
        canvas.drawText(
            appName,
            appNameX,
            rowCenterY - 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_INK
                textSize = 18f
                isFakeBoldText = true
            }
        )
        canvas.drawText(
            "by Pixxelight  •  Android App",
            appNameX,
            rowCenterY + 15f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_MUTED
                textSize = 10f
            }
        )

        // Sleek Google Play "Download Now" button on the right
        val btnW = 176f
        val btnH = 48f
        val btnRect = RectF(
            cardRect.right - pad - btnW,
            rowCenterY - btnH / 2f,
            cardRect.right - pad,
            rowCenterY + btnH / 2f
        )
        canvas.drawRoundRect(
            btnRect, 12f, 12f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(7, 17, 12) }
        )

        // 4-color Google Play triangle icon inside button
        drawPlayStoreIcon(
            canvas = canvas,
            left = btnRect.left + 16f,
            top = btnRect.top + 12f,
            size = 24f
        )

        val btnTextX = btnRect.left + 49f
        canvas.drawText(
            "GET IT ON GOOGLE PLAY",
            btnTextX,
            btnRect.top + 18f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(200, 255, 255, 255)
                textSize = 7.2f
                isFakeBoldText = true
            }
        )
        canvas.drawText(
            "Download Now",
            btnTextX,
            btnRect.top + 35f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                textSize = 14.5f
                isFakeBoldText = true
            }
        )

        drawPageFooter(canvas, pageNumber, isPro, appName, brandedProfile)
    }

    private fun drawStylizedQrMatrix(canvas: Canvas, rect: RectF) {
        val matrix = arrayOf(
            "111111101011001111111",
            "100000100110101000001",
            "101110101101001011101",
            "101110100011101011101",
            "101110101000101011101",
            "100000101101001000001",
            "111111101010101111111",
            "000000001101000000000",
            "110110110000011011010",
            "011001010000001100101",
            "101101100000010110110",
            "110010010000001001011",
            "011101100000011101100",
            "000000001011010010111",
            "111111100100101011001",
            "100000101110110100110",
            "101110100011001110101",
            "101110101001100101010",
            "101110101100111011101",
            "100000100110010100110",
            "111111101011101011011"
        )
        val n = matrix.size
        val cell = rect.width() / n
        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_INK }

        for (r in 0 until n) {
            for (c in 0 until n) {
                if (matrix[r][c] == '1') {
                    val l = rect.left + c * cell
                    val t = rect.top + r * cell
                    canvas.drawRoundRect(
                        RectF(l, t, l + cell * 0.92f, t + cell * 0.92f),
                        1.2f, 1.2f,
                        darkPaint
                    )
                }
            }
        }

        // Crisp center emerald square badge inside QR
        val badgeSize = rect.width() * 0.24f
        val cx = rect.centerX()
        val cy = rect.centerY()
        val badgeRect = RectF(cx - badgeSize / 2f, cy - badgeSize / 2f, cx + badgeSize / 2f, cy + badgeSize / 2f)
        canvas.drawRoundRect(badgeRect, 5f, 5f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRAND })
        canvas.drawCircle(cx, cy, badgeSize * 0.22f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE })
    }

    private fun drawPlayStoreIcon(canvas: Canvas, left: Float, top: Float, size: Float) {
        val midY = top + size / 2f
        val rightX = left + size * 0.92f
        val splitX = left + size * 0.56f

        // Green left triangle
        val greenPath = Path().apply {
            moveTo(left, top + 1f)
            lineTo(splitX, midY)
            lineTo(left, top + size - 1f)
            close()
        }
        canvas.drawPath(greenPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(52, 168, 83) })

        // Blue top wedge
        val bluePath = Path().apply {
            moveTo(left + 1f, top)
            lineTo(left + size * 0.72f, top + size * 0.34f)
            lineTo(splitX, midY)
            close()
        }
        canvas.drawPath(bluePath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(66, 133, 244) })

        // Red bottom wedge
        val redPath = Path().apply {
            moveTo(left + 1f, top + size)
            lineTo(splitX, midY)
            lineTo(left + size * 0.72f, top + size * 0.66f)
            close()
        }
        canvas.drawPath(redPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(234, 67, 53) })

        // Yellow right tip
        val yellowPath = Path().apply {
            moveTo(splitX, midY)
            lineTo(left + size * 0.72f, top + size * 0.34f)
            lineTo(rightX, midY)
            lineTo(left + size * 0.72f, top + size * 0.66f)
            close()
        }
        canvas.drawPath(yellowPath, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.rgb(251, 188, 4) })
    }

    private data class Quad<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
