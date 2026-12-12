package com.pixxelight.satmeasure.ui.map.components

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Point
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.maps.GoogleMap
import com.pixxelight.satmeasure.domain.geo.MathHelpers
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.map.models.CalcMode
import com.pixxelight.satmeasure.ui.map.models.ShapeType
import kotlin.math.roundToInt

/**
 * Native transparent overlay placed above GoogleMap in the View hierarchy.
 *
 * Why a native View instead of a Compose Box?
 * GoogleMap is backed by an Android MapView child. Returning `true` on ACTION_DOWN from a native
 * View above MapView cleanly captures Draw strokes and immediate-drag Shape handles without any
 * gesture battle, while returning `false` on non-handle touches lets MapView handle pan/zoom/tilt
 * natively.
 */
@Composable
fun MapGestureOverlay(
    googleMap: GoogleMap?,
    activeMode: CalcMode?,
    isDrawing: Boolean,
    isShapeDropped: Boolean,
    selectedShape: ShapeType,
    drawPoints: List<GeoPoint>,
    shapePoints: List<GeoPoint>,
    onCommitDrawPath: (List<GeoPoint>) -> Unit,
    onAddDrawPoint: (GeoPoint) -> Unit,
    onDrawStrokeEnd: () -> Unit,
    onCommitShapePath: (List<GeoPoint>) -> Unit,
    onUpdateShapePoints: (List<GeoPoint>) -> Unit,
    onMapInteract: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shouldAttach =
        (activeMode == CalcMode.DRAW && isDrawing) ||
            (activeMode == CalcMode.SHAPES && isShapeDropped)

    if (!shouldAttach) return

    AndroidView(
        modifier = modifier.fillMaxSize(),
        factory = { context -> MapTouchInterceptView(context) },
        update = { view ->
            view.googleMap = googleMap
            view.activeMode = activeMode
            view.isDrawing = isDrawing
            view.isShapeDropped = isShapeDropped
            view.selectedShape = selectedShape
            view.drawPoints = drawPoints
            view.shapePoints = shapePoints
            view.onCommitDrawPath = onCommitDrawPath
            view.onAddDrawPoint = onAddDrawPoint
            view.onDrawStrokeEnd = onDrawStrokeEnd
            view.onCommitShapePath = onCommitShapePath
            view.onUpdateShapePoints = onUpdateShapePoints
            view.onMapInteract = onMapInteract
        }
    )
}

private enum class ShapeDragKind {
    NONE, VERTEX, CENTER, ROTATE, RESIZE
}

@SuppressLint("ClickableViewAccessibility")
private class MapTouchInterceptView(context: Context) : View(context) {

    var googleMap: GoogleMap? = null
    var activeMode: CalcMode? = null
    var isDrawing: Boolean = false
    var isShapeDropped: Boolean = false
    var selectedShape: ShapeType = ShapeType.HEXAGON
    var drawPoints: List<GeoPoint> = emptyList()
    var shapePoints: List<GeoPoint> = emptyList()

    var onCommitDrawPath: (List<GeoPoint>) -> Unit = {}
    var onAddDrawPoint: (GeoPoint) -> Unit = {}
    var onDrawStrokeEnd: () -> Unit = {}
    var onCommitShapePath: (List<GeoPoint>) -> Unit = {}
    var onUpdateShapePoints: (List<GeoPoint>) -> Unit = {}
    var onMapInteract: () -> Unit = {}

    private var dragKind: ShapeDragKind = ShapeDragKind.NONE
    private var draggedVertexIndex: Int = -1
    private var lastDragPoint: GeoPoint? = null
    private var lastAddedDrawPoint: GeoPoint? = null

    private val hitRadiusPxSq: Float = (42f * resources.displayMetrics.density).let { it * it }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val map = googleMap ?: return false
        val projection = map.projection

        // Mode 1: Freehand Draw (locked)
        if (activeMode == CalcMode.DRAW && isDrawing) {
            val mapPoint = projection.fromScreenLocation(
                Point(event.x.roundToInt(), event.y.roundToInt())
            ).toGeoPoint()

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    onMapInteract()
                    onCommitDrawPath(drawPoints)
                    lastAddedDrawPoint = drawPoints.lastOrNull()
                    appendDrawPointIfFarEnough(mapPoint)
                    return true
                }

                MotionEvent.ACTION_MOVE -> {
                    appendDrawPointIfFarEnough(mapPoint)
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    lastAddedDrawPoint = null
                    onDrawStrokeEnd()
                    return true
                }
            }
            return true
        }

        // Mode 2: Interactive Shape Handles (drag vertices / center / rotate / resize)
        if (activeMode == CalcMode.SHAPES && isShapeDropped) {
            val mapPoint = projection.fromScreenLocation(
                Point(event.x.roundToInt(), event.y.roundToInt())
            ).toGeoPoint()

            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    dragKind = ShapeDragKind.NONE
                    draggedVertexIndex = -1
                    lastDragPoint = null

                    val touchX = event.x
                    val touchY = event.y

                    // 1. Check vertex nodes
                    for ((index, pt) in shapePoints.withIndex()) {
                        val screen = projection.toScreenLocation(pt.toLatLng())
                        if (distSq(screen.x, screen.y, touchX, touchY) < hitRadiusPxSq) {
                            dragKind = ShapeDragKind.VERTEX
                            draggedVertexIndex = index
                            break
                        }
                    }

                    // 2. Check rotate & resize handles (for non-circle polygons)
                    if (dragKind == ShapeDragKind.NONE &&
                        selectedShape != ShapeType.CIRCLE &&
                        shapePoints.size >= 3
                    ) {
                        val rotateHandle = MathHelpers.midPoint(shapePoints[0], shapePoints[1])
                        val oppIdx = shapePoints.size / 2
                        val oppNextIdx = if (oppIdx + 1 < shapePoints.size) oppIdx + 1 else 0
                        val resizeHandle = MathHelpers.midPoint(shapePoints[oppIdx], shapePoints[oppNextIdx])

                        val pRotate = projection.toScreenLocation(rotateHandle.toLatLng())
                        val pResize = projection.toScreenLocation(resizeHandle.toLatLng())

                        if (distSq(pRotate.x, pRotate.y, touchX, touchY) < hitRadiusPxSq) {
                            dragKind = ShapeDragKind.ROTATE
                            lastDragPoint = mapPoint
                        } else if (distSq(pResize.x, pResize.y, touchX, touchY) < hitRadiusPxSq) {
                            dragKind = ShapeDragKind.RESIZE
                            lastDragPoint = mapPoint
                        }
                    }

                    // 3. Check center drag handle
                    if (dragKind == ShapeDragKind.NONE && shapePoints.isNotEmpty()) {
                        val center = MathHelpers.calculateCenter(shapePoints)
                        val centerPx = projection.toScreenLocation(center.toLatLng())
                        if (distSq(centerPx.x, centerPx.y, touchX, touchY) < hitRadiusPxSq) {
                            dragKind = ShapeDragKind.CENTER
                            lastDragPoint = mapPoint
                        }
                    }

                    return if (dragKind != ShapeDragKind.NONE) {
                        onMapInteract()
                        onCommitShapePath(shapePoints)
                        true
                    } else {
                        // Touch landed on empty map area -> pass through to GoogleMap
                        false
                    }
                }

                MotionEvent.ACTION_MOVE -> {
                    if (dragKind == ShapeDragKind.NONE) return false
                    handleShapeDragMove(mapPoint)
                    return true
                }

                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    val wasDragging = dragKind != ShapeDragKind.NONE
                    dragKind = ShapeDragKind.NONE
                    draggedVertexIndex = -1
                    lastDragPoint = null
                    return wasDragging
                }
            }
        }

        return false
    }

    private fun appendDrawPointIfFarEnough(mapPoint: GeoPoint) {
        val last = lastAddedDrawPoint
        if (last == null || MathHelpers.distanceInMeters(last, mapPoint) > 2.0) {
            lastAddedDrawPoint = mapPoint
            onAddDrawPoint(mapPoint)
        }
    }

    private fun handleShapeDragMove(mapPoint: GeoPoint) {
        val current = shapePoints
        if (current.isEmpty()) return

        when (dragKind) {
            ShapeDragKind.VERTEX -> {
                if (draggedVertexIndex !in current.indices) return
                if (selectedShape == ShapeType.CIRCLE && current.size == 4) {
                    val center = MathHelpers.calculateCenter(current)
                    val radius = MathHelpers.distanceInMeters(center, mapPoint)
                    val updated = listOf(
                        MathHelpers.destinationPoint(center, radius, 0.0),
                        MathHelpers.destinationPoint(center, radius, 90.0),
                        MathHelpers.destinationPoint(center, radius, 180.0),
                        MathHelpers.destinationPoint(center, radius, 270.0)
                    )
                    shapePoints = updated
                    onUpdateShapePoints(updated)
                } else {
                    val updated = current.toMutableList()
                    updated[draggedVertexIndex] = mapPoint
                    shapePoints = updated
                    onUpdateShapePoints(updated)
                }
            }

            ShapeDragKind.CENTER -> {
                val prev = lastDragPoint ?: return
                val dLat = mapPoint.latitude - prev.latitude
                val dLng = mapPoint.longitude - prev.longitude
                val updated = current.map { GeoPoint(it.latitude + dLat, it.longitude + dLng) }
                shapePoints = updated
                onUpdateShapePoints(updated)
                lastDragPoint = mapPoint
            }

            ShapeDragKind.ROTATE -> {
                val prev = lastDragPoint ?: return
                val center = MathHelpers.calculateCenter(current)
                val oldAngle = MathHelpers.calculateBearing(center, prev)
                val newAngle = MathHelpers.calculateBearing(center, mapPoint)
                val diff = newAngle - oldAngle
                val updated = current.map { MathHelpers.rotatePoint(center, it, diff) }
                shapePoints = updated
                onUpdateShapePoints(updated)
                lastDragPoint = mapPoint
            }

            ShapeDragKind.RESIZE -> {
                val prev = lastDragPoint ?: return
                val center = MathHelpers.calculateCenter(current)
                val oldDist = MathHelpers.distanceInMeters(center, prev)
                val newDist = MathHelpers.distanceInMeters(center, mapPoint)
                if (oldDist > 0.0) {
                    val scale = newDist / oldDist
                    val updated = current.map { pt ->
                        val dist = MathHelpers.distanceInMeters(center, pt)
                        val bearing = MathHelpers.calculateBearing(center, pt)
                        MathHelpers.destinationPoint(center, dist * scale, bearing)
                    }
                    shapePoints = updated
                    onUpdateShapePoints(updated)
                }
                lastDragPoint = mapPoint
            }

            ShapeDragKind.NONE -> Unit
        }
    }

    private fun distSq(x1: Int, y1: Int, x2: Float, y2: Float): Float {
        val dx = x1 - x2
        val dy = y1 - y2
        return dx * dx + dy * dy
    }
}
