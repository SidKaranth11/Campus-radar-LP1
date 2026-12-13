package com.campusassassin.radar.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class DestinationPointTest {

    private val start = LatLon(12.971599, 77.594566)

    /** Smallest angle between two bearings, so 359.9999 and 0.0 count as equal. */
    private fun angleDiff(a: Double, b: Double): Double {
        val d = abs(a - b) % 360.0
        return if (d > 180.0) 360.0 - d else d
    }

    @Test
    fun roundTripsDistanceAndBearing() {
        val bearings = listOf(0.0, 45.0, 90.0, 135.0, 180.0, 225.0, 270.0, 315.0)
        val distances = listOf(20.0, 80.0, 400.0, 700.0, 5_000.0)
        for (bearing in bearings) {
            for (distance in distances) {
                val p = GeoMath.destinationPoint(start, bearing, distance)
                assertEquals(
                    "distance for bearing $bearing, $distance m",
                    distance, GeoMath.haversineMeters(start, p), 0.01,
                )
                assertEquals(
                    "bearing for bearing $bearing, $distance m",
                    0.0, angleDiff(bearing, GeoMath.bearingDegrees(start, p)), 0.001,
                )
            }
        }
    }

    @Test
    fun zeroDistanceReturnsTheSamePoint() {
        val p = GeoMath.destinationPoint(start, 123.0, 0.0)
        assertEquals(start.lat, p.lat, 1e-12)
        assertEquals(start.lon, p.lon, 1e-12)
    }

    @Test
    fun northRaisesLatitudeAndEastRaisesLongitude() {
        val north = GeoMath.destinationPoint(start, 0.0, 100.0)
        assertTrue(north.lat > start.lat)
        assertEquals(start.lon, north.lon, 1e-9)

        val east = GeoMath.destinationPoint(start, 90.0, 100.0)
        assertTrue(east.lon > start.lon)
        assertEquals(start.lat, east.lat, 1e-6)
    }

    @Test
    fun longitudeWrapsAcrossTheAntimeridian() {
        val p = GeoMath.destinationPoint(LatLon(0.0, 179.9999), 90.0, 100.0)
        assertTrue("got ${p.lon}", p.lon >= -180.0 && p.lon < -179.0)
    }

    @Test
    fun placedPreyLandsInTheZoneTheDeveloperPanelPromises() {
        val expected = mapOf(
            20.0 to Zone.HOT, 80.0 to Zone.HOT,
            150.0 to Zone.WARM, 300.0 to Zone.WARM, 450.0 to Zone.WARM,
            700.0 to Zone.COLD, 1_500.0 to Zone.COLD,
        )
        for ((meters, zone) in expected) {
            val prey = GeoMath.destinationPoint(start, 45.0, meters)
            assertEquals("zone at $meters m", zone, Zone.fromDistance(GeoMath.haversineMeters(start, prey)))
        }
    }
}
