package com.campusassassin.radar.tracking

import com.campusassassin.radar.geo.LatLon

/**
 * The hardcoded prey location for the first version of the app.
 *
 * >>> CHANGE THESE TWO NUMBERS to a real spot on YOUR campus before demoing. <<<
 * (Long-press a spot in Google Maps and tap the coordinates to copy them.)
 *
 * The default below is a placeholder, not a real campus.
 */
object Prey {
    const val NAME = "Prey"
    const val LATITUDE = 12.971599
    const val LONGITUDE = 77.594566

    val position = LatLon(LATITUDE, LONGITUDE)
}
