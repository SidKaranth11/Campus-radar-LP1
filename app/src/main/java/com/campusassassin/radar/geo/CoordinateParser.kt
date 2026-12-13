package com.campusassassin.radar.geo

/**
 * Turns what a person typed (or pasted) into a validated [LatLon].
 *
 * Accepts either two separate values, or one pasted pair in the latitude box with the
 * longitude box left empty, which is how Google Maps copies a point:
 *
 *     "12.971599, 77.594566"      "12.971599 77.594566"
 */
object CoordinateParser {

    sealed interface Result {
        data class Ok(val position: LatLon) : Result
        data class Error(val message: String) : Result
    }

    private val SEPARATORS = Regex("[,;\\s]+")

    fun parse(latText: String, lonText: String): Result {
        var latPart = latText.trim()
        var lonPart = lonText.trim()

        // A "lat, lon" pair pasted into the latitude box.
        if (lonPart.isEmpty() && latPart.isNotEmpty()) {
            val pieces = latPart.split(SEPARATORS).filter { it.isNotEmpty() }
            if (pieces.size == 2) {
                latPart = pieces[0]
                lonPart = pieces[1]
            }
        }

        if (latPart.isEmpty() || lonPart.isEmpty()) {
            return Result.Error("Enter both latitude and longitude.")
        }

        // toDoubleOrNull() happily accepts "NaN" and "Infinity", so check finiteness too.
        val lat = latPart.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: return Result.Error("Latitude must be a number, for example 12.971599.")
        val lon = lonPart.toDoubleOrNull()?.takeIf { it.isFinite() }
            ?: return Result.Error("Longitude must be a number, for example 77.594566.")

        if (lat < -90.0 || lat > 90.0) {
            return Result.Error("Latitude must be between -90 and 90.")
        }
        if (lon < -180.0 || lon > 180.0) {
            return Result.Error("Longitude must be between -180 and 180.")
        }
        return Result.Ok(LatLon(lat, lon))
    }
}
