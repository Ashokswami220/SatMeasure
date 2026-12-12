package com.pixxelight.satmeasure.ui.map.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color.BLACK
import android.graphics.Color.WHITE
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.core.content.ContextCompat
import androidx.core.graphics.ColorUtils.setAlphaComponent
import androidx.core.graphics.createBitmap
import androidx.core.graphics.toColorInt
import com.google.android.gms.maps.model.LatLng
import com.google.maps.android.compose.MarkerState
import com.pixxelight.satmeasure.R
import com.pixxelight.satmeasure.domain.model.GeoPoint
import kotlin.math.ceil

fun GeoPoint.toLatLng(): LatLng = LatLng(latitude, longitude)

fun LatLng.toGeoPoint(): GeoPoint = GeoPoint(latitude, longitude)

@Composable
fun rememberUpdatedMarkerState(position: LatLng): MarkerState {
    return remember { MarkerState(position = position) }.apply {
        this.position = position
    }
}

fun createNumberedPinBitmap(context: Context, number: Int): Bitmap {
    val drawable =
        ContextCompat.getDrawable(context, R.drawable.ic_push_pin) ?: return createBitmap(1, 1)
    val scale = 0.75f
    val width = (drawable.intrinsicWidth * scale).toInt().coerceAtLeast(1)
    val height = (drawable.intrinsicHeight * scale).toInt().coerceAtLeast(1)
    val bitmap = createBitmap(width, height)
    val canvas = Canvas(bitmap)
    drawable.setBounds(0, 0, canvas.width, canvas.height)
    drawable.draw(canvas)

    val paint = Paint().apply {
        color = WHITE
        textSize = height * 0.40f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.DEFAULT_BOLD
        isAntiAlias = true
    }
    val xPos = (canvas.width / 2).toFloat()
    val yPos = (height * 0.35f) - ((paint.descent() + paint.ascent()) / 2)
    canvas.drawText(number.toString(), xPos, yPos, paint)

    return bitmap
}

fun createShapeNodeBitmap(): Bitmap {
    val size = 48
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        color = WHITE
        isAntiAlias = true
    }
    val shadowPaint = Paint().apply {
        color = BLACK
        isAntiAlias = true
        alpha = 100
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, shadowPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 6f, paint)
    return bitmap
}

fun createCenterNodeBitmap(): Bitmap {
    val size = 64
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        color = WHITE
        isAntiAlias = true
    }
    val shadowPaint = Paint().apply {
        color = BLACK
        isAntiAlias = true
        alpha = 100
    }
    val corePaint = Paint().apply {
        color = setAlphaComponent("#FF5252".toColorInt(), 255)
        isAntiAlias = true
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4f, shadowPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 6f, paint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 16f, corePaint)
    return bitmap
}

fun createRotateNodeBitmap(context: Context): Bitmap {
    val size = 56
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        color = setAlphaComponent("#2196F3".toColorInt(), 255)
        isAntiAlias = true
    }
    val shadowPaint = Paint().apply {
        color = BLACK
        isAntiAlias = true
        alpha = 80
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, shadowPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4f, paint)

    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_rotate)
    if (drawable != null) {
        val iconSize = 32
        val offset = (size - iconSize) / 2
        drawable.setBounds(offset, offset, offset + iconSize, offset + iconSize)
        drawable.draw(canvas)
    }
    return bitmap
}

fun createResizeNodeBitmap(context: Context): Bitmap {
    val size = 56
    val bitmap = createBitmap(size, size)
    val canvas = Canvas(bitmap)
    val paint = Paint().apply {
        color = setAlphaComponent("#4CAF50".toColorInt(), 255)
        isAntiAlias = true
    }
    val shadowPaint = Paint().apply {
        color = BLACK
        isAntiAlias = true
        alpha = 80
    }
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 2f, shadowPaint)
    canvas.drawCircle(size / 2f, size / 2f, size / 2f - 4f, paint)

    val drawable = ContextCompat.getDrawable(context, R.drawable.ic_resize)
    if (drawable != null) {
        val iconSize = 32
        val offset = (size - iconSize) / 2
        drawable.setBounds(offset, offset, offset + iconSize, offset + iconSize)
        drawable.draw(canvas)
    }
    return bitmap
}

/**
 * Renders a Google Maps-style highlighted red teardrop pin with the searched place name
 * drawn cleanly beneath it (bold red text + white halo for readability on satellite imagery).
 *
 * Returns Pair(bitmap, anchorY) where anchorY aligns the pin's sharp tip precisely to the LatLng.
 */
fun createSearchedPlacePinBitmap(context: Context, label: String): Pair<Bitmap, Float> {
    val density = context.resources.displayMetrics.density
    val displayLabel = if (label.length > 26) label.take(25) + "…" else label

    val pinRadius = 14f * density
    val pinHeight = 38f * density
    val topMargin = 4f * density
    val labelTopGap = 4f * density
    val sidePadding = 8f * density
    val bottomPadding = 6f * density

    val textSizePx = 13.5f * density
    val textFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#D93025".toColorInt()
        textSize = textSizePx
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
    }
    val textStrokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WHITE
        textSize = textSizePx
        typeface = Typeface.DEFAULT_BOLD
        textAlign = Paint.Align.CENTER
        style = Paint.Style.STROKE
        strokeWidth = 4.5f * density
        strokeJoin = Paint.Join.ROUND
    }

    val textWidth = if (displayLabel.isNotBlank()) textFillPaint.measureText(displayLabel) else 0f
    val fontMetrics = textFillPaint.fontMetrics
    val textHeight = if (displayLabel.isNotBlank()) (fontMetrics.descent - fontMetrics.ascent) else 0f

    val bitmapWidth = ceil(
        maxOf(pinRadius * 2f + sidePadding * 2f, textWidth + sidePadding * 2f)
    ).toInt().coerceAtLeast(1)
    val pinTipY = topMargin + pinHeight
    val bitmapHeight = ceil(
        pinTipY + (if (displayLabel.isNotBlank()) labelTopGap + textHeight else 0f) + bottomPadding
    ).toInt().coerceAtLeast(1)

    val bitmap = createBitmap(bitmapWidth, bitmapHeight)
    val canvas = Canvas(bitmap)
    val centerX = bitmapWidth / 2f
    val circleCenterY = topMargin + pinRadius

    // Subtle ground shadow under tip
    val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = setAlphaComponent(BLACK, 70)
    }
    canvas.drawOval(
        centerX - 7f * density,
        pinTipY - 2.5f * density,
        centerX + 7f * density,
        pinTipY + 2.5f * density,
        shadowPaint
    )

    // Google-style red teardrop pin
    val pinPath = Path().apply {
        moveTo(centerX, pinTipY)
        cubicTo(
            centerX - pinRadius * 0.45f, pinTipY - pinRadius * 0.7f,
            centerX - pinRadius, circleCenterY + pinRadius * 0.55f,
            centerX - pinRadius, circleCenterY
        )
        arcTo(
            centerX - pinRadius,
            circleCenterY - pinRadius,
            centerX + pinRadius,
            circleCenterY + pinRadius,
            180f,
            180f,
            false
        )
        cubicTo(
            centerX + pinRadius, circleCenterY + pinRadius * 0.55f,
            centerX + pinRadius * 0.45f, pinTipY - pinRadius * 0.7f,
            centerX, pinTipY
        )
        close()
    }

    val pinOutlinePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WHITE
        style = Paint.Style.STROKE
        strokeWidth = 2.5f * density
        strokeJoin = Paint.Join.ROUND
    }
    val pinFillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#EA4335".toColorInt()
        style = Paint.Style.FILL
    }
    canvas.drawPath(pinPath, pinOutlinePaint)
    canvas.drawPath(pinPath, pinFillPaint)

    // Inner red + white ring dot
    val innerDotPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = "#B31412".toColorInt()
    }
    canvas.drawCircle(centerX, circleCenterY, pinRadius * 0.42f, innerDotPaint)
    val innerWhitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = WHITE
    }
    canvas.drawCircle(centerX, circleCenterY, pinRadius * 0.24f, innerWhitePaint)

    // Bold place label with white halo underneath pin tip
    if (displayLabel.isNotBlank()) {
        val baselineY = pinTipY + labelTopGap - fontMetrics.ascent
        canvas.drawText(displayLabel, centerX, baselineY, textStrokePaint)
        canvas.drawText(displayLabel, centerX, baselineY, textFillPaint)
    }

    val anchorY = (pinTipY / bitmapHeight.toFloat()).coerceIn(0f, 1f)
    return Pair(bitmap, anchorY)
}
