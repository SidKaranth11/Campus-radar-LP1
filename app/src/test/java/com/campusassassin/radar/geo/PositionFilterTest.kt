package com.campusassassin.radar.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PositionFilterTest {

    @Test
    fun firstFixPassesThrough() {
        val f = MovingAverageFilter(5)
        val out = f.update(LatLon(10.0, 20.0))
        assertEquals(10.0, out.lat, 1e-12)
        assertEquals(20.0, out.lon, 1e-12)
    }

    @Test
    fun averagesWithinWindow() {
        val f = MovingAverageFilter(3)
        f.update(LatLon(0.0, 0.0))
        f.update(LatLon(3.0, 6.0))
        val out = f.update(LatLon(6.0, 12.0))
        assertEquals(3.0, out.lat, 1e-12)
        assertEquals(6.0, out.lon, 1e-12)
    }

    @Test
    fun oldFixesFallOutOfWindow() {
        val f = MovingAverageFilter(2)
        f.update(LatLon(100.0, 100.0)) // will be dropped
        f.update(LatLon(2.0, 4.0))
        val out = f.update(LatLon(4.0, 8.0))
        assertEquals(3.0, out.lat, 1e-12)
        assertEquals(6.0, out.lon, 1e-12)
    }

    @Test
    fun resetForgetsHistory() {
        val f = MovingAverageFilter(5)
        f.update(LatLon(50.0, 50.0))
        f.reset()
        val out = f.update(LatLon(1.0, 2.0))
        assertEquals(1.0, out.lat, 1e-12)
        assertEquals(2.0, out.lon, 1e-12)
    }

    @Test
    fun jitterIsReduced() {
        // True position is fixed; fixes jitter +/- 0.0001 deg (about 11 m).
        val truth = LatLon(12.0, 77.0)
        val jitter = doubleArrayOf(1e-4, -1e-4, 8e-5, -9e-5, 1e-4, -1e-4, 7e-5, -8e-5)
        val f = MovingAverageFilter(5)
        var worstRaw = 0.0
        var worstSmoothed = 0.0
        jitter.forEachIndexed { i, j ->
            val raw = LatLon(truth.lat + j, truth.lon - j)
            val smooth = f.update(raw)
            if (i >= 4) { // once the window is full
                worstRaw = maxOf(worstRaw, GeoMath.haversineMeters(truth, raw))
                worstSmoothed = maxOf(worstSmoothed, GeoMath.haversineMeters(truth, smooth))
            }
        }
        assertTrue("smoothed error $worstSmoothed should be below raw $worstRaw", worstSmoothed < worstRaw)
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsEmptyWindow() {
        MovingAverageFilter(0)
    }

    // ---- HeadingFilter ---------------------------------------------------------------------

    @Test
    fun headingFilterHandlesWrapAround() {
        val f = HeadingFilter(alpha = 0.5)
        f.update(359.0)
        val out = f.update(1.0)
        // Should land near 0/360, never near 180 (the naive average of 359 and 1 as numbers is 180).
        assertTrue("got $out", out < 5.0 || out > 355.0)
    }

    @Test
    fun headingFilterConvergesToSteadyInput() {
        val f = HeadingFilter(alpha = 0.3)
        f.update(0.0)
        var out = 0.0
        repeat(60) { out = f.update(90.0) }
        assertEquals(90.0, out, 0.5)
    }
}
