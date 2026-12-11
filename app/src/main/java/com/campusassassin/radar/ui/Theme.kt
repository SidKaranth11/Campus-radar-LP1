package com.campusassassin.radar.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.campusassassin.radar.geo.Zone

private val RadarColorScheme = darkColorScheme(
    primary = Color(0xFF39FF88),
    onPrimary = Color(0xFF00210F),
    background = Color(0xFF05100A),
    onBackground = Color(0xFFD7FFE6),
    surface = Color(0xFF0B1A12),
    onSurface = Color(0xFFD7FFE6),
    surfaceVariant = Color(0xFF12281C),
    onSurfaceVariant = Color(0xFF9CC9AE),
    error = Color(0xFFFF5252),
    onError = Color(0xFF2B0000),
)

@Composable
fun RadarTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RadarColorScheme, content = content)
}

/** One colour per proximity zone, used by the banner, the prey blip and the connector line. */
fun zoneColor(zone: Zone?): Color = when (zone) {
    Zone.COLD -> Color(0xFF4FC3F7)
    Zone.WARM -> Color(0xFFFFB74D)
    Zone.HOT -> Color(0xFFFF5252)
    null -> Color(0xFF6E8F7C)
}
