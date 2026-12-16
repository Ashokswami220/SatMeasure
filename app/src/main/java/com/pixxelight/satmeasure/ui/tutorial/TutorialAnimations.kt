package com.pixxelight.satmeasure.ui.tutorial

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material.icons.filled.Calculate
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Gesture
import androidx.compose.material.icons.filled.Hexagon
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

private val SAT_BG = Color(0xFF1C2B22)
private val SAT_FIELD_1 = Color(0xFF263B2D)
private val SAT_FIELD_2 = Color(0xFF2E4735)
private val SAT_ROAD = Color(0xFFD6DDD8)
private val BRAND_GREEN = Color(0xFF10B981)
private val TAP_ACCENT = Color(0xFFF59E0B)

@Composable
private fun rememberLoopProgress(durationMs: Int = 6200): Float {
    val infinite = rememberInfiniteTransition(label = "tut_loop")
    val progress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMs, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "tut_progress"
    )
    return progress
}

private fun DrawScope.drawSatelliteBackdrop() {
    drawRect(SAT_BG)
    // Stylized satellite crop fields
    drawRect(SAT_FIELD_1, Offset(0f, 0f), size = size.copy(width = size.width * 0.48f, height = size.height * 0.52f))
    drawRect(SAT_FIELD_2, Offset(size.width * 0.5f, size.height * 0.08f), size = size.copy(width = size.width * 0.5f, height = size.height * 0.58f))
    drawRect(SAT_FIELD_1, Offset(size.width * 0.08f, size.height * 0.55f), size = size.copy(width = size.width * 0.62f, height = size.height * 0.45f))

    // Subtle field grid
    val step = 28f
    var x = step
    while (x < size.width) {
        drawLine(Color.White.copy(alpha = 0.05f), Offset(x, 0f), Offset(x, size.height), 1f)
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(Color.White.copy(alpha = 0.05f), Offset(0f, y), Offset(size.width, y), 1f)
        y += step
    }
    // Rural road
    drawLine(
        color = SAT_ROAD.copy(alpha = 0.35f),
        start = Offset(0f, size.height * 0.78f),
        end = Offset(size.width, size.height * 0.58f),
        strokeWidth = 5f
    )
}

/**
 * Shared mini phone viewport frame with live action caption pill and playback progress bar.
 */
@Composable
private fun MiniPhoneVideoFrame(
    progress: Float,
    stepCaption: String,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(18.dp))
            .background(SAT_BG)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(216.dp)
                .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
        ) {
            content()
        }

        // Video player caption & progress strip
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceContainerHighest)
        ) {
            // Smooth linear progress bar
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
                    .background(MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0.02f, 1f))
                        .fillMaxHeight()
                        .background(MaterialTheme.colorScheme.primary)
                )
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(BRAND_GREEN)
                )
                Text(
                    text = stepCaption,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MiniTopBar(
    highlightMenu: Boolean = false,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = if (highlightMenu) TAP_ACCENT else Color.White.copy(alpha = 0.92f),
            shadowElevation = 2.dp
        ) {
            Icon(
                imageVector = Icons.Default.Menu,
                contentDescription = null,
                tint = if (highlightMenu) Color.White else Color(0xFF0F172A),
                modifier = Modifier
                    .padding(7.dp)
                    .size(16.dp)
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.9f),
                shadowElevation = 2.dp
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = Color(0xFF0F172A),
                    modifier = Modifier
                        .padding(6.dp)
                        .size(14.dp)
                )
            }
            Surface(
                shape = CircleShape,
                color = Color.White.copy(alpha = 0.9f),
                shadowElevation = 2.dp
            ) {
                Icon(
                    imageVector = Icons.Default.MyLocation,
                    contentDescription = null,
                    tint = Color(0xFF0F172A),
                    modifier = Modifier
                        .padding(6.dp)
                        .size(14.dp)
                )
            }
        }
    }
}

@Composable
private fun MiniActionPill(
    label: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    activeGreen: Boolean = false,
    modifier: Modifier = Modifier
) {
    val bg = when {
        highlighted -> TAP_ACCENT
        activeGreen -> BRAND_GREEN
        else -> Color.White.copy(alpha = 0.94f)
    }
    val fg = if (highlighted || activeGreen) Color.White else Color(0xFF0F172A)
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = bg,
        shadowElevation = 3.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(imageVector = icon, contentDescription = null, tint = fg, modifier = Modifier.size(13.dp))
            Text(text = label, color = fg, fontSize = 10.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun MiniBottomSheetBar(
    areaText: String,
    highlightSave: Boolean = false,
    highlightPdf: Boolean = false,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(topStart = 14.dp, topEnd = 14.dp),
        color = Color.White.copy(alpha = 0.96f),
        shadowElevation = 4.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Calculation Details", fontSize = 9.sp, color = Color(0xFF64748B), fontWeight = FontWeight.Medium)
                Text(areaText, fontSize = 12.sp, color = Color(0xFF0F172A), fontWeight = FontWeight.ExtraBold)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Surface(
                    shape = CircleShape,
                    color = if (highlightSave) TAP_ACCENT else Color(0xFFE6F4EC)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.CloudUpload,
                            contentDescription = null,
                            tint = if (highlightSave) Color.White else Color(0xFF0B7340),
                            modifier = Modifier.size(11.dp)
                        )
                        Text(
                            "Save",
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (highlightSave) Color.White else Color(0xFF0B7340)
                        )
                    }
                }
                Surface(
                    shape = CircleShape,
                    color = if (highlightPdf) TAP_ACCENT else Color(0xFFE6F4EC)
                ) {
                    Text(
                        "Export PDF",
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (highlightPdf) Color.White else Color(0xFF0B7340),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun TouchRippleDot(
    visible: Boolean,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    Box(
        modifier = modifier
            .size(22.dp)
            .clip(CircleShape)
            .background(TAP_ACCENT.copy(alpha = 0.38f))
            .border(2.dp, Color.White, CircleShape)
    )
}

/**
 * VIDEO 1: Pins Mode — Tap Calculate -> Pins -> Drop 4 numbered pins -> Done -> Area shown.
 */
@Composable
fun PinsTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6400)
    val caption = when {
        t < 0.16f -> "1. Tap Calculate on the map screen"
        t < 0.30f -> "2. Select Pins mode"
        t < 0.74f -> "3. Aim crosshair on each corner & tap Drop"
        else -> "4. Tap Done — instant Bigha & Acre shown"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSatelliteBackdrop()

            val corners = listOf(
                Offset(size.width * 0.25f, size.height * 0.30f),
                Offset(size.width * 0.66f, size.height * 0.26f),
                Offset(size.width * 0.70f, size.height * 0.62f),
                Offset(size.width * 0.28f, size.height * 0.66f)
            )

            val dropped = when {
                t < 0.32f -> 0
                t < 0.43f -> 1
                t < 0.54f -> 2
                t < 0.64f -> 3
                else -> 4
            }
            val closed = t >= 0.74f

            if (closed) {
                val p = Path().apply {
                    moveTo(corners[0].x, corners[0].y)
                    for (i in 1 until corners.size) lineTo(corners[i].x, corners[i].y)
                    close()
                }
                drawPath(p, BRAND_GREEN.copy(alpha = 0.34f))
                drawPath(p, BRAND_GREEN, style = Stroke(3.5f, join = StrokeJoin.Round))
            } else if (dropped >= 2) {
                val p = Path().apply {
                    moveTo(corners[0].x, corners[0].y)
                    for (i in 1 until dropped) lineTo(corners[i].x, corners[i].y)
                }
                drawPath(p, BRAND_GREEN, style = Stroke(3f, cap = StrokeCap.Round))
            }

            // Crosshair while dropping pins
            if (t in 0.30f..0.74f) {
                val target = corners[dropped.coerceAtMost(3)]
                drawLine(Color.Red, Offset(target.x - 10f, target.y), Offset(target.x + 10f, target.y), 2f)
                drawLine(Color.Red, Offset(target.x, target.y - 10f), Offset(target.x, target.y + 10f), 2f)
            }

            for (i in 0 until dropped) {
                drawCircle(Color.White, 8.5f, corners[i])
                drawCircle(BRAND_GREEN, 6.5f, corners[i])
            }
        }

        MiniTopBar(modifier = Modifier.align(Alignment.TopCenter))

        // Right-side Calculate / Mode / Drop-Done buttons matching real home UI
        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (t < 0.16f) {
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Calculate", Icons.Default.Calculate, highlighted = t > 0.06f)
                    TouchRippleDot(visible = t in 0.07f..0.15f)
                }
            } else if (t < 0.30f) {
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Pins", Icons.Default.Place, highlighted = t > 0.20f)
                    TouchRippleDot(visible = t in 0.21f..0.29f)
                }
                MiniActionPill("Shapes", Icons.Default.Hexagon)
                MiniActionPill("Draw", Icons.Default.Gesture)
            } else if (t < 0.78f) {
                val tappingDrop = t in 0.34f..0.41f || t in 0.45f..0.52f || t in 0.56f..0.62f || t in 0.65f..0.71f
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Drop", Icons.Default.Place, highlighted = tappingDrop, activeGreen = !tappingDrop)
                    TouchRippleDot(visible = tappingDrop)
                }
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Done", Icons.Default.Check, highlighted = t in 0.72f..0.78f)
                    TouchRippleDot(visible = t in 0.72f..0.78f)
                }
            }
        }

        MiniBottomSheetBar(
            areaText = if (t >= 0.74f) "4.26 Bigha · 2.66 ac" else "0.00 m²",
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * VIDEO 2: Shapes Mode — Tap Calculate -> Shapes -> Drag center & fit corner -> Tap Done.
 */
@Composable
fun ShapesTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6400)
    val caption = when {
        t < 0.16f -> "1. Tap Calculate on the map screen"
        t < 0.30f -> "2. Choose Shapes (Hexagon / Square / Circle)"
        t < 0.74f -> "3. Drag red center to move & corners to fit"
        else -> "4. Tap Done — live area calculated"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSatelliteBackdrop()

            if (t >= 0.30f) {
                val dragT = ((t - 0.34f) / 0.38f).coerceIn(0f, 1f)
                val cx = size.width * (0.38f + 0.08f * dragT)
                val cy = size.height * (0.44f + 0.04f * sin(dragT * PI).toFloat())
                val r = size.minDimension * (0.20f + 0.06f * dragT)

                val verts = List(6) { idx ->
                    val a = (idx * 60.0 - 30.0) * PI / 180.0
                    Offset(cx + (r * cos(a)).toFloat(), cy + (r * sin(a)).toFloat())
                }
                val path = Path().apply {
                    moveTo(verts[0].x, verts[0].y)
                    for (i in 1 until verts.size) lineTo(verts[i].x, verts[i].y)
                    close()
                }
                drawPath(path, BRAND_GREEN.copy(alpha = 0.32f))
                drawPath(path, BRAND_GREEN, style = Stroke(3.2f, join = StrokeJoin.Round))

                if (t < 0.76f) {
                    verts.forEach { v ->
                        drawCircle(Color.White, 5.5f, v)
                        drawCircle(BRAND_GREEN, 5.5f, v, style = Stroke(2f))
                    }
                    // Red center drag handle + active finger pulse
                    val center = Offset(cx, cy)
                    drawCircle(Color.White, 7f, center)
                    drawCircle(Color.Red, 7f, center, style = Stroke(2.5f))
                    if (t in 0.34f..0.70f) {
                        drawCircle(TAP_ACCENT.copy(alpha = 0.4f), 15f, center)
                    }
                }
            }
        }

        MiniTopBar(modifier = Modifier.align(Alignment.TopCenter))

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (t < 0.16f) {
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Calculate", Icons.Default.Calculate, highlighted = t > 0.06f)
                    TouchRippleDot(visible = t in 0.07f..0.15f)
                }
            } else if (t < 0.30f) {
                MiniActionPill("Pins", Icons.Default.Place)
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Shapes", Icons.Default.Hexagon, highlighted = t > 0.20f)
                    TouchRippleDot(visible = t in 0.21f..0.29f)
                }
                MiniActionPill("Draw", Icons.Default.Gesture)
            } else if (t < 0.80f) {
                MiniActionPill("Hexagon", Icons.Default.Hexagon, activeGreen = true)
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Done", Icons.Default.Check, highlighted = t in 0.72f..0.80f)
                    TouchRippleDot(visible = t in 0.72f..0.80f)
                }
            }
        }

        MiniBottomSheetBar(
            areaText = if (t >= 0.74f) "3.12 Bigha · 1.95 ac" else "Adjusting shape…",
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * VIDEO 3: Freehand Draw — Tap Calculate -> Draw -> Lock to Draw -> Finger traces loop -> Done.
 */
@Composable
fun DrawTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6400)
    val caption = when {
        t < 0.15f -> "1. Tap Calculate on the map screen"
        t < 0.28f -> "2. Select Draw mode"
        t < 0.40f -> "3. Tap Lock to Draw to freeze the map"
        t < 0.78f -> "4. Trace curved farm edges with your finger"
        else -> "5. Path auto-smooths — tap Done"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSatelliteBackdrop()

            if (t >= 0.40f) {
                val loopPts = List(32) { i ->
                    val a = (i / 32f) * (2f * PI.toFloat())
                    val rx = size.width * (0.22f + 0.03f * sin(a * 3f))
                    val ry = size.height * (0.21f + 0.03f * cos(a * 2f))
                    Offset(size.width * 0.44f + rx * cos(a), size.height * 0.47f + ry * sin(a))
                }
                val drawFrac = ((t - 0.40f) / 0.36f).coerceIn(0f, 1f)
                val count = (drawFrac * loopPts.size).toInt().coerceAtLeast(2)
                val finished = t >= 0.76f

                val path = Path().apply {
                    moveTo(loopPts[0].x, loopPts[0].y)
                    for (i in 1 until count.coerceAtMost(loopPts.size)) {
                        lineTo(loopPts[i].x, loopPts[i].y)
                    }
                    if (finished) close()
                }
                if (finished) drawPath(path, BRAND_GREEN.copy(alpha = 0.34f))
                drawPath(
                    path = path,
                    color = BRAND_GREEN,
                    style = Stroke(
                        width = 3.5f,
                        cap = StrokeCap.Round,
                        pathEffect = if (!finished) PathEffect.dashPathEffect(floatArrayOf(8f, 6f)) else null
                    )
                )
                if (!finished) {
                    val tip = loopPts[(count - 1).coerceIn(loopPts.indices)]
                    drawCircle(TAP_ACCENT.copy(alpha = 0.42f), 14f, tip)
                    drawCircle(Color.White, 5f, tip)
                }
            }
        }

        MiniTopBar(modifier = Modifier.align(Alignment.TopCenter))

        Column(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = 10.dp, bottom = 22.dp),
            horizontalAlignment = Alignment.End,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (t < 0.15f) {
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Calculate", Icons.Default.Calculate, highlighted = t > 0.06f)
                    TouchRippleDot(visible = t in 0.07f..0.14f)
                }
            } else if (t < 0.28f) {
                MiniActionPill("Pins", Icons.Default.Place)
                MiniActionPill("Shapes", Icons.Default.Hexagon)
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Draw", Icons.Default.Gesture, highlighted = t > 0.19f)
                    TouchRippleDot(visible = t in 0.20f..0.27f)
                }
            } else if (t < 0.84f) {
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill(
                        label = if (t >= 0.38f) "Locked" else "Lock",
                        icon = Icons.Default.Lock,
                        highlighted = t in 0.31f..0.38f,
                        activeGreen = t >= 0.38f
                    )
                    TouchRippleDot(visible = t in 0.31f..0.38f)
                }
                Box(contentAlignment = Alignment.Center) {
                    MiniActionPill("Done", Icons.Default.Check, highlighted = t in 0.77f..0.84f)
                    TouchRippleDot(visible = t in 0.77f..0.84f)
                }
            }
        }

        MiniBottomSheetBar(
            areaText = if (t >= 0.76f) "5.84 Bigha · 3.65 ac" else "Trace boundary…",
            modifier = Modifier.align(Alignment.BottomCenter)
        )
    }
}

/**
 * VIDEO 4: Save to Cloud — Tap Cloud Save on bottom sheet -> Save Sheet slides up -> Type name -> Save -> Saved!
 */
@Composable
fun CloudSaveTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6200)
    val caption = when {
        t < 0.26f -> "1. Tap Cloud Save in the bottom sheet"
        t < 0.56f -> "2. Enter plot name in Save Sheet"
        t < 0.74f -> "3. Tap Save to upload to your Google account"
        else -> "4. Plot safely synced to Cloud!"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSatelliteBackdrop()
            val p = Path().apply {
                moveTo(size.width * 0.24f, size.height * 0.28f)
                lineTo(size.width * 0.68f, size.height * 0.24f)
                lineTo(size.width * 0.74f, size.height * 0.58f)
                lineTo(size.width * 0.28f, size.height * 0.62f)
                close()
            }
            drawPath(p, BRAND_GREEN.copy(alpha = 0.32f))
            drawPath(p, BRAND_GREEN, style = Stroke(3f, join = StrokeJoin.Round))
        }

        MiniTopBar(modifier = Modifier.align(Alignment.TopCenter))

        if (t < 0.28f) {
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                MiniBottomSheetBar(
                    areaText = "4.26 Bigha · 2.66 ac",
                    highlightSave = t > 0.12f
                )
                TouchRippleDot(
                    visible = t in 0.13f..0.25f,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 86.dp)
                )
            }
        } else if (t < 0.76f) {
            // Dimmed overlay + mini Save to Cloud Bottom Sheet
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
            )
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCBD5E1))
                            .align(Alignment.CenterHorizontally)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("Save Measurement", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    Spacer(modifier = Modifier.height(6.dp))

                    val fullName = "North Farm Plot"
                    val typedLen = (((t - 0.30f) / 0.24f).coerceIn(0f, 1f) * fullName.length).roundToInt()
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, Color(0xFF0B7340)),
                        color = Color(0xFFF8FAFC),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = fullName.take(typedLen).ifEmpty { "Enter name…" },
                            fontSize = 11.sp,
                            color = if (typedLen > 0) Color(0xFF0F172A) else Color(0xFF94A3B8),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (t >= 0.60f) TAP_ACCENT else Color(0xFF0B7340),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Outlined.CloudUpload, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Save", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TouchRippleDot(visible = t in 0.61f..0.74f)
                    }
                }
            }
        } else {
            // Success toast over map
            Surface(
                shape = CircleShape,
                color = Color(0xFF0B7340),
                shadowElevation = 6.dp,
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Default.Check, null, tint = Color.White, modifier = Modifier.size(15.dp))
                    Text("Saved to Cloud!", color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.Bold)
                }
            }
            MiniBottomSheetBar(
                areaText = "4.26 Bigha · 2.66 ac",
                modifier = Modifier.align(Alignment.BottomCenter)
            )
        }
    }
}

/**
 * VIDEO 5: Export PDF — Tap Export PDF -> Sheet slides up -> Toggle switches & Area Units -> Export -> A4 PDF Ready!
 */
@Composable
fun ExportPdfTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6400)
    val caption = when {
        t < 0.24f -> "1. Tap Export PDF in the bottom sheet"
        t < 0.54f -> "2. Name file & tap Area Units to add Bigha"
        t < 0.72f -> "3. Tap Export to generate A4 PDF"
        else -> "4. Clean 3-page PDF ready to share on WhatsApp!"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawSatelliteBackdrop()
            val p = Path().apply {
                moveTo(size.width * 0.26f, size.height * 0.26f)
                lineTo(size.width * 0.70f, size.height * 0.22f)
                lineTo(size.width * 0.74f, size.height * 0.56f)
                lineTo(size.width * 0.28f, size.height * 0.60f)
                close()
            }
            drawPath(p, BRAND_GREEN.copy(alpha = 0.32f))
            drawPath(p, BRAND_GREEN, style = Stroke(3f, join = StrokeJoin.Round))
        }

        MiniTopBar(modifier = Modifier.align(Alignment.TopCenter))

        if (t < 0.26f) {
            Box(modifier = Modifier.align(Alignment.BottomCenter)) {
                MiniBottomSheetBar(
                    areaText = "4.26 Bigha · 2.66 ac",
                    highlightPdf = t > 0.10f
                )
                TouchRippleDot(
                    visible = t in 0.11f..0.24f,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 26.dp)
                )
            }
        } else if (t < 0.74f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.42f))
            )
            Surface(
                shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp),
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .width(28.dp)
                            .height(3.dp)
                            .clip(CircleShape)
                            .background(Color(0xFFCBD5E1))
                            .align(Alignment.CenterHorizontally)
                    )
                    Text("Export PDF", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))

                    // Area Units chips card highlighting Bigha selection
                    val bighaAdded = t >= 0.42f
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.dp, if (t in 0.36f..0.48f) TAP_ACCENT else Color(0xFFD1E7DB)),
                        color = Color(0xFFF4FAF6),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            MiniUnitTag("Acre", selected = true)
                            MiniUnitTag("Sq.m", selected = true)
                            MiniUnitTag(
                                if (bighaAdded) "Bigha (RJ) ✓" else "+ Bigha",
                                selected = bighaAdded,
                                highlight = t in 0.36f..0.46f
                            )
                        }
                    }

                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(9.dp),
                            color = if (t >= 0.58f) TAP_ACCENT else Color(0xFF0B7340),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 7.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Default.PictureAsPdf, null, tint = Color.White, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(5.dp))
                                Text("Export PDF", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                        TouchRippleDot(visible = t in 0.59f..0.72f)
                    }
                }
            }
        } else {
            // Crisp generated A4 PDF card preview
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = Color.White,
                shadowElevation = 6.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(150.dp)
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Default.PictureAsPdf, null, tint = Color(0xFF0B7340), modifier = Modifier.size(16.dp))
                        Text("North_Farm.pdf", fontSize = 10.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(Color(0xFFE6F4EC)),
                        contentAlignment = Alignment.Center
                    ) {
                        Text("4.26 Bigha · Page 1–3", fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0B7340))
                    }
                }
            }
        }
    }
}

@Composable
private fun MiniUnitTag(label: String, selected: Boolean, highlight: Boolean = false) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = when {
            highlight -> TAP_ACCENT
            selected -> Color(0xFF0B7340)
            else -> Color.White
        }
    ) {
        Text(
            text = label,
            fontSize = 9.sp,
            fontWeight = FontWeight.Bold,
            color = if (selected || highlight) Color.White else Color(0xFF0B7340),
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
        )
    }
}

/**
 * VIDEO 6: Access Saved Plots — Tap Menu (☰) -> Tap Saved Areas -> Open / Edit / Share plot card.
 */
@Composable
fun SavedPlotsTutorialAnimation(modifier: Modifier = Modifier) {
    val t = rememberLoopProgress(6400)
    val caption = when {
        t < 0.24f -> "1. Tap Menu (☰) at top-left of the map"
        t < 0.54f -> "2. Tap Saved Areas in the sidebar"
        else -> "3. View, Edit corners, or Share any saved plot"
    }

    MiniPhoneVideoFrame(progress = t, stepCaption = caption, modifier = modifier) {
        if (t < 0.56f) {
            Canvas(modifier = Modifier.fillMaxSize()) { drawSatelliteBackdrop() }
            MiniTopBar(highlightMenu = t in 0.08f..0.24f, modifier = Modifier.align(Alignment.TopCenter))
            if (t in 0.09f..0.23f) {
                TouchRippleDot(
                    visible = true,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(start = 14.dp, top = 14.dp)
                )
            }

            // Sliding Sidebar Drawer
            if (t >= 0.24f) {
                val slideFrac = ((t - 0.24f) / 0.12f).coerceIn(0f, 1f)
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.35f * slideFrac))
                )
                Surface(
                    color = Color.White,
                    modifier = Modifier
                        .fillMaxHeight()
                        .fillMaxWidth(0.56f)
                        .offset { IntOffset((-120 * (1f - slideFrac)).roundToInt(), 0) }
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("SatMeasure", fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                        Spacer(modifier = Modifier.height(2.dp))
                        Box(contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (t >= 0.40f) TAP_ACCENT else Color(0xFFE6F4EC),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.List,
                                        null,
                                        tint = if (t >= 0.40f) Color.White else Color(0xFF0B7340),
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        "Saved Areas",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (t >= 0.40f) Color.White else Color(0xFF0B7340)
                                    )
                                }
                            }
                            TouchRippleDot(visible = t in 0.41f..0.53f)
                        }
                        Text("Tutorial", fontSize = 10.5.sp, color = Color(0xFF64748B), modifier = Modifier.padding(start = 10.dp))
                        Text("Settings", fontSize = 10.5.sp, color = Color(0xFF64748B), modifier = Modifier.padding(start = 10.dp))
                    }
                }
            }
        } else {
            // Saved Areas Screen mockup
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xFFF8FAFC))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Saved Areas", fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold, color = Color(0xFF0F172A))
                    Surface(shape = CircleShape, color = Color(0xFFE6F4EC)) {
                        Text(
                            "2/3 Free",
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF0B7340),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                // Plot Card 1 (highlighted with Open / Edit / Share actions)
                val highlightShare = t >= 0.80f
                val highlightEdit = t in 0.68f..0.79f
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.2.dp, Color(0xFF0B7340)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("North Farm Plot", fontSize = 11.5.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                            Text("4.26 Bigha · 2.66 Acres", fontSize = 9.5.sp, color = Color(0xFF0B7340), fontWeight = FontWeight.SemiBold)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = CircleShape,
                                color = if (highlightEdit) TAP_ACCENT else Color(0xFFF1F5F9)
                            ) {
                                Icon(
                                    Icons.Default.Edit,
                                    null,
                                    tint = if (highlightEdit) Color.White else Color(0xFF334155),
                                    modifier = Modifier.padding(6.dp).size(13.dp)
                                )
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (highlightShare) TAP_ACCENT else Color(0xFFE6F4EC)
                            ) {
                                Icon(
                                    Icons.Default.Share,
                                    null,
                                    tint = if (highlightShare) Color.White else Color(0xFF0B7340),
                                    modifier = Modifier.padding(6.dp).size(13.dp)
                                )
                            }
                        }
                    }
                }

                // Plot Card 2
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = Color.White,
                    border = BorderStroke(1.dp, Color(0xFFE2E8F0)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text("Highway Plot", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF0F172A))
                        Text("2.10 Bigha · 1.31 Acres", fontSize = 9.5.sp, color = Color(0xFF64748B))
                    }
                }
            }
        }
    }
}
