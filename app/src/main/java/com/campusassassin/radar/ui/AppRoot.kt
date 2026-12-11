package com.campusassassin.radar.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver

/** What the app currently knows about location access. */
enum class LocationAccess { PRECISE, APPROXIMATE, DENIED, DENIED_PERMANENTLY }

/**
 * Owns the runtime-permission flow and decides which screen to show:
 *
 *   granted (precise or approximate) -> RadarScreen
 *   denied                           -> PermissionScreen (can re-ask)
 *   denied for good                  -> PermissionScreen (sends the user to app settings)
 *
 * Permission state is re-read every time the app resumes, so coming back from the system
 * settings screen "just works" without a restart.
 */
@Composable
fun AppRoot() {
    val activity = LocalContext.current as ComponentActivity

    var asked by rememberSaveable { mutableStateOf(false) }
    var access by remember { mutableStateOf(readAccess(activity, asked)) }
    var gpsOn by remember { mutableStateOf(isLocationSwitchedOn(activity)) }
    val askedNow by rememberUpdatedState(asked)

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) {
        asked = true
        access = readAccess(activity, askedBefore = true)
    }
    val requestPermissions = { launcher.launch(permissionsToRequest()) }

    // First launch: ask straight away rather than showing a screen that only has a button.
    LaunchedEffect(Unit) {
        if (access == LocationAccess.DENIED && !asked) requestPermissions()
    }

    DisposableEffect(activity) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                access = readAccess(activity, askedNow)
                gpsOn = isLocationSwitchedOn(activity)
            }
        }
        activity.lifecycle.addObserver(observer)
        onDispose { activity.lifecycle.removeObserver(observer) }
    }

    when (access) {
        LocationAccess.PRECISE, LocationAccess.APPROXIMATE -> RadarScreen(
            approximateOnly = access == LocationAccess.APPROXIMATE,
            gpsEnabled = gpsOn,
            onRequestPrecise = { requestPermissions() },
            onOpenLocationSettings = {
                activity.startActivity(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
            },
            onOpenAppSettings = { openAppSettings(activity) },
        )

        LocationAccess.DENIED, LocationAccess.DENIED_PERMANENTLY -> PermissionScreen(
            permanentlyDenied = access == LocationAccess.DENIED_PERMANENTLY,
            onRequest = { requestPermissions() },
            onOpenSettings = { openAppSettings(activity) },
        )
    }
}

private fun permissionsToRequest(): Array<String> = buildList {
    add(Manifest.permission.ACCESS_FINE_LOCATION)
    add(Manifest.permission.ACCESS_COARSE_LOCATION)
    // Android 13+: without this the hunt notification is silently suppressed.
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        add(Manifest.permission.POST_NOTIFICATIONS)
    }
}.toTypedArray()

private fun readAccess(activity: ComponentActivity, askedBefore: Boolean): LocationAccess {
    fun granted(permission: String) =
        ContextCompat.checkSelfPermission(activity, permission) == PackageManager.PERMISSION_GRANTED

    return when {
        granted(Manifest.permission.ACCESS_FINE_LOCATION) -> LocationAccess.PRECISE
        granted(Manifest.permission.ACCESS_COARSE_LOCATION) -> LocationAccess.APPROXIMATE
        // After a denial, "should show rationale" turns false once Android has stopped
        // showing the dialog (second denial or "Don't ask again").
        askedBefore && !ActivityCompat.shouldShowRequestPermissionRationale(
            activity,
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) -> LocationAccess.DENIED_PERMANENTLY

        else -> LocationAccess.DENIED
    }
}

private fun isLocationSwitchedOn(context: Context): Boolean {
    val manager = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
    return LocationManagerCompat.isLocationEnabled(manager)
}

private fun openAppSettings(context: Context) {
    context.startActivity(
        Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", context.packageName, null)),
    )
}
