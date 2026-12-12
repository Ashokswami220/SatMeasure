package com.pixxelight.satmeasure.ui.map.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color.BLACK
import android.graphics.Color.WHITE
import android.graphics.Paint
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
