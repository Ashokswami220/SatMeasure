package com.pixxelight.satmeasure.data.pdf

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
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
        val pageWidth = 595
        val pageHeight = 842
        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create() // A4
        var currentPage = document.startPage(pageInfo)
        var canvas: Canvas = currentPage.canvas
        val paint = Paint().apply { isAntiAlias = true }

        val effectiveProfile = if (isPro) businessProfile else null
        val hasBusinessBranding = effectiveProfile != null && (
            effectiveProfile.agency.isNotBlank() ||
                effectiveProfile.name.isNotBlank() ||
                effectiveProfile.phone.isNotBlank() ||
                effectiveProfile.logoBase64.isNotBlank()
            )
        val brandedProfile = if (hasBusinessBranding) effectiveProfile else null
        val logoBitmap = decodeLogoBitmap(brandedProfile?.logoBase64)

        var currentY = 50f

        fun finishCurrentPageWithChrome() {
            if (!isPro) {
                drawFreeWatermarkAndFooter(canvas, appName, pageWidth, pageHeight)
            } else if (brandedProfile != null) {
                drawProFooter(canvas, brandedProfile, pageWidth, pageHeight)
            }
            document.finishPage(currentPage)
        }

        fun checkPageBreak(requiredHeight: Float) {
            if (currentY + requiredHeight > 785f) {
                finishCurrentPageWithChrome()
                currentPage = document.startPage(pageInfo)
                canvas = currentPage.canvas
                currentY = 50f
            }
        }

        // Pro Custom Business Header OR Standard Header
        if (brandedProfile != null) {
            val textStartX = if (logoBitmap != null) {
                val logoSize = 48f
                val destRect = RectF(50f, currentY - 12f, 50f + logoSize, currentY - 12f + logoSize)
                canvas.drawBitmap(logoBitmap, null, destRect, paint)
                50f + logoSize + 14f
            } else {
                50f
            }

            var headerTextY = currentY + 4f
            val headline = brandedProfile.agency.ifBlank { brandedProfile.name }
            if (headline.isNotBlank()) {
                paint.color = Color.rgb(11, 115, 64)
                paint.textSize = 20f
                paint.isFakeBoldText = true
                canvas.drawText(headline, textStartX, headerTextY, paint)
                headerTextY += 18f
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
                paint.color = Color.DKGRAY
                paint.textSize = 12f
                paint.isFakeBoldText = false
                canvas.drawText(subParts.joinToString("  •  "), textStartX, headerTextY, paint)
                headerTextY += 14f
            }

            val dividerY = maxOf(headerTextY + 6f, if (logoBitmap != null) currentY + 44f else headerTextY + 6f)
            paint.color = Color.LTGRAY
            paint.strokeWidth = 1f
            canvas.drawLine(50f, dividerY, pageWidth - 50f, dividerY, paint)

            currentY = dividerY + 26f
            paint.color = Color.BLACK
            paint.textSize = 19f
            paint.isFakeBoldText = true
            canvas.drawText("Land Measurement Report", 50f, currentY, paint)
            currentY += 26f
        } else {
            paint.color = Color.BLACK
            paint.textSize = 24f
            paint.isFakeBoldText = true
            val title = if (isPro) "Land Measurement Report" else "$appName - Measurement Report"
            canvas.drawText(title, 50f, currentY, paint)
            currentY += 30f
        }

        // Plot Name & Date
        paint.color = Color.BLACK
        paint.textSize = 15f
        paint.isFakeBoldText = false
        if (options.name.isNotBlank()) {
            canvas.drawText("Name: ${options.name}", 50f, currentY, paint)
            currentY += 22f
        }
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
        canvas.drawText("Date: ${dateFormat.format(Date())}", 50f, currentY, paint)
        currentY += 32f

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

                paint.color = Color.BLACK
                paint.textSize = 14f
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
            val xPos = (pageWidth - scaledWidth) / 2f
            canvas.drawBitmap(scaledBitmap, xPos, currentY, paint)
            currentY += scaledHeight + 30f
        }

        // Coordinates List
        if (options.includeCoordinates) {
            checkPageBreak(40f)
            paint.color = Color.BLACK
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

        finishCurrentPageWithChrome()

        val safeName = options.name.trim().ifBlank { "measurement" }.replace(' ', '_')
        val file = File(context.cacheDir, "$safeName.pdf")
        FileOutputStream(file).use { out ->
            document.writeTo(out)
        }
        document.close()

        return file
    }

    private fun drawFreeWatermarkAndFooter(
        canvas: Canvas,
        appName: String,
        pageWidth: Int,
        pageHeight: Int
    ) {
        // Subtle diagonal page-wide watermark (cannot be easily cropped out, still keeps text readable)
        val watermarkPaint = Paint().apply {
            isAntiAlias = true
            color = Color.argb(28, 15, 23, 42)
            textSize = 40f
            isFakeBoldText = true
            textAlign = Paint.Align.CENTER
        }
        canvas.save()
        canvas.rotate(-32f, pageWidth / 2f, pageHeight / 2f)
        canvas.drawText("Measured with $appName", pageWidth / 2f, pageHeight / 2f, watermarkPaint)
        canvas.restore()

        // Clean bottom footer branding
        val dividerPaint = Paint().apply {
            color = Color.argb(60, 15, 23, 42)
            strokeWidth = 0.8f
        }
        val footerY = pageHeight - 28f
        canvas.drawLine(50f, footerY - 14f, pageWidth - 50f, footerY - 14f, dividerPaint)

        val footerPaint = Paint().apply {
            isAntiAlias = true
            color = Color.argb(150, 51, 65, 85)
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(
            "Measured with $appName  •  satmeasure.pixxelight.com",
            pageWidth - 50f,
            footerY,
            footerPaint
        )
    }

    private fun drawProFooter(
        canvas: Canvas,
        profile: BusinessProfile,
        pageWidth: Int,
        pageHeight: Int
    ) {
        val parts = listOf(profile.agency, profile.name, profile.phone).filter { it.isNotBlank() }
        if (parts.isEmpty()) return

        val dividerPaint = Paint().apply {
            color = Color.argb(55, 15, 23, 42)
            strokeWidth = 0.8f
        }
        val footerY = pageHeight - 28f
        canvas.drawLine(50f, footerY - 14f, pageWidth - 50f, footerY - 14f, dividerPaint)

        val footerPaint = Paint().apply {
            isAntiAlias = true
            color = Color.argb(160, 51, 65, 85)
            textSize = 10f
            textAlign = Paint.Align.RIGHT
        }
        canvas.drawText(parts.joinToString("  •  "), pageWidth - 50f, footerY, footerPaint)
    }
}
