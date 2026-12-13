package com.campusassassin.radar.tracking

import android.content.Context
import android.content.SharedPreferences
import com.campusassassin.radar.geo.LatLon
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Where the prey is.
 *
 * The DEFAULT is the hardcoded campus coordinate below. For testing, the developer panel in
 * the app can override it at runtime (see ui/DevToolsPanel.kt); the override is saved on the
 * phone so it survives app restarts, and "Reset default" returns to the constants here.
 *
 * >>> Change LATITUDE / LONGITUDE to a real spot on YOUR campus for the final demo. <<<
 * (Long-press a spot in Google Maps and tap the coordinates to copy them.)
 * The default below is a placeholder, not a real campus.
 */
object Prey {
    const val NAME = "Prey"
    const val LATITUDE = 12.971599
    const val LONGITUDE = 77.594566

    val default = LatLon(LATITUDE, LONGITUDE)

    private const val PREFS_NAME = "prey_override"
    private const val KEY_LAT = "lat"
    private const val KEY_LON = "lon"

    private val _position = MutableStateFlow(default)

    /** Current prey position. Collect it in the UI; read `.value` anywhere else. */
    val position: StateFlow<LatLon> = _position.asStateFlow()

    private var prefs: SharedPreferences? = null

    /**
     * Loads a saved override, if any. Safe to call repeatedly and from both the Activity and
     * the Service (either may be the first to start in a fresh process).
     */
    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs = p

        val lat = p.getString(KEY_LAT, null)?.toDoubleOrNull()
        val lon = p.getString(KEY_LON, null)?.toDoubleOrNull()
        if (lat != null && lon != null &&
            lat.isFinite() && lon.isFinite() &&
            lat in -90.0..90.0 && lon in -180.0..180.0
        ) {
            _position.value = LatLon(lat, lon)
        }
    }

    /** Moves the prey and remembers it. Call [HuntState.onPreyChanged] afterwards. */
    fun set(position: LatLon) {
        _position.value = position
        // Doubles are stored as strings so no precision is lost (putFloat would round them).
        prefs?.edit()
            ?.putString(KEY_LAT, position.lat.toString())
            ?.putString(KEY_LON, position.lon.toString())
            ?.apply()
    }

    /** Forgets any override and goes back to the hardcoded default. */
    fun resetToDefault() {
        _position.value = default
        prefs?.edit()?.remove(KEY_LAT)?.remove(KEY_LON)?.apply()
    }
}
