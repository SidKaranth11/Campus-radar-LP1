package com.campusassassin.radar.sensors

import android.content.Context
import android.hardware.GeomagneticField
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.campusassassin.radar.geo.HeadingFilter
import com.campusassassin.radar.geo.LatLon
import kotlin.math.abs

/** True when the device has the sensor fusion needed for a compass. */
fun hasCompass(context: Context): Boolean =
    context.getSystemService(SensorManager::class.java)
        ?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR) != null

/**
 * Live TRUE-north heading of the top of the phone, in degrees clockwise from north,
 * or null when disabled / unavailable.
 *
 * - Uses TYPE_ROTATION_VECTOR (gyro + accelerometer + magnetometer fusion), which is far
 *   steadier than reading the raw magnetometer.
 * - The sensor reports MAGNETIC north; GPS bearings are relative to TRUE north, so we add
 *   the local magnetic declination once we know roughly where we are.
 * - If the phone is held upright instead of flat, the axes are remapped so the heading
 *   follows where the back of the phone points.
 * - A circular low-pass filter ([HeadingFilter]) removes shake without breaking at 0/360.
 */
@Composable
fun rememberCompassHeading(enabled: Boolean, position: LatLon?): State<Float?> {
    val context = LocalContext.current
    val heading = remember { mutableStateOf<Float?>(null) }
    val latestPosition = rememberUpdatedState(position)

    DisposableEffect(enabled) {
        val sensorManager = context.getSystemService(SensorManager::class.java)
        val sensor = sensorManager?.getDefaultSensor(Sensor.TYPE_ROTATION_VECTOR)

        if (!enabled || sensorManager == null || sensor == null) {
            heading.value = null
            return@DisposableEffect onDispose { }
        }

        val filter = HeadingFilter(alpha = 0.15)
        val rotation = FloatArray(9)
        val remapped = FloatArray(9)
        val orientation = FloatArray(3)

        // Declination changes over kilometres, not seconds: recompute at most every 10 s.
        var declination = 0f
        var declinationAt = 0L

        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                SensorManager.getRotationMatrixFromVector(rotation, event.values)

                // rotation[8] is how much the screen faces up/down: ~1 when flat, ~0 when upright.
                val matrix = if (abs(rotation[8]) < 0.7f) {
                    SensorManager.remapCoordinateSystem(
                        rotation, SensorManager.AXIS_X, SensorManager.AXIS_Z, remapped,
                    )
                    remapped
                } else {
                    rotation
                }
                SensorManager.getOrientation(matrix, orientation)
                var degrees = Math.toDegrees(orientation[0].toDouble())

                val pos = latestPosition.value
                val now = System.currentTimeMillis()
                if (pos != null && now - declinationAt > 10_000L) {
                    declination = GeomagneticField(pos.lat.toFloat(), pos.lon.toFloat(), 0f, now).declination
                    declinationAt = now
                }
                degrees += declination

                heading.value = filter.update(degrees).toFloat()
            }

            override fun onAccuracyChanged(changed: Sensor?, accuracy: Int) = Unit
        }

        sensorManager.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { sensorManager.unregisterListener(listener) }
    }

    return heading
}
