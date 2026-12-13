package com.campusassassin.radar.tracking

import com.campusassassin.radar.geo.GeoMath
import com.campusassassin.radar.geo.LatLon
import com.campusassassin.radar.geo.Zone
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Everything the UI needs to draw one frame of the radar. */
data class HuntSnapshot(
    val hunting: Boolean = false,
    /** Smoothed hunter position, null until the first GPS fix arrives. */
    val position: LatLon? = null,
    val accuracyM: Float? = null,
    val distanceM: Double? = null,
    /** Bearing hunter -> prey in degrees clockwise from true north. */
    val bearingDeg: Double? = null,
    val zone: Zone? = null,
    val fixCount: Int = 0,
)

/**
 * Process-wide hand-off between HuntService (which owns the GPS) and the Compose UI.
 *
 * A service and an activity live in the same process, so a StateFlow singleton is the
 * simplest correct bridge: the service writes, the UI collects. If the process dies,
 * the service dies with it, so there is no stale-state problem to solve.
 */
object HuntState {
    private val _state = MutableStateFlow(HuntSnapshot())
    val state: StateFlow<HuntSnapshot> = _state.asStateFlow()

    fun started() {
        _state.value = HuntSnapshot(hunting = true)
    }

    fun stopped() {
        _state.value = HuntSnapshot(hunting = false)
    }

    /** Computes distance, bearing and zone for a (smoothed) position and publishes them. */
    fun publishFix(smoothed: LatLon, accuracyM: Float?): HuntSnapshot {
        val current = _state.value
        val next = withPrey(current, smoothed).copy(
            hunting = true,
            accuracyM = accuracyM,
            fixCount = current.fixCount + 1,
        )
        _state.value = next
        return next
    }

    /**
     * The prey was moved (developer panel). Recompute distance, bearing and zone straight
     * away from the last known position instead of waiting up to 3 s for the next GPS fix.
     * Does nothing until the first fix has arrived; that fix will use the new prey anyway.
     */
    fun onPreyChanged() {
        val current = _state.value
        val position = current.position ?: return
        _state.value = withPrey(current, position)
    }

    private fun withPrey(base: HuntSnapshot, position: LatLon): HuntSnapshot {
        val prey = Prey.position.value
        val distance = GeoMath.haversineMeters(position, prey)
        return base.copy(
            position = position,
            distanceM = distance,
            bearingDeg = GeoMath.bearingDegrees(position, prey),
            zone = Zone.fromDistance(distance),
        )
    }
}
