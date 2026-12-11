package com.campusassassin.radar.geo

import org.junit.Assert.assertEquals
import org.junit.Test

class ZoneTest {
    @Test
    fun hotBelowOneHundred() {
        assertEquals(Zone.HOT, Zone.fromDistance(0.0))
        assertEquals(Zone.HOT, Zone.fromDistance(99.99))
    }

    @Test
    fun warmBetweenOneHundredAndFiveHundredInclusive() {
        assertEquals(Zone.WARM, Zone.fromDistance(100.0))
        assertEquals(Zone.WARM, Zone.fromDistance(250.0))
        assertEquals(Zone.WARM, Zone.fromDistance(500.0))
    }

    @Test
    fun coldBeyondFiveHundred() {
        assertEquals(Zone.COLD, Zone.fromDistance(500.01))
        assertEquals(Zone.COLD, Zone.fromDistance(12_000.0))
    }
}
