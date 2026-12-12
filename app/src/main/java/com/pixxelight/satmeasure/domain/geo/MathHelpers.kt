package com.pixxelight.satmeasure.domain.geo

import com.pixxelight.satmeasure.domain.model.GeoPoint
import kotlin.math.abs
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

object MathHelpers {

    private const val MEAN_EARTH_RADIUS_METERS = 6371000.0
    private const val WGS84_EARTH_RADIUS_METERS = 6378137.0

    fun calculateCenter(points: List<GeoPoint>): GeoPoint {
        if (points.isEmpty()) return GeoPoint(0.0, 0.0)
        var lat = 0.0
        var lng = 0.0
        for (p in points) {
            lat += p.latitude
            lng += p.longitude
        }
        return GeoPoint(lat / points.size, lng / points.size)
    }

    /**
     * Calculates the destination point given a start point, distance (meters), and bearing (degrees).
     */
    fun destinationPoint(start: GeoPoint, distanceMeters: Double, bearingDegrees: Double): GeoPoint {
        val r = MEAN_EARTH_RADIUS_METERS
        val lat1 = Math.toRadians(start.latitude)
        val lon1 = Math.toRadians(start.longitude)
        val bearing = Math.toRadians(bearingDegrees)

        val lat2 = asin(
            sin(lat1) * cos(distanceMeters / r) + cos(lat1) * sin(distanceMeters / r) * cos(bearing)
        )
        val lon2 = lon1 + atan2(
            sin(bearing) * sin(distanceMeters / r) * cos(lat1),
            cos(distanceMeters / r) - sin(lat1) * sin(lat2)
        )

        return GeoPoint(Math.toDegrees(lat2), Math.toDegrees(lon2))
    }

    /**
     * Calculates distance between two points in meters using the Haversine formula.
     */
    fun distanceInMeters(p1: GeoPoint, p2: GeoPoint): Double {
        val r = MEAN_EARTH_RADIUS_METERS
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val dLat = Math.toRadians(p2.latitude - p1.latitude)
        val dLon = Math.toRadians(p2.longitude - p1.longitude)

        val a = sin(dLat / 2) * sin(dLat / 2) +
                cos(lat1) * cos(lat2) *
                sin(dLon / 2) * sin(dLon / 2)
        val c = 2 * atan2(sqrt(a), sqrt((1 - a).coerceAtLeast(0.0)))

        return r * c
    }

    fun generateCirclePolygon(center: GeoPoint, radiusMeters: Double, segments: Int = 64): List<GeoPoint> {
        val points = mutableListOf<GeoPoint>()
        for (i in 0 until segments) {
            val angle = (360.0 / segments) * i
            points.add(destinationPoint(center, radiusMeters, angle))
        }
        return points
    }

    /**
     * Calculates the initial bearing from point p1 to point p2 in degrees [0, 360).
     */
    fun calculateBearing(p1: GeoPoint, p2: GeoPoint): Double {
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val dLon = Math.toRadians(p2.longitude - p1.longitude)

        val y = sin(dLon) * cos(lat2)
        val x = cos(lat1) * sin(lat2) - sin(lat1) * cos(lat2) * cos(dLon)
        val bearing = atan2(y, x)
        return (Math.toDegrees(bearing) + 360.0) % 360.0
    }

    /**
     * Rotates a point around a center point by a given angle in degrees.
     */
    fun rotatePoint(center: GeoPoint, point: GeoPoint, angleDegrees: Double): GeoPoint {
        val distance = distanceInMeters(center, point)
        if (distance == 0.0) return point
        val currentBearing = calculateBearing(center, point)
        val newBearing = (currentBearing + angleDegrees + 360.0) % 360.0
        return destinationPoint(center, distance, newBearing)
    }

    /**
     * Calculates the geographic midpoint between two points.
     */
    fun midPoint(p1: GeoPoint, p2: GeoPoint): GeoPoint {
        val dLon = Math.toRadians(p2.longitude - p1.longitude)
        val lat1 = Math.toRadians(p1.latitude)
        val lat2 = Math.toRadians(p2.latitude)
        val lon1 = Math.toRadians(p1.longitude)

        val bx = cos(lat2) * cos(dLon)
        val by = cos(lat2) * sin(dLon)
        val lat3 = atan2(sin(lat1) + sin(lat2), sqrt((cos(lat1) + bx) * (cos(lat1) + bx) + by * by))
        val lon3 = lon1 + atan2(by, cos(lat1) + bx)

        return GeoPoint(Math.toDegrees(lat3), Math.toDegrees(lon3))
    }

    /**
     * Calculates Area (m^2) and Perimeter (m) for a given list of geographic points.
     */
    fun calculatePolygonMeasurements(points: List<GeoPoint>): Pair<Double, Double> {
        if (points.size < 3) return Pair(0.0, calculatePerimeter(points))

        var area = 0.0
        val r = WGS84_EARTH_RADIUS_METERS

        // Ensure closed polygon
        val pts = if (points.first() != points.last()) points + points.first() else points

        if (pts.size > 2) {
            var sum = 0.0
            for (i in 0 until pts.size - 1) {
                val p1 = pts[i]
                val p2 = pts[i + 1]
                val x1 = Math.toRadians(p1.longitude)
                val y1 = Math.toRadians(p1.latitude)
                val x2 = Math.toRadians(p2.longitude)
                val y2 = Math.toRadians(p2.latitude)

                sum += (x2 - x1) * (2 + sin(y1) + sin(y2))
            }
            area = abs(sum * r * r / 2.0)
        }

        return Pair(area, calculatePerimeter(points))
    }

    /**
     * Calculates the perimeter (length) of the polygon in meters.
     */
    fun calculatePerimeter(points: List<GeoPoint>): Double {
        if (points.size < 2) return 0.0
        var perimeter = 0.0
        for (i in 0 until points.size - 1) {
            perimeter += distanceInMeters(points[i], points[i + 1])
        }
        if (points.size > 2) {
            perimeter += distanceInMeters(points.last(), points.first())
        }
        return perimeter
    }

    /**
     * Douglas-Peucker simplification to keep freehand Draw paths smooth without excessive vertices.
     * [toleranceMeters] controls the maximum perpendicular deviation allowed.
     */
    fun simplifyPath(points: List<GeoPoint>, toleranceMeters: Double = 1.5): List<GeoPoint> {
        if (points.size <= 3 || toleranceMeters <= 0.0) return points

        var maxDistance = 0.0
        var maxIndex = 0
        val first = points.first()
        val last = points.last()

        for (i in 1 until points.lastIndex) {
            val dist = perpendicularDistanceMeters(points[i], first, last)
            if (dist > maxDistance) {
                maxDistance = dist
                maxIndex = i
            }
        }

        return if (maxDistance > toleranceMeters) {
            val left = simplifyPath(points.subList(0, maxIndex + 1), toleranceMeters)
            val right = simplifyPath(points.subList(maxIndex, points.size), toleranceMeters)
            left.dropLast(1) + right
        } else {
            listOf(first, last)
        }
    }

    private fun perpendicularDistanceMeters(
        point: GeoPoint,
        lineStart: GeoPoint,
        lineEnd: GeoPoint
    ): Double {
        val segLen = distanceInMeters(lineStart, lineEnd)
        if (segLen < 1e-6) return distanceInMeters(point, lineStart)

        // Local equirectangular projection around lineStart for fast segment projection
        val cosLat = cos(Math.toRadians(lineStart.latitude))
        val metersPerDegLat = 111320.0
        val metersPerDegLng = 111320.0 * cosLat

        val px = (point.longitude - lineStart.longitude) * metersPerDegLng
        val py = (point.latitude - lineStart.latitude) * metersPerDegLat
        val dx = (lineEnd.longitude - lineStart.longitude) * metersPerDegLng
        val dy = (lineEnd.latitude - lineStart.latitude) * metersPerDegLat

        val lenSq = dx * dx + dy * dy
        if (lenSq < 1e-9) return sqrt(px * px + py * py)

        val t = ((px * dx + py * dy) / lenSq).coerceIn(0.0, 1.0)
        val projX = t * dx
        val projY = t * dy
        val diffX = px - projX
        val diffY = py - projY
        return sqrt(diffX * diffX + diffY * diffY)
    }
}
