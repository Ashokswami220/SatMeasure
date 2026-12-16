package com.pixxelight.satmeasure.ui.tutorial

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun DrawScope.drawMapBackdrop(
    gridColor: Color,
    roadColor: Color
) {
    val step = size.minDimension / 8f
    var x = step
    while (x < size.width) {
        drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
        y += step
    }
    // Subtle rural road
    drawLine(
        color = roadColor,
        start = Offset(0f, size.height * 0.84f),
        end = Offset(size.width, size.height * 0.68f),
        strokeWidth = size.minDimension * 0.032f,
        cap = StrokeCap.Round
    )
}

/**
 * Step 1: Animated Pins Mode — crosshair glides to 4 corners, drops numbered pins,
 * closes polygon with snap pulse, and fills area.
 */
@Composable
fun PinsTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val error = MaterialTheme.colorScheme.error

    val infinite = rememberInfiniteTransition(label = "pins_anim")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4800, easing = LinearEasing), RepeatMode.Restart),
        label = "pins_t"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawMapBackdrop(
            gridColor = onSurface.copy(alpha = 0.06f),
            roadColor = surface.copy(alpha = 0.65f)
        )

        val corners = listOf(
            Offset(size.width * 0.24f, size.height * 0.28f),
            Offset(size.width * 0.74f, size.height * 0.22f),
            Offset(size.width * 0.80f, size.height * 0.68f),
            Offset(size.width * 0.28f, size.height * 0.74f)
        )

        // 0..0.72: dropping 4 pins; 0.72..1.0: closed filled polygon
        val droppedCount = when {
            progress < 0.16f -> 1
            progress < 0.34f -> 2
            progress < 0.52f -> 3
            else -> 4
        }
        val isClosed = progress >= 0.70f

        if (isClosed) {
            val fillAlpha = ((progress - 0.70f) / 0.12f).coerceIn(0f, 1f) * 0.26f
            val path = Path().apply {
                moveTo(corners[0].x, corners[0].y)
                for (i in 1 until corners.size) lineTo(corners[i].x, corners[i].y)
                close()
            }
            drawPath(path, primary.copy(alpha = fillAlpha))
            drawPath(path, primary, style = Stroke(width = 4f, join = StrokeJoin.Round))
        } else if (droppedCount >= 2) {
            val linePath = Path().apply {
                moveTo(corners[0].x, corners[0].y)
                for (i in 1 until droppedCount) lineTo(corners[i].x, corners[i].y)
            }
            drawPath(linePath, primary, style = Stroke(width = 3.5f, cap = StrokeCap.Round))
        }

        // Animated crosshair gliding toward next corner
        if (!isClosed) {
            val targetIdx = droppedCount.coerceAtMost(corners.lastIndex)
            val prevIdx = (targetIdx - 1).coerceAtLeast(0)
            val segStart = prevIdx * 0.18f
            val localT = ((progress - segStart) / 0.18f).coerceIn(0f, 1f)
            val cx = corners[prevIdx].x + (corners[targetIdx].x - corners[prevIdx].x) * localT
            val cy = corners[prevIdx].y + (corners[targetIdx].y - corners[prevIdx].y) * localT
            val cross = Offset(cx, cy)

            drawCircle(error.copy(alpha = 0.2f), radius = 18f, center = cross)
            drawLine(error, Offset(cx - 14f, cy), Offset(cx + 14f, cy), strokeWidth = 2.5f)
            drawLine(error, Offset(cx, cy - 14f), Offset(cx, cy + 14f), strokeWidth = 2.5f)
        }

        // Dropped pin circles
        for (i in 0 until droppedCount) {
            val pt = corners[i]
            if (isClosed && i == 0) {
                val ringScale = ((progress - 0.70f) / 0.30f).coerceIn(0f, 1f)
                drawCircle(
                    color = primary.copy(alpha = (1f - ringScale) * 0.45f),
                    radius = 12f + ringScale * 24f,
                    center = pt,
                    style = Stroke(width = 2.5f)
                )
            }
            drawCircle(surface, radius = 12f, center = pt)
            drawCircle(primary, radius = 9.5f, center = pt)
            drawCircle(surface, radius = 3.2f, center = pt)
        }
    }
}

/**
 * Step 2: Animated Shapes Mode — hexagon smoothly scales, rotates, and translates
 * with center move handle & vertex corner handles.
 */
@Composable
fun ShapesTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val error = MaterialTheme.colorScheme.error

    val infinite = rememberInfiniteTransition(label = "shapes_anim")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4600, easing = LinearEasing), RepeatMode.Restart),
        label = "shapes_phase"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawMapBackdrop(
            gridColor = onSurface.copy(alpha = 0.06f),
            roadColor = surface.copy(alpha = 0.65f)
        )

        val center = Offset(
            x = size.width * 0.5f + cos(phase) * size.width * 0.04f,
            y = size.height * 0.5f + sin(phase) * size.height * 0.03f
        )
        val radius = size.minDimension * (0.27f + 0.05f * sin(phase))
        val rotationDeg = sin(phase) * 18f

        rotate(degrees = rotationDeg, pivot = center) {
            // Dashed rotation guide ring
            drawCircle(
                color = primary.copy(alpha = 0.22f),
                radius = radius + 16f,
                center = center,
                style = Stroke(
                    width = 2f,
                    pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))
                )
            )

            val verts = List(6) { idx ->
                val angle = (idx * 60.0 - 30.0) * PI / 180.0
                Offset(
                    x = center.x + (radius * cos(angle)).toFloat(),
                    y = center.y + (radius * sin(angle)).toFloat()
                )
            }

            val path = Path().apply {
                moveTo(verts[0].x, verts[0].y)
                for (i in 1 until verts.size) lineTo(verts[i].x, verts[i].y)
                close()
            }
            drawPath(path, primary.copy(alpha = 0.24f))
            drawPath(path, primary, style = Stroke(width = 4f, join = StrokeJoin.Round))

            // Corner handles
            verts.forEach { v ->
                drawCircle(surface, radius = 8.5f, center = v)
                drawCircle(primary, radius = 8.5f, center = v, style = Stroke(width = 3f))
            }

            // Center move handle (red)
            drawCircle(surface, radius = 11f, center = center)
            drawCircle(error, radius = 11f, center = center, style = Stroke(width = 3.5f))
            drawCircle(error, radius = 4f, center = center)
        }
    }
}

/**
 * Step 3: Animated Freehand Draw — glowing touch indicator traces an organic farm
 * boundary and fills it smoothly upon completion.
 */
@Composable
fun DrawTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface
    val tertiary = MaterialTheme.colorScheme.tertiary

    val infinite = rememberInfiniteTransition(label = "draw_anim")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4400, easing = LinearEasing), RepeatMode.Restart),
        label = "draw_t"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        drawMapBackdrop(
            gridColor = onSurface.copy(alpha = 0.06f),
            roadColor = surface.copy(alpha = 0.65f)
        )

        val loopPoints = List(36) { idx ->
            val a = (idx / 36f) * (2f * PI.toFloat())
            val rx = size.width * (0.29f + 0.05f * sin(a * 3f))
            val ry = size.height * (0.27f + 0.05f * cos(a * 2f))
            Offset(
                x = size.width * 0.5f + rx * cos(a),
                y = size.height * 0.5f + ry * sin(a)
            )
        }

        val drawFrac = (t / 0.72f).coerceIn(0f, 1f)
        val count = (drawFrac * loopPoints.size).toInt().coerceAtLeast(2)
        val isComplete = t >= 0.72f

        val path = Path().apply {
            moveTo(loopPoints[0].x, loopPoints[0].y)
            for (i in 1 until count.coerceAtMost(loopPoints.size)) {
                lineTo(loopPoints[i].x, loopPoints[i].y)
            }
            if (isComplete) close()
        }

        if (isComplete) {
            val alpha = ((t - 0.72f) / 0.14f).coerceIn(0f, 1f) * 0.26f
            drawPath(path, primary.copy(alpha = alpha))
        }

        drawPath(
            path = path,
            color = primary,
            style = Stroke(
                width = 4.5f,
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = if (!isComplete) PathEffect.dashPathEffect(floatArrayOf(12f, 8f)) else null
            )
        )

        if (!isComplete) {
            val tip = loopPoints[(count - 1).coerceIn(loopPoints.indices)]
            drawCircle(tertiary.copy(alpha = 0.25f), radius = 20f, center = tip)
            drawCircle(tertiary, radius = 8f, center = tip)
            drawCircle(surface, radius = 3f, center = tip)
        }
    }
}

/**
 * Step 4: Animated Cloud Save — measured parcel card rises toward a cloud icon
 * with animated upload pulse and green completion check.
 */
@Composable
fun CloudSaveTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface

    val infinite = rememberInfiniteTransition(label = "cloud_anim")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3800, easing = LinearEasing), RepeatMode.Restart),
        label = "cloud_t"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cloudCenter = Offset(cx, size.height * 0.34f)

        // Soft cloud silhouette
        val cloudR = size.minDimension * 0.14f
        drawCircle(primaryContainer, radius = cloudR * 1.15f, center = cloudCenter)
        drawCircle(primaryContainer, radius = cloudR * 0.85f, center = Offset(cx - cloudR * 1.1f, cloudCenter.y + cloudR * 0.28f))
        drawCircle(primaryContainer, radius = cloudR * 0.82f, center = Offset(cx + cloudR * 1.1f, cloudCenter.y + cloudR * 0.28f))
        drawRoundRect(
            color = primaryContainer,
            topLeft = Offset(cx - cloudR * 1.75f, cloudCenter.y + cloudR * 0.2f),
            size = Size(cloudR * 3.5f, cloudR * 0.95f),
            cornerRadius = CornerRadius(cloudR, cloudR)
        )

        // Upload arrow moving smoothly up into cloud
        val uploadPhase = (t / 0.65f).coerceIn(0f, 1f)
        val arrowY = size.height * (0.72f - uploadPhase * 0.36f)
        val arrowAlpha = if (t < 0.68f) 1f else (1f - (t - 0.68f) / 0.12f).coerceIn(0f, 1f)

        if (arrowAlpha > 0.05f) {
            // Mini plot card travelling up
            val cardW = size.width * 0.26f
            val cardH = size.height * 0.18f
            drawRoundRect(
                color = surface.copy(alpha = arrowAlpha),
                topLeft = Offset(cx - cardW / 2f, arrowY - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = primary.copy(alpha = arrowAlpha),
                topLeft = Offset(cx - cardW / 2f, arrowY - cardH / 2f),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 3f)
            )
            // Mini polygon inside card
            val poly = Path().apply {
                moveTo(cx - cardW * 0.25f, arrowY - cardH * 0.2f)
                lineTo(cx + cardW * 0.22f, arrowY - cardH * 0.26f)
                lineTo(cx + cardW * 0.28f, arrowY + cardH * 0.24f)
                lineTo(cx - cardW * 0.2f, arrowY + cardH * 0.28f)
                close()
            }
            drawPath(poly, primary.copy(alpha = 0.32f * arrowAlpha))
            drawPath(poly, primary.copy(alpha = arrowAlpha), style = Stroke(width = 2.2f))
        }

        // Checkmark inside cloud after upload completes
        if (t >= 0.62f) {
            val checkAlpha = ((t - 0.62f) / 0.15f).coerceIn(0f, 1f)
            drawCircle(
                color = primary.copy(alpha = checkAlpha),
                radius = cloudR * 0.65f,
                center = Offset(cx, cloudCenter.y + cloudR * 0.22f)
            )
            val checkPath = Path().apply {
                moveTo(cx - cloudR * 0.26f, cloudCenter.y + cloudR * 0.22f)
                lineTo(cx - cloudR * 0.06f, cloudCenter.y + cloudR * 0.42f)
                lineTo(cx + cloudR * 0.30f, cloudCenter.y + cloudR * 0.04f)
            }
            drawPath(
                checkPath,
                surface.copy(alpha = checkAlpha),
                style = Stroke(width = 4.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
            )
        }

        // Bottom phone sheet bar hint
        drawRoundRect(
            color = onSurface.copy(alpha = 0.08f),
            topLeft = Offset(size.width * 0.18f, size.height * 0.78f),
            size = Size(size.width * 0.64f, size.height * 0.12f),
            cornerRadius = CornerRadius(16f, 16f)
        )
    }
}

/**
 * Step 5: Animated Export PDF — A4 report pages fan out with satellite map card,
 * green header accent, unit rows, and completion badge.
 */
@Composable
fun ExportPdfTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface

    val infinite = rememberInfiniteTransition(label = "pdf_anim")
    val wave by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Reverse),
        label = "pdf_wave"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val pageW = size.minDimension * 0.44f
        val pageH = pageW * 1.38f

        // Back page (Page 2 fanning out gently)
        rotate(degrees = 6f + wave * 6f, pivot = Offset(cx, cy + pageH * 0.35f)) {
            drawRoundRect(
                color = primaryContainer.copy(alpha = 0.65f),
                topLeft = Offset(cx - pageW / 2f + 10f, cy - pageH / 2f),
                size = Size(pageW, pageH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = primary.copy(alpha = 0.35f),
                topLeft = Offset(cx - pageW / 2f + 10f, cy - pageH / 2f),
                size = Size(pageW, pageH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = 2f)
            )
        }

        // Front A4 Cover Page (Page 1)
        val left = cx - pageW / 2f - 6f
        val top = cy - pageH / 2f
        drawRoundRect(
            color = surface,
            topLeft = Offset(left, top),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(14f, 14f)
        )
        drawRoundRect(
            color = onSurface.copy(alpha = 0.16f),
            topLeft = Offset(left, top),
            size = Size(pageW, pageH),
            cornerRadius = CornerRadius(14f, 14f),
            style = Stroke(width = 2.5f)
        )

        // Emerald top header stripe
        drawRoundRect(
            color = primary,
            topLeft = Offset(left + 12f, top + 14f),
            size = Size(pageW * 0.48f, 9f),
            cornerRadius = CornerRadius(5f, 5f)
        )
        drawRoundRect(
            color = onSurface.copy(alpha = 0.15f),
            topLeft = Offset(left + 12f, top + 28f),
            size = Size(pageW * 0.65f, 6f),
            cornerRadius = CornerRadius(3f, 3f)
        )

        // Satellite map block inside Page 1
        val mapRectTop = top + 44f
        val mapRectH = pageH * 0.48f
        drawRoundRect(
            color = primaryContainer,
            topLeft = Offset(left + 12f, mapRectTop),
            size = Size(pageW - 24f, mapRectH),
            cornerRadius = CornerRadius(10f, 10f)
        )
        val poly = Path().apply {
            moveTo(left + pageW * 0.25f, mapRectTop + mapRectH * 0.24f)
            lineTo(left + pageW * 0.72f, mapRectTop + mapRectH * 0.18f)
            lineTo(left + pageW * 0.78f, mapRectTop + mapRectH * 0.74f)
            lineTo(left + pageW * 0.30f, mapRectTop + mapRectH * 0.80f)
            close()
        }
        drawPath(poly, primary.copy(alpha = 0.32f))
        drawPath(poly, primary, style = Stroke(width = 2.5f, join = StrokeJoin.Round))

        // Summary KPI row at bottom of Page 1
        val kpiTop = mapRectTop + mapRectH + 10f
        val kpiW = (pageW - 32f) / 2f
        drawRoundRect(
            color = primary.copy(alpha = 0.16f),
            topLeft = Offset(left + 12f, kpiTop),
            size = Size(kpiW, 24f),
            cornerRadius = CornerRadius(6f, 6f)
        )
        drawRoundRect(
            color = onSurface.copy(alpha = 0.08f),
            topLeft = Offset(left + 20f + kpiW, kpiTop),
            size = Size(kpiW, 24f),
            cornerRadius = CornerRadius(6f, 6f)
        )
    }
}

/**
 * Step 6: Animated Access Saved Plots — sidebar drawer slides in and highlights
 * saved cloud plot cards with active Open / Share pulse.
 */
@Composable
fun SavedPlotsTutorialAnimation(modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val surface = MaterialTheme.colorScheme.surface

    val infinite = rememberInfiniteTransition(label = "saved_anim")
    val t by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "saved_t"
    )

    Canvas(modifier = modifier.fillMaxSize()) {
        val padX = size.width * 0.14f
        val cardW = size.width - padX * 2f
        val cardH = size.height * 0.19f
        val gap = size.height * 0.045f
        val startY = size.height * 0.16f

        val activeIndex = when {
            t < 0.33f -> 0
            t < 0.66f -> 1
            else -> 2
        }

        for (i in 0..2) {
            val y = startY + i * (cardH + gap)
            val isActive = i == activeIndex
            drawRoundRect(
                color = if (isActive) primaryContainer else surface,
                topLeft = Offset(padX, y),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f)
            )
            drawRoundRect(
                color = if (isActive) primary else onSurface.copy(alpha = 0.14f),
                topLeft = Offset(padX, y),
                size = Size(cardW, cardH),
                cornerRadius = CornerRadius(14f, 14f),
                style = Stroke(width = if (isActive) 3f else 1.8f)
            )

            // Thumbnail box on left of card
            val thumbSize = cardH * 0.64f
            val thumbLeft = padX + 12f
            val thumbTop = y + (cardH - thumbSize) / 2f
            drawRoundRect(
                color = if (isActive) primary.copy(alpha = 0.22f) else onSurface.copy(alpha = 0.08f),
                topLeft = Offset(thumbLeft, thumbTop),
                size = Size(thumbSize, thumbSize),
                cornerRadius = CornerRadius(8f, 8f)
            )

            // Plot title & area bars
            val textX = thumbLeft + thumbSize + 14f
            drawRoundRect(
                color = if (isActive) primary else onSurface.copy(alpha = 0.55f),
                topLeft = Offset(textX, thumbTop + 4f),
                size = Size(cardW * 0.38f, 8f),
                cornerRadius = CornerRadius(4f, 4f)
            )
            drawRoundRect(
                color = onSurface.copy(alpha = 0.22f),
                topLeft = Offset(textX, thumbTop + 18f),
                size = Size(cardW * 0.26f, 6f),
                cornerRadius = CornerRadius(3f, 3f)
            )

            // Action dot on right (Open / Share)
            drawCircle(
                color = if (isActive) primary else onSurface.copy(alpha = 0.18f),
                radius = 9f,
                center = Offset(padX + cardW - 22f, y + cardH / 2f)
            )
        }
    }
}
