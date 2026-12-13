package com.campusassassin.radar.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.campusassassin.radar.geo.GeoMath
import com.campusassassin.radar.geo.LatLon
import com.campusassassin.radar.geo.Zone
import com.campusassassin.radar.sensors.hasCompass
import com.campusassassin.radar.sensors.rememberCompassHeading
import com.campusassassin.radar.tracking.HuntController
import com.campusassassin.radar.tracking.HuntState
import com.campusassassin.radar.tracking.Prey
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun RadarScreen(
    approximateOnly: Boolean,
    gpsEnabled: Boolean,
    onRequestPrecise: () -> Unit,
    onOpenLocationSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
) {
    val context = LocalContext.current
    val snap by HuntState.state.collectAsState()
    val prey by Prey.position.collectAsState()

    val compassPresent = remember { hasCompass(context) }
    var compassOn by rememberSaveable { mutableStateOf(true) }
    var autoStarted by rememberSaveable { mutableStateOf(false) }

    // Begin hunting as soon as the radar is first shown. The GPS itself lives in HuntService,
    // so it keeps running when this screen goes away. (A one-shot flag stops us from silently
    // restarting a hunt the user has already stopped from the notification.)
    LaunchedEffect(Unit) {
        if (!autoStarted) {
            autoStarted = true
            HuntController.start(context)
        }
    }

    val compassHeading by rememberCompassHeading(
        enabled = compassOn && compassPresent,
        position = snap.position,
    )

    val notificationsOn = NotificationManagerCompat.from(context).areNotificationsEnabled()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = "CAMPUS RADAR",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            letterSpacing = 4.sp,
            color = MaterialTheme.colorScheme.primary,
        )

        if (!gpsEnabled) {
            Notice(
                message = "Location is switched off on this phone, so no GPS fixes can arrive.",
                action = "Open settings",
                onAction = onOpenLocationSettings,
            )
        }
        if (approximateOnly) {
            Notice(
                message = "Only approximate location was granted. The radar will be too coarse to hunt with.",
                action = "Allow precise",
                onAction = onRequestPrecise,
            )
        }
        if (!notificationsOn) {
            Notice(
                message = "Notifications are blocked. Tracking still works, but the hunt notification will not show.",
                action = "Open settings",
                onAction = onOpenAppSettings,
            )
        }

        ZoneBanner(zone = snap.zone)

        RadarView(
            distanceM = snap.distanceM,
            bearingDeg = snap.bearingDeg,
            headingDeg = compassHeading,
            zone = snap.zone,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f),
        )

        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = "DISTANCE",
                value = snap.distanceM?.let { GeoMath.formatDistance(it) } ?: "—",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "BEARING",
                value = snap.bearingDeg?.let { "${it.roundToInt() % 360}° ${GeoMath.compassPoint(it)}" } ?: "—",
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            StatCard(
                label = "GPS ACCURACY",
                value = snap.accuracyM?.let { "±${it.roundToInt()} m" } ?: "—",
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = "HEADING",
                value = when {
                    !compassPresent -> "no sensor"
                    !compassOn -> "off"
                    else -> compassHeading?.let { "${it.roundToInt() % 360}°" } ?: "…"
                },
                modifier = Modifier.weight(1f),
            )
        }

        Text(
            text = "You   ${snap.position?.let(::formatLatLon) ?: "waiting for GPS…"}\n" +
                "${Prey.NAME}  ${formatLatLon(prey)}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Button(
            onClick = { if (snap.hunting) HuntController.stop(context) else HuntController.start(context) },
            modifier = Modifier.fillMaxWidth(),
            colors = if (snap.hunting) {
                ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error,
                    contentColor = MaterialTheme.colorScheme.onError,
                )
            } else {
                ButtonDefaults.buttonColors()
            },
        ) {
            Text(if (snap.hunting) "Stop hunting" else "Start hunting")
        }

        Row(verticalAlignment = Alignment.CenterVertically) {
            Switch(
                checked = compassOn && compassPresent,
                onCheckedChange = { compassOn = it },
                enabled = compassPresent,
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (compassPresent) "Rotate radar with compass" else "Compass not available on this phone",
                color = MaterialTheme.colorScheme.onBackground,
            )
        }

        Text(
            text = "Hold the phone flat for the steadiest compass. The hunt keeps running when you " +
                "minimise the app; end it with Stop here or in the notification.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        // Visible only in debuggable builds (the GitHub-built APK), hidden in a release build.
        if (isDebuggableBuild(context)) {
            DevToolsPanel(userPosition = snap.position)
        }
        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun ZoneBanner(zone: Zone?) {
    val color = zoneColor(zone)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = color.copy(alpha = 0.16f),
        border = BorderStroke(1.5.dp, color),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = zone?.label ?: "SEARCHING",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = color,
            )
            Text(
                text = zone?.hint ?: "Waiting for GPS fix…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                letterSpacing = 1.5.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun Notice(message: String, action: String, onAction: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant),
    ) {
        Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 4.dp)) {
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            TextButton(onClick = onAction) { Text(action) }
        }
    }
}

private fun formatLatLon(p: LatLon): String =
    String.format(Locale.US, "%.5f, %.5f", p.lat, p.lon)
