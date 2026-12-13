package com.campusassassin.radar.tracking

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.pm.ServiceInfo
import android.location.Location
import android.os.IBinder
import android.os.Looper
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.campusassassin.radar.MainActivity
import com.campusassassin.radar.R
import com.campusassassin.radar.geo.GeoMath
import com.campusassassin.radar.geo.LatLon
import com.campusassassin.radar.geo.MovingAverageFilter
import com.campusassassin.radar.geo.PositionFilter
import com.google.android.gms.location.FusedLocationProviderClient
import com.google.android.gms.location.LocationCallback
import com.google.android.gms.location.LocationRequest
import com.google.android.gms.location.LocationResult
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority

/**
 * Level 2: the GPS lives here, not in the Activity, so tracking continues while the app is
 * minimised or the screen is off. A persistent notification shows
 * "Hunting active – prey 120 m NE" and has a Stop button.
 *
 * Lifecycle:
 *   UI -> HuntController.start() -> startForegroundService -> onStartCommand
 *   notification Stop / UI Stop -> onDestroy -> location updates removed
 */
class HuntService : Service() {

    private lateinit var fused: FusedLocationProviderClient
    private lateinit var notificationManager: NotificationManager

    // Swap for a Kalman implementation later; nothing else needs to change.
    private val filter: PositionFilter = MovingAverageFilter(windowSize = 5)

    private var requestingUpdates = false

    private val callback = object : LocationCallback() {
        override fun onLocationResult(result: LocationResult) {
            result.lastLocation?.let { onFix(it) }
        }
    }

    override fun onCreate() {
        super.onCreate()
        Prey.init(applicationContext)
        fused =LocationServices.getFusedLocationProviderClient(this)
        notificationManager = getSystemService(NotificationManager::class.java)
        createChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            stopForeground(STOP_FOREGROUND_REMOVE)
            stopSelf()
            return START_NOT_STICKY
        }
        startHunting()
        // NOT_STICKY: if the OS kills us we do not want a background restart that could not
        // legally re-enter the foreground. The user simply taps Start again.
        return START_NOT_STICKY
    }

    private fun startHunting() {
        if (requestingUpdates) return

        if (!hasLocationPermission()) {
            stopSelf()
            return
        }

        try {
            ServiceCompat.startForeground(
                this,
                NOTIFICATION_ID,
                buildNotification(title = "Hunting active – acquiring GPS…", text = "Waiting for the first fix"),
                ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION,
            )
        } catch (e: SecurityException) {
            stopSelf()
            return
        }

        HuntState.started()
        filter.reset()

        // High accuracy, a fix roughly every 3 s (never faster than every 1 s).
        val request = LocationRequest.Builder(Priority.PRIORITY_HIGH_ACCURACY, UPDATE_INTERVAL_MS)
            .setMinUpdateIntervalMillis(MIN_UPDATE_INTERVAL_MS)
            .setWaitForAccurateLocation(false)
            .build()

        try {
            fused.requestLocationUpdates(request, callback, Looper.getMainLooper())
            requestingUpdates = true
        } catch (e: SecurityException) {
            stopSelf()
        }
    }

    private fun onFix(location: Location) {
        val smoothed = filter.update(
            fix = LatLon(location.latitude, location.longitude),
            accuracyM = if (location.hasAccuracy()) location.accuracy else null,
            timeMs = location.time,
        )
        val snapshot = HuntState.publishFix(
            smoothed = smoothed,
            accuracyM = if (location.hasAccuracy()) location.accuracy else null,
        )

        val distance = snapshot.distanceM ?: return
        val bearing = snapshot.bearingDeg ?: return
        val zone = snapshot.zone ?: return

        notificationManager.notify(
            NOTIFICATION_ID,
            buildNotification(
                title = "Hunting active – prey ${GeoMath.formatDistance(distance)} ${GeoMath.compassPoint(bearing)}",
                text = "Zone: ${zone.label}" + (snapshot.accuracyM?.let { " · GPS ±${it.toInt()} m" } ?: ""),
            ),
        )
    }

    private fun buildNotification(title: String, text: String): Notification {
        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            this,
            1,
            Intent(this, HuntService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_radar)
            .setContentTitle(title)
            .setContentText(text)
            .setContentIntent(openApp)
            .setOngoing(true)
            .setOnlyAlertOnce(true) // updates must not buzz every 3 seconds
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setForegroundServiceBehavior(NotificationCompat.FOREGROUND_SERVICE_IMMEDIATE)
            .addAction(0, getString(R.string.action_stop), stop)
            .build()
    }

    private fun createChannel() {
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.channel_hunt_name),
            NotificationManager.IMPORTANCE_LOW, // silent, but still visible
        ).apply {
            description = getString(R.string.channel_hunt_description)
            setShowBadge(false)
        }
        notificationManager.createNotificationChannel(channel)
    }

    private fun hasLocationPermission(): Boolean =
        ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) ==
            PackageManager.PERMISSION_GRANTED

    override fun onDestroy() {
        if (requestingUpdates) {
            fused.removeLocationUpdates(callback)
            requestingUpdates = false
        }
        HuntState.stopped()
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        const val ACTION_STOP = "com.campusassassin.radar.action.STOP"
        private const val CHANNEL_ID = "hunt_tracking"
        private const val NOTIFICATION_ID = 1001
        private const val UPDATE_INTERVAL_MS = 3_000L
        private const val MIN_UPDATE_INTERVAL_MS = 1_000L
    }
}

/** Thin helpers so UI code never touches Intents directly. */
object HuntController {
    fun start(context: Context) {
        ContextCompat.startForegroundService(context, Intent(context, HuntService::class.java))
    }

    fun stop(context: Context) {
        context.stopService(Intent(context, HuntService::class.java))
    }
}
