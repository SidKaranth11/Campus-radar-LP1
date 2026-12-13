package com.campusassassin.radar.geo

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CoordinateParserTest {

    private fun ok(lat: String, lon: String): LatLon {
        val r = CoordinateParser.parse(lat, lon)
        assertTrue("expected Ok for '$lat' / '$lon' but got $r", r is CoordinateParser.Result.Ok)
        return (r as CoordinateParser.Result.Ok).position
    }

    private fun assertError(lat: String, lon: String) {
        val r = CoordinateParser.parse(lat, lon)
        assertTrue("expected Error for '$lat' / '$lon' but got $r", r is CoordinateParser.Result.Error)
    }

    @Test
    fun parsesTwoSeparateFields() {
        val p = ok("12.971599", "77.594566")
        assertEquals(12.971599, p.lat, 1e-12)
        assertEquals(77.594566, p.lon, 1e-12)
    }

    @Test
    fun trimsWhitespace() {
        val p = ok("  12.5 ", "\t77.25  ")
        assertEquals(12.5, p.lat, 1e-12)
        assertEquals(77.25, p.lon, 1e-12)
    }

    @Test
    fun acceptsNegativeValues() {
        val p = ok("-33.8688", "-151.2093")
        assertEquals(-33.8688, p.lat, 1e-12)
        assertEquals(-151.2093, p.lon, 1e-12)
    }

    @Test
    fun splitsAPastedPairWithComma() {
        val p = ok("12.971599, 77.594566", "")
        assertEquals(12.971599, p.lat, 1e-12)
        assertEquals(77.594566, p.lon, 1e-12)
    }

    @Test
    fun splitsAPastedPairWithSpace() {
        val p = ok("12.971599 77.594566", "   ")
        assertEquals(12.971599, p.lat, 1e-12)
        assertEquals(77.594566, p.lon, 1e-12)
    }

    @Test
    fun acceptsTheExactLimits() {
        ok("90", "180")
        ok("-90", "-180")
    }

    @Test
    fun rejectsMissingValues() {
        assertError("", "")
        assertError("12.9", "")
        assertError("", "77.5")
    }

    @Test
    fun rejectsNonNumbers() {
        assertError("abc", "77.5")
        assertError("12.9", "xyz")
        assertError("NaN", "77.5")
        assertError("12.9", "Infinity")
    }

    @Test
    fun rejectsOutOfRangeValues() {
        assertError("90.0001", "77.5")
        assertError("-91", "77.5")
        assertError("12.9", "180.5")
        assertError("12.9", "-181")
    }
}
