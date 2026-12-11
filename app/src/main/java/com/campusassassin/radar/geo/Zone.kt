package com.campusassassin.radar.geo

/**
 * Proximity zones from the brief:
 *  - HOT  : closer than 100 m
 *  - WARM : 100 m to 500 m (inclusive)
 *  - COLD : further than 500 m
 */
enum class Zone(val label: String, val hint: String) {
    COLD("COLD", "Prey is far away"),
    WARM("WARM", "Getting closer"),
    HOT("HOT", "Prey is right there");

    companion object {
        const val HOT_BELOW_M = 100.0
        const val WARM_UP_TO_M = 500.0

        fun fromDistance(meters: Double): Zone = when {
            meters < HOT_BELOW_M -> HOT
            meters <= WARM_UP_TO_M -> WARM
            else -> COLD
        }
    }
}
