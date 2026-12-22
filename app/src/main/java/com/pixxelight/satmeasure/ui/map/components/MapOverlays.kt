package com.pixxelight.satmeasure.ui.map.components

import android.content.Context
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.Dash
import com.google.android.gms.maps.model.Gap
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.PatternItem
import com.google.maps.android.compose.GoogleMapComposable
import com.google.maps.android.compose.Marker
import com.google.maps.android.compose.Polygon
import com.google.maps.android.compose.Polyline
import com.pixxelight.satmeasure.domain.geo.MathHelpers
import com.pixxelight.satmeasure.domain.model.GeoPoint
import com.pixxelight.satmeasure.ui.map.SearchedPlace
import com.pixxelight.satmeasure.ui.map.models.ShapeType

@Composable
@GoogleMapComposable
fun PinsMapOverlay(
    context: Context,
    pinPoints: List<GeoPoint>,
    isActivelyPlacing: Boolean = false,
    previewTarget: LatLng? = null
) {
    if (pinPoints.isEmpty()) return

    val latLngPoints = remember(pinPoints) { pinPoints.map { it.toLatLng() } }
    val pinIconCache = remember { mutableMapOf<Int, BitmapDescriptor>() }
    val guideDashPattern: List<PatternItem> = remember { listOf(Dash(26f), Gap(16f)) }
    val closingDashPattern: List<PatternItem> = remember { listOf(Dash(16f), Gap(16f)) }

    if (isActivelyPlacing) {
        // 1. Live translucent fill when >= 3 pins (no harsh solid closing bar while placing)
        if (latLngPoints.size >= 3) {
            Polygon(
                points = latLngPoints,
                fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.34f),
                strokeColor = Color.Transparent,
                strokeWidth = 0f,
                zIndex = 0f
            )

            // Soft dashed auto-closing line (Last Pin -> Pin 1) unless explicitly closed already
            val first = latLngPoints.first()
            val last = latLngPoints.last()
            if (first != last) {
                Polyline(
                    points = listOf(last, first),
                    color = Color.White.copy(alpha = 0.5f),
                    width = 6f,
                    pattern = closingDashPattern,
                    zIndex = 1f
                )
            }
        }

        // 2. Crisp solid white line along all placed edges (Pin 1 -> Pin 2 -> ... -> Last Pin)
        if (latLngPoints.size >= 2) {
            Polyline(
                points = latLngPoints,
                color = Color.White,
                width = 10f,
                zIndex = 2f
            )
        }

        // 3. Live broken/dashed rubber-band guide line (Last Pin -> Crosshair / Snap Target)
        if (previewTarget != null) {
            val last = latLngPoints.last()
            if (last != previewTarget) {
                Polyline(
                    points = listOf(last, previewTarget),
                    color = Color.White.copy(alpha = 0.92f),
                    width = 8f,
                    pattern = guideDashPattern,
                    zIndex = 2f
                )
            }
        }
    } else {
        // Completed / saved plot: full solid white closed border
        if (latLngPoints.size >= 3) {
            Polygon(
                points = latLngPoints,
                fillColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                strokeColor = Color.White,
                strokeWidth = 10f,
                zIndex = 1f
            )
        } else if (latLngPoints.size == 2) {
            Polyline(
                points = latLngPoints,
                color = Color.White,
                width = 10f,
                zIndex = 1f
            )
        }
    }

    // Never render a duplicate marker on top of an earlier pin (e.g. legacy saved closed loops where last == first)
    val seenPositions = mutableSetOf<LatLng>()
    latLngPoints.forEachIndexed { index, latLng ->
        if (!seenPositions.add(latLng)) return@forEachIndexed
        val pinNumber = index + 1
        key("pin-$pinNumber") {
            val icon = pinIconCache.getOrPut(pinNumber) {
                BitmapDescriptorFactory.fromBitmap(createNumberedPinBitmap(context, pinNumber))
            }
            val markerState = rememberUpdatedMarkerState(latLng)
            Marker(
                state = markerState,
                icon = icon,
                anchor = Offset(0.5f, 1.0f),
                flat = false,
                zIndex = 3f,
                onClick = { true }
            )
        }
    }
}

@Composable
@GoogleMapComposable
fun DrawMapOverlay(
    drawPoints: List<GeoPoint>
) {
    if (drawPoints.size < 2) return

    val latLngPoints = remember(drawPoints) { drawPoints.map { it.toLatLng() } }

    if (latLngPoints.size >= 3) {
        Polygon(
            points = latLngPoints,
            fillColor = MaterialTheme.colorScheme.error.copy(alpha = 0.4f),
            strokeColor = Color.White,
            strokeWidth = 7f
        )
    } else {
        Polyline(
            points = latLngPoints,
            color = Color.White,
            width = 7f
        )
    }
}

@Composable
@GoogleMapComposable
fun ShapesMapOverlay(
    context: Context,
    shapePoints: List<GeoPoint>,
    selectedShape: ShapeType,
    isShapeDropped: Boolean,
    showEditHandles: Boolean
) {
    if (!isShapeDropped || shapePoints.isEmpty()) return

    val renderLatLngs = remember(shapePoints, selectedShape) {
        val renderPoints = if (selectedShape == ShapeType.CIRCLE && shapePoints.size == 4) {
            val center = MathHelpers.calculateCenter(shapePoints)
            val radius = MathHelpers.distanceInMeters(center, shapePoints[0])
            MathHelpers.generateCirclePolygon(center, radius)
        } else {
            shapePoints
        }
        renderPoints.map { it.toLatLng() }
    }

    if (renderLatLngs.size >= 3) {
        Polygon(
            points = renderLatLngs,
            fillColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.4f),
            strokeColor = Color.White,
            strokeWidth = 7f
        )
    }

    if (showEditHandles) {
        val nodeIcon = remember { BitmapDescriptorFactory.fromBitmap(createShapeNodeBitmap()) }
        val centerIcon = remember { BitmapDescriptorFactory.fromBitmap(createCenterNodeBitmap()) }
        val rotateIcon = remember { BitmapDescriptorFactory.fromBitmap(createRotateNodeBitmap(context)) }
        val resizeIcon = remember { BitmapDescriptorFactory.fromBitmap(createResizeNodeBitmap(context)) }

        shapePoints.forEachIndexed { index, point ->
            key("shape-node-$index") {
                val markerState = rememberUpdatedMarkerState(point.toLatLng())
                Marker(
                    state = markerState,
                    icon = nodeIcon,
                    anchor = Offset(0.5f, 0.5f),
                    flat = true,
                    zIndex = 2f,
                    onClick = { true }
                )
            }
        }

        val centerPoint = MathHelpers.calculateCenter(shapePoints)
        key("shape-center") {
            val centerState = rememberUpdatedMarkerState(centerPoint.toLatLng())
            Marker(
                state = centerState,
                icon = centerIcon,
                anchor = Offset(0.5f, 0.5f),
                flat = true,
                zIndex = 3f,
                onClick = { true }
            )
        }

        if (selectedShape != ShapeType.CIRCLE && shapePoints.size >= 3) {
            val rotateHandle = MathHelpers.midPoint(shapePoints[0], shapePoints[1])
            val oppIdx = shapePoints.size / 2
            val oppNextIdx = if (oppIdx + 1 < shapePoints.size) oppIdx + 1 else 0
            val resizeHandle = MathHelpers.midPoint(shapePoints[oppIdx], shapePoints[oppNextIdx])

            key("shape-rotate") {
                val rotateState = rememberUpdatedMarkerState(rotateHandle.toLatLng())
                Marker(
                    state = rotateState,
                    icon = rotateIcon,
                    anchor = Offset(0.5f, 0.5f),
                    flat = true,
                    zIndex = 3f,
                    onClick = { true }
                )
            }

            key("shape-resize") {
                val resizeState = rememberUpdatedMarkerState(resizeHandle.toLatLng())
                Marker(
                    state = resizeState,
                    icon = resizeIcon,
                    anchor = Offset(0.5f, 0.5f),
                    flat = true,
                    zIndex = 3f,
                    onClick = { true }
                )
            }
        }
    }
}

@Composable
@GoogleMapComposable
fun SearchedPlaceMapOverlay(
    context: Context,
    searchedPlace: SearchedPlace?
) {
    if (searchedPlace == null) return

    val (icon, anchorY) = remember(searchedPlace.name) {
        val (bitmap, tipAnchorY) = createSearchedPlacePinBitmap(context, searchedPlace.name)
        Pair(BitmapDescriptorFactory.fromBitmap(bitmap), tipAnchorY)
    }

    key("searched-place") {
        val markerState = rememberUpdatedMarkerState(searchedPlace.location.toLatLng())
        Marker(
            state = markerState,
            icon = icon,
            anchor = Offset(0.5f, anchorY),
            zIndex = 5f,
            onClick = { true }
        )
    }
}
