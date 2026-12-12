package com.pixxelight.satmeasure.domain.geo

import com.pixxelight.satmeasure.domain.model.GeoPoint
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.PI

class MathHelpersTest {

    // Reference point in Jaipur, Rajasthan
    private val jaipur = GeoPoint(26.9124, 75.7873)

    @Test
    fun calculateCenter_returnsArithmeticMean() {
        val pts = listOf(
            GeoPoint(26.0, 75.0),
            GeoPoint(28.0, 77.0)
        )
        val center = MathHelpers.calculateCenter(pts)
        assertEquals(27.0, center.latitude, 1e-9)
        assertEquals(76.0, center.longitude, 1e-9)
    }

    @Test
    fun calculateCenter_emptyReturnsOrigin() {
        assertEquals(GeoPoint(0.0, 0.0), MathHelpers.calculateCenter(emptyList()))
    }

    @Test
    fun destinationPoint_and_distanceInMeters_roundTrip() {
        val target = MathHelpers.destinationPoint(jaipur, 500.0, 90.0)
        val dist = MathHelpers.distanceInMeters(jaipur, target)
        assertEquals(500.0, dist, 0.01)
    }

    @Test
    fun calculateBearing_cardinalDirections() {
        val north = MathHelpers.destinationPoint(jaipur, 1000.0, 0.0)
        val east = MathHelpers.destinationPoint(jaipur, 1000.0, 90.0)
        val south = MathHelpers.destinationPoint(jaipur, 1000.0, 180.0)
        val west = MathHelpers.destinationPoint(jaipur, 1000.0, 270.0)

        assertEquals(0.0, MathHelpers.calculateBearing(jaipur, north), 0.1)
        assertEquals(90.0, MathHelpers.calculateBearing(jaipur, east), 0.1)
        assertEquals(180.0, MathHelpers.calculateBearing(jaipur, south), 0.1)
        assertEquals(270.0, MathHelpers.calculateBearing(jaipur, west), 0.1)
    }

    @Test
    fun rotatePoint_rotatesBy90DegreesPreservingDistance() {
        val north = MathHelpers.destinationPoint(jaipur, 200.0, 0.0)
        val rotated = MathHelpers.rotatePoint(jaipur, north, 90.0)

        assertEquals(200.0, MathHelpers.distanceInMeters(jaipur, rotated), 0.01)
        assertEquals(90.0, MathHelpers.calculateBearing(jaipur, rotated), 0.1)
    }

    @Test
    fun midPoint_liesEquidistantFromEndpoints() {
        val end = MathHelpers.destinationPoint(jaipur, 1000.0, 45.0)
        val mid = MathHelpers.midPoint(jaipur, end)

        assertEquals(500.0, MathHelpers.distanceInMeters(jaipur, mid), 0.05)
        assertEquals(500.0, MathHelpers.distanceInMeters(mid, end), 0.05)
    }

    @Test
    fun calculatePolygonMeasurements_goldenValuesFor100mSquare() {
        // Construct a 100m x 100m square near Jaipur
        val p1 = jaipur
        val p2 = MathHelpers.destinationPoint(p1, 100.0, 90.0)
        val p3 = MathHelpers.destinationPoint(p2, 100.0, 180.0)
        val p4 = MathHelpers.destinationPoint(p1, 100.0, 180.0)

        val (area, perimeter) = MathHelpers.calculatePolygonMeasurements(listOf(p1, p2, p3, p4))

        // Golden check: ~10,000 m^2 (within 0.5% due to WGS84 vs mean radius) and ~400 m perimeter
        assertEquals(10022.4, area, 5.0)
        assertEquals(400.0, perimeter, 0.5)
    }

    @Test
    fun calculatePolygonMeasurements_goldenValuesForCircle() {
        val radius = 100.0
        val circle = MathHelpers.generateCirclePolygon(jaipur, radius)
        val (area, perimeter) = MathHelpers.calculatePolygonMeasurements(circle)

        val expectedArea = PI * radius * radius
        val expectedPerimeter = 2 * PI * radius

        assertEquals(expectedArea, area, expectedArea * 0.01)
        assertEquals(expectedPerimeter, perimeter, expectedPerimeter * 0.01)
    }

    @Test
    fun calculatePolygonMeasurements_fewerThan3PointsHasZeroArea() {
        val p2 = MathHelpers.destinationPoint(jaipur, 50.0, 90.0)
        val (area, perimeter) = MathHelpers.calculatePolygonMeasurements(listOf(jaipur, p2))

        assertEquals(0.0, area, 1e-9)
        assertEquals(50.0, perimeter, 0.01)
    }

    @Test
    fun simplifyPath_reducesCollinearPointsWhilePreservingCorners() {
        // Straight East line with 20 intermediate points, then turn North
        val line = (0..20).map { i ->
            MathHelpers.destinationPoint(jaipur, i * 10.0, 90.0)
        } + MathHelpers.destinationPoint(
            MathHelpers.destinationPoint(jaipur, 200.0, 90.0),
            100.0,
            0.0
        )

        val simplified = MathHelpers.simplifyPath(line, toleranceMeters = 1.5)
        assertEquals(3, simplified.size)
        assertEquals(line.first(), simplified.first())
        assertEquals(line.last(), simplified.last())
        assertTrue(MathHelpers.distanceInMeters(line[20], simplified[1]) < 1.0)
    }
}
