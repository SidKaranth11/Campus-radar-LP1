package com.campusassassin.radar.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class GeoMathTest {

    // ---- Haversine -------------------------------------------------------------------------

    @Test
    fun samePointIsZero() {
        assertEquals(0.0, GeoMath.haversineMeters(12.9, 77.5, 12.9, 77.5), 1e-9)
    }

    @Test
    fun oneDegreeOfLongitudeAtEquator() {
        // R * pi / 180 with R = 6,371,000 m
        assertEquals(111_194.93, GeoMath.haversineMeters(0.0, 0.0, 0.0, 1.0), 0.01)
    }

    @Test
    fun oneDegreeOfLatitude() {
        assertEquals(111_194.93, GeoMath.haversineMeters(0.0, 0.0, 1.0, 0.0), 0.01)
    }

    @Test
    fun londonToParis() {
        val d = GeoMath.haversineMeters(51.5074, -0.1278, 48.8566, 2.3522)
        assertEquals(343_556.0, d, 1.0)
    }

    @Test
    fun distanceIsSymmetric() {
        val ab = GeoMath.haversineMeters(10.0, 20.0, 10.5, 20.7)
        val ba = GeoMath.haversineMeters(10.5, 20.7, 10.0, 20.0)
        assertEquals(ab, ba, 1e-6)
    }

    @Test
    fun hundredMetresNorth() {
        // 100 m expressed as a latitude offset
        val dLat = 0.0008993216059187306
        assertEquals(100.0, GeoMath.haversineMeters(10.0, 20.0, 10.0 + dLat, 20.0), 0.001)
    }

    // ---- Bearing ---------------------------------------------------------------------------

    @Test
    fun cardinalBearings() {
        assertEquals(0.0, GeoMath.bearingDegrees(0.0, 0.0, 1.0, 0.0), 1e-6)    // north
        assertEquals(90.0, GeoMath.bearingDegrees(0.0, 0.0, 0.0, 1.0), 1e-6)   // east
        assertEquals(180.0, GeoMath.bearingDegrees(0.0, 0.0, -1.0, 0.0), 1e-6) // south
        assertEquals(270.0, GeoMath.bearingDegrees(0.0, 0.0, 0.0, -1.0), 1e-6) // west
    }

    @Test
    fun londonToParisBearing() {
        assertEquals(148.12, GeoMath.bearingDegrees(51.5074, -0.1278, 48.8566, 2.3522), 0.01)
    }

    @Test
    fun bearingIsAlwaysInRange() {
        for (lat in -80..80 step 20) for (lon in -170..170 step 34) {
            val b = GeoMath.bearingDegrees(0.5, 0.5, lat.toDouble(), lon.toDouble())
            assert(b >= 0.0 && b < 360.0) { "bearing $b out of range" }
        }
    }

    // ---- Helpers ---------------------------------------------------------------------------

    @Test
    fun normalizeDegrees() {
        assertEquals(10.0, GeoMath.normalizeDegrees(370.0), 1e-9)
        assertEquals(350.0, GeoMath.normalizeDegrees(-10.0), 1e-9)
        assertEquals(0.0, GeoMath.normalizeDegrees(360.0), 1e-9)
    }

    @Test
    fun normalizeNeverReturns360() {
        assert(GeoMath.normalizeDegrees(-1e-15) < 360.0)
        assert(GeoMath.normalizeDegrees(-1e-15) >= 0.0)
    }

    @Test
    fun compassPoints() {
        assertEquals("N", GeoMath.compassPoint(0.0))
        assertEquals("N", GeoMath.compassPoint(359.0))
        assertEquals("NE", GeoMath.compassPoint(45.0))
        assertEquals("E", GeoMath.compassPoint(90.0))
        assertEquals("SE", GeoMath.compassPoint(135.0))
        assertEquals("S", GeoMath.compassPoint(180.0))
        assertEquals("SW", GeoMath.compassPoint(225.0))
        assertEquals("W", GeoMath.compassPoint(270.0))
        assertEquals("NW", GeoMath.compassPoint(315.0))
    }

    @Test
    fun distanceFormatting() {
        assertEquals("120 m", GeoMath.formatDistance(120.4))
        assertEquals("999 m", GeoMath.formatDistance(999.9))
        assertEquals("1.4 km", GeoMath.formatDistance(1_400.0))
    }
}
