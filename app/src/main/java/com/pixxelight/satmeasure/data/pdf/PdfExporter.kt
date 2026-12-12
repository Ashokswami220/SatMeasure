package com.pixxelight.satmeasure.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import androidx.core.graphics.scale
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.LatLngBounds
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.data.model.PointData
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

    suspend fun generatePdf(
        context: Context,
        options: PdfExportOptions,
        areaMeters: Double,
        perimeterMeters: Double,
        points: List<PointData>,
        googleMap: GoogleMap?,
        bottomPaddingPx: Int = 0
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
                snapshotBitmap = snapshotBitmap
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

                // Wait briefly for satellite tiles to settle after camera move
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
        val cropSize = minOf(bitmap.width, visibleHeight)
        val startX = ((bitmap.width - cropSize) / 2).coerceAtLeast(0)
        val startY = ((visibleHeight - cropSize) / 2).coerceAtLeast(0)
        return Bitmap.createBitmap(bitmap, startX, startY, cropSize, cropSize)
    }

    private fun buildPdfDocument(
        context: Context,
        options: PdfExportOptions,
        areaMeters: Double,
        perimeterMeters: Double,
        points: List<PointData>,
        snapshotBitmap: Bitmap?
    ): File {
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4
        var currentPage = document.startPage(pageInfo)
        var canvas: Canvas = currentPage.canvas
        val paint = Paint().apply { isAntiAlias = true }

        var currentY = 50f

        fun checkPageBreak(requiredHeight: Float) {
            if (currentY + requiredHeight > 800f) {
                document.finishPage(currentPage)
                currentPage = document.startPage(pageInfo)
                canvas = currentPage.canvas
                currentY = 50f
            }
        }

        // Header
        paint.color = Color.BLACK
        paint.textSize = 24f
        paint.isFakeBoldText = true
        canvas.drawText("SatMeasure - Measurement Report", 50f, currentY, paint)
        currentY += 30f

        // Title & Date
        paint.textSize = 16f
        paint.isFakeBoldText = false
        if (options.name.isNotBlank()) {
            canvas.drawText("Name: ${options.name}", 50f, currentY, paint)
            currentY += 22f
        }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        canvas.drawText("Date: ${dateFormat.format(Date())}", 50f, currentY, paint)
        currentY += 35f

        // Perimeter
        paint.textSize = 14f
        if (options.includePerimeter) {
            checkPageBreak(120f)
            paint.isFakeBoldText = true
            canvas.drawText("--- Perimeter ---", 50f, currentY, paint)
            paint.isFakeBoldText = false
            currentY += 20f

            val km = perimeterMeters / 1000.0
            val feet = perimeterMeters * 3.28084
            val miles = perimeterMeters * 0.000621371

            canvas.drawText(
                String.format(Locale.getDefault(), "Meters: %.2f m", perimeterMeters),
                50f, currentY, paint
            )
            currentY += 20f
            canvas.drawText(
                String.format(Locale.getDefault(), "Kilometers: %.4f km", km),
                50f, currentY, paint
            )
            currentY += 20f
            canvas.drawText(
                String.format(Locale.getDefault(), "Feet: %.2f ft", feet),
                50f, currentY, paint
            )
            currentY += 20f
            canvas.drawText(
                String.format(Locale.getDefault(), "Miles: %.4f mi", miles),
                50f, currentY, paint
            )
            currentY += 30f
        }

        val areaSqFt = areaMeters * 10.7639
        val globalUnits =
            listOf(AreaUnit.SquareMeter, AreaUnit.SquareYard, AreaUnit.Acre, AreaUnit.Hectare)
        val bighaUnits = MeasurementConverter.getAllBighaUnits()
        val localUnits = MeasurementConverter.getOtherLocalUnits().map { it.second }

        fun printCategory(title: String, units: List<AreaUnit>) {
            val selectedInCat = units.filter { options.selectedUnits.contains(it) }
            if (selectedInCat.isNotEmpty()) {
                val headerHeight = 30f
                val itemsHeight = selectedInCat.size * 20f
                checkPageBreak(headerHeight + itemsHeight)

                paint.isFakeBoldText = true
                canvas.drawText("--- $title ---", 50f, currentY, paint)
                paint.isFakeBoldText = false
                currentY += 20f

                for (unit in selectedInCat) {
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
                    val str = String.format(Locale.getDefault(), "%s: %.4f", displayName, value)
                    canvas.drawText(str, 50f, currentY, paint)
                    currentY += 20f
                }
                currentY += 10f
            }
        }

        printCategory(context.getString(R.string.tab_global), globalUnits)
        printCategory(context.getString(R.string.tab_bigha), bighaUnits)
        printCategory(context.getString(R.string.tab_local_units), localUnits)

        // Map Snapshot
        if (snapshotBitmap != null) {
            val targetWidth = 400f
            val scale = targetWidth / snapshotBitmap.width
            val scaledWidth = (snapshotBitmap.width * scale).toInt().coerceAtLeast(1)
            val scaledHeight = (snapshotBitmap.height * scale).toInt().coerceAtLeast(1)

            checkPageBreak(scaledHeight + 30f)

            val scaledBitmap = snapshotBitmap.scale(scaledWidth, scaledHeight)
            val xPos = (595f - scaledWidth) / 2f
            canvas.drawBitmap(scaledBitmap, xPos, currentY, paint)
            currentY += scaledHeight + 30f
        }

        // Coordinates List
        if (options.includeCoordinates) {
            checkPageBreak(40f)
            paint.isFakeBoldText = true
            paint.textSize = 16f
            canvas.drawText("Coordinates (${points.size} points):", 50f, currentY, paint)
            paint.isFakeBoldText = false
            paint.textSize = 12f
            currentY += 20f

            points.forEachIndexed { i, pt ->
                checkPageBreak(15f)
                val coordinatesStr =
                    String.format(Locale.getDefault(), "P%d: %.6f, %.6f", i + 1, pt.lat, pt.lng)
                canvas.drawText(coordinatesStr, 50f, currentY, paint)
                currentY += 15f
            }
        }

        document.finishPage(currentPage)

        val safeName = options.name.trim().ifBlank { "measurement" }.replace(' ', '_')
        val file = File(context.cacheDir, "$safeName.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        return file
    }
}
