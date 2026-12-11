package com.campusassassin.radar.geo

/**
 * Smooths raw GPS fixes. The service only talks to this interface, so the moving average
 * below can be swapped for a Kalman filter later without touching anything else.
 */
interface PositionFilter {
    /**
     * @param fix        raw position from the GPS
     * @param accuracyM  reported horizontal accuracy in metres (1-sigma-ish), if known
     * @param timeMs     timestamp of the fix, if known
     * @return the smoothed position
     */
    fun update(fix: LatLon, accuracyM: Float? = null, timeMs: Long = 0L): LatLon

    fun reset()
}

/**
 * Simple moving average over the last [windowSize] fixes.
 *
 * Averaging latitude and longitude independently is fine at campus scale (a few hundred
 * metres). It would break across the 180° meridian, which is irrelevant here.
 */
class MovingAverageFilter(private val windowSize: Int = 5) : PositionFilter {

    init {
        require(windowSize >= 1) { "windowSize must be >= 1" }
    }

    private val window = ArrayDeque<LatLon>()

    override fun update(fix: LatLon, accuracyM: Float?, timeMs: Long): LatLon {
        window.addLast(fix)
        while (window.size > windowSize) window.removeFirst()

        var latSum = 0.0
        var lonSum = 0.0
        for (p in window) {
            latSum += p.lat
            lonSum += p.lon
        }
        return LatLon(latSum / window.size, lonSum / window.size)
    }

    override fun reset() = window.clear()
}

/**
 * Low-pass filter for compass headings.
 *
 * Headings wrap at 360°, so averaging the raw numbers is wrong (359° and 1° would average
 * to 180°). We filter the unit vector (sin, cos) instead and convert back with atan2.
 */
class HeadingFilter(private val alpha: Double = 0.15) {
    private var sinAcc = 0.0
    private var cosAcc = 0.0
    private var initialised = false

    fun update(headingDegrees: Double): Double {
        val rad = Math.toRadians(headingDegrees)
        val s = kotlin.math.sin(rad)
        val c = kotlin.math.cos(rad)
        if (!initialised) {
            sinAcc = s
            cosAcc = c
            initialised = true
        } else {
            sinAcc += alpha * (s - sinAcc)
            cosAcc += alpha * (c - cosAcc)
        }
        return GeoMath.normalizeDegrees(Math.toDegrees(kotlin.math.atan2(sinAcc, cosAcc)))
    }

    fun reset() {
        initialised = false
    }
}
