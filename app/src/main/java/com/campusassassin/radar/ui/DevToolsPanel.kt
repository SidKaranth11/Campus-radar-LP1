package com.campusassassin.radar.ui

import android.content.Context
import android.content.pm.ApplicationInfo
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusassassin.radar.geo.CoordinateParser
import com.campusassassin.radar.geo.GeoMath
import com.campusassassin.radar.geo.LatLon
import com.campusassassin.radar.geo.Zone
import com.campusassassin.radar.tracking.HuntState
import com.campusassassin.radar.tracking.Prey
import java.util.Locale

/** True for debug builds (the APK from the GitHub workflow). Release builds hide the panel. */
fun isDebuggableBuild(context: Context): Boolean =
    (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0

private val DIRECTIONS = listOf(
    "N" to 0.0, "NE" to 45.0, "E" to 90.0, "SE" to 135.0,
    "S" to 180.0, "SW" to 225.0, "W" to 270.0, "NW" to 315.0,
)

/** Chosen to sit well inside each zone, away from the 100 m / 500 m edges where GPS jitter flips it. */
private val DISTANCES_M = listOf(20, 80, 150, 300, 450, 700, 1500)

private data class Feedback(val text: String, val isError: Boolean)

private fun formatCoord(value: Double): String = String.format(Locale.US, "%.6f", value)

/**
 * Developer tools, so every zone can be tested without walking around campus:
 *
 *  1. Type or paste exact prey coordinates, or
 *  2. drop the prey a chosen distance and direction from where the phone currently is.
 *
 * The prey position is saved on the phone. The radar, the zone banner and the notification
 * all follow the new prey immediately (the notification within one GPS interval, ~3 s).
 */
@Composable
fun DevToolsPanel(userPosition: LatLon?, modifier: Modifier = Modifier) {
    val prey by Prey.position.collectAsState()
    val isCustom = prey != Prey.default

    var expanded by rememberSaveable { mutableStateOf(false) }
    var latText by remember { mutableStateOf(formatCoord(prey.lat)) }
    var lonText by remember { mutableStateOf(formatCoord(prey.lon)) }
    var directionIndex by rememberSaveable { mutableStateOf(0) }
    var feedback by remember { mutableStateOf<Feedback?>(null) }

    // Keep the text boxes in step with the prey, whichever button moved it.
    LaunchedEffect(prey) {
        latText = formatCoord(prey.lat)
        lonText = formatCoord(prey.lon)
    }

    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "DEVELOPER TOOLS",
                        style = MaterialTheme.typography.labelSmall,
                        letterSpacing = 1.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = if (isCustom) "Prey position: custom" else "Prey position: default",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                TextButton(onClick = { expanded = !expanded }) {
                    Text(if (expanded) "Hide" else "Show")
                }
            }

            if (expanded) {
                Text(
                    text = "Set prey coordinates",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                OutlinedTextField(
                    value = latText,
                    onValueChange = { latText = it },
                    label = { Text("Latitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = lonText,
                    onValueChange = { lonText = it },
                    label = { Text("Longitude") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text(
                    text = "Tip: paste a pair copied from Google Maps (12.97, 77.59) into the latitude box and leave longitude empty.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Button(
                        onClick = {
                            when (val result = CoordinateParser.parse(latText, lonText)) {
                                is CoordinateParser.Result.Ok -> {
                                    val p = result.position
                                    Prey.set(p)
                                    HuntState.onPreyChanged()
                                    // Show the parsed values even if the prey did not actually change.
                                    latText = formatCoord(p.lat)
                                    lonText = formatCoord(p.lon)
                                    feedback = Feedback(
                                        "Prey moved to ${formatCoord(p.lat)}, ${formatCoord(p.lon)}.",
                                        isError = false,
                                    )
                                }

                                is CoordinateParser.Result.Error ->
                                    feedback = Feedback(result.message, isError = true)
                            }
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Apply") }

                    OutlinedButton(
                        onClick = {
                            Prey.resetToDefault()
                            HuntState.onPreyChanged()
                            feedback = Feedback("Prey reset to the default location.", isError = false)
                        },
                        modifier = Modifier.weight(1f),
                    ) { Text("Reset default") }
                }

                Text(
                    text = "Place prey near me",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (userPosition == null) {
                        "Needs a GPS fix: start hunting and wait for your position to appear."
                    } else {
                        "Pick a direction (from true north), then tap a distance."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DIRECTIONS.forEachIndexed { index, (label, _) ->
                        FilterChip(
                            selected = index == directionIndex,
                            onClick = { directionIndex = index },
                            label = { Text(label) },
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    DISTANCES_M.forEach { meters ->
                        val zone = Zone.fromDistance(meters.toDouble())
                        AssistChip(
                            enabled = userPosition != null,
                            onClick = {
                                val here = userPosition
                                if (here != null) {
                                    val (directionLabel, bearing) = DIRECTIONS[directionIndex]
                                    Prey.set(GeoMath.destinationPoint(here, bearing, meters.toDouble()))
                                    HuntState.onPreyChanged()
                                    feedback = Feedback(
                                        "Prey placed $meters m $directionLabel of you (${zone.label}).",
                                        isError = false,
                                    )
                                }
                            },
                            label = { Text("$meters m · ${zone.label}") },
                        )
                    }
                }

                feedback?.let {
                    Text(
                        text = it.text,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (it.isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                    )
                }
            }
        }
    }
}
