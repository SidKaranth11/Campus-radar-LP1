package com.campusassassin.radar.geo

import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/** A plain latitude/longitude pair in decimal degrees (WGS84). */
data class LatLon(val lat: Double, val lon: Double)

/** Pure-Kotlin geodesy helpers. No Android dependencies, so they are unit-testable on the JVM. */
object GeoMath {

    /** Mean Earth radius in metres. */
    const val EARTH_RADIUS_M = 6_371_000.0

    private val COMPASS_POINTS = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")

    /**
     * Great-circle distance between two points, in metres (Haversine formula).
     *
     *   a = sin²(Δφ/2) + cos φ1 · cos φ2 · sin²(Δλ/2)
     *   d = 2R · atan2(√a, √(1−a))
     */
    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dPhi = Math.toRadians(lat2 - lat1)
        val dLambda = Math.toRadians(lon2 - lon1)

        val a = sin(dPhi / 2).pow(2) + cos(phi1) * cos(phi2) * sin(dLambda / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_M * c
    }

    fun haversineMeters(from: LatLon, to: LatLon): Double =
        haversineMeters(from.lat, from.lon, to.lat, to.lon)

    /**
     * Initial bearing (forward azimuth) from point 1 to point 2, in degrees clockwise
     * from TRUE north, normalised to [0, 360).
     *
     *   θ = atan2( sin Δλ · cos φ2 , cos φ1 · sin φ2 − sin φ1 · cos φ2 · cos Δλ )
     */
    fun bearingDegrees(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val phi1 = Math.toRadians(lat1)
        val phi2 = Math.toRadians(lat2)
        val dLambda = Math.toRadians(lon2 - lon1)

        val y = sin(dLambda) * cos(phi2)
        val x = cos(phi1) * sin(phi2) - sin(phi1) * cos(phi2) * cos(dLambda)
        return normalizeDegrees(Math.toDegrees(atan2(y, x)))
    }

    fun bearingDegrees(from: LatLon, to: LatLon): Double =
        bearingDegrees(from.lat, from.lon, to.lat, to.lon)

    /**
     * The point reached by travelling [distanceMeters] from [from] along a great circle,
     * starting in direction [bearingDegrees] (clockwise from true north). Inverse of
     * [haversineMeters] + [bearingDegrees]. Used by the developer tools to drop the prey
     * "80 m north-east of me".
     *
     *   φ2 = asin( sin φ1 · cos δ + cos φ1 · sin δ · cos θ )
     *   λ2 = λ1 + atan2( sin θ · sin δ · cos φ1 , cos δ − sin φ1 · sin φ2 )      δ = d / R
     */
    fun destinationPoint(from: LatLon, bearingDegrees: Double, distanceMeters: Double): LatLon {
        val phi1 = Math.toRadians(from.lat)
        val lambda1 = Math.toRadians(from.lon)
        val theta = Math.toRadians(bearingDegrees)
        val delta = distanceMeters / EARTH_RADIUS_M

        val sinPhi2 = sin(phi1) * cos(delta) + cos(phi1) * sin(delta) * cos(theta)
        val phi2 = asin(sinPhi2.coerceIn(-1.0, 1.0))
        val lambda2 = lambda1 + atan2(
            sin(theta) * sin(delta) * cos(phi1),
            cos(delta) - sin(phi1) * sin(phi2),
        )

        // Wrap longitude into [-180, 180).
        val lon = ((Math.toDegrees(lambda2) + 540.0) % 360.0 + 360.0) % 360.0 - 180.0
        return LatLon(Math.toDegrees(phi2), lon)
    }

    /** Maps any angle onto [0, 360). */
    fun normalizeDegrees(degrees: Double): Double {
        val r = degrees % 360.0
        val shifted = if (r < 0) r + 360.0 else r
        // A tiny negative input (e.g. -1e-15) rounds up to exactly 360.0 when shifted.
        return if (shifted >= 360.0) 0.0 else shifted
    }

    /** 8-point compass label for a bearing: N, NE, E, SE, S, SW, W, NW. */
    fun compassPoint(bearingDegrees: Double): String {
        val index = ((normalizeDegrees(bearingDegrees) + 22.5) / 45.0).toInt() % 8
        return COMPASS_POINTS[index]
    }

    /** "85 m" below 1 km, "1.4 km" above. */
    fun formatDistance(meters: Double): String =
        if (meters < 1000.0) "${meters.toInt()} m" else String.format(java.util.Locale.US, "%.1f km", meters / 1000.0)
}
