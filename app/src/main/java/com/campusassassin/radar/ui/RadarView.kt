package com.campusassassin.radar.ui

import android.graphics.Paint
import android.graphics.Typeface
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.campusassassin.radar.geo.Zone
import kotlin.math.cos
import kotlin.math.sin

/** Distance represented by the outer edge of the radar. Anything further is pinned to the rim. */
const val RADAR_RANGE_M = 600.0

/**
 * The radar. No map: you are the white dot in the centre, the prey is a blip placed by
 * distance (radius) and direction (angle).
 *
 * Angles on screen are measured clockwise from "up".
 *  - With a compass heading, up = where the phone points, so the prey blip sits at
 *    (bearing to prey) - (heading), and the red "N" marker swings to true north.
 *  - Without one (compass off / no sensor), up = true north.
 *
 * Rings are drawn at the zone boundaries (100 m and 500 m) and at the radar edge (600 m).
 */
@Composable
fun RadarView(
    distanceM: Double?,
    bearingDeg: Double?,
    headingDeg: Float?,
    zone: Zone?,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "radar")
    val sweepDeg by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(animation = tween(durationMillis = 3600, easing = LinearEasing)),
        label = "sweep",
    )
    val pulse by transition.animateFloat(
        initialValue = 0.55f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    val textPaint = remember {
        Paint().apply {
            isAntiAlias = true
            textAlign = Paint.Align.CENTER
            typeface = Typeface.DEFAULT_BOLD
        }
    }

    val gridColor = Color(0xFF1E6B45)
    val sweepColor = Color(0xFF39FF88)
    val preyColor = zoneColor(zone)

    Canvas(modifier = modifier) {
        val c = center
        val radius = size.minDimension / 2f * 0.94f

        // Screen angle of true north (clockwise from up). Phone pointing east (90°) => north is at -90°.
        val northScreenDeg = -(headingDeg ?: 0f).toDouble()

        // Disc
        drawCircle(Color(0xFF07160E), radius, c)

        // Range rings: 100 m, 500 m, 600 m (edge)
        val ringMeters = doubleArrayOf(Zone.HOT_BELOW_M, Zone.WARM_UP_TO_M, RADAR_RANGE_M)
        for (m in ringMeters) {
            drawCircle(
                color = gridColor,
                radius = (radius * (m / RADAR_RANGE_M)).toFloat(),
                center = c,
                style = Stroke(width = 1.5.dp.toPx()),
            )
        }

        // Cardinal spokes, rotating with the compass
        for (k in 0 until 4) {
            drawLine(
                color = gridColor.copy(alpha = 0.7f),
                start = c,
                end = polar(c, radius, northScreenDeg + k * 90.0),
                strokeWidth = 1.dp.toPx(),
            )
        }

        // Ring labels (fixed to the screen, upper-right of each ring)
        textPaint.color = 0xFF7CFFB0.toInt()
        textPaint.textSize = 10.sp.toPx()
        drawIntoCanvas { canvas ->
            for ((m, label) in listOf(Zone.HOT_BELOW_M to "100 m", Zone.WARM_UP_TO_M to "500 m")) {
                val p = polar(c, (radius * (m / RADAR_RANGE_M)).toFloat(), 45.0)
                canvas.nativeCanvas.drawText(label, p.x + 4.dp.toPx(), p.y - 2.dp.toPx(), textPaint)
            }
        }

        // Sweep: a bright leading line with a fading tail
        for (i in 0 until 28) {
            val angle = sweepDeg.toDouble() - i * 1.6
            drawLine(
                color = sweepColor.copy(alpha = 0.40f * (1f - i / 28f)),
                start = c,
                end = polar(c, radius, angle),
                strokeWidth = 3.dp.toPx(),
            )
        }

        // Prey blip
        if (distanceM != null && bearingDeg != null) {
            val relativeDeg = bearingDeg - (headingDeg ?: 0f)
            val outOfRange = distanceM > RADAR_RANGE_M
            val fraction = (distanceM / RADAR_RANGE_M).coerceAtMost(1.0)
            val r = (radius * fraction).toFloat().coerceAtMost(radius * 0.96f)
            val blip = polar(c, r, relativeDeg)

            drawLine(
                color = preyColor.copy(alpha = 0.35f),
                start = c,
                end = blip,
                strokeWidth = 1.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f)),
            )
            // Pulsing halo
            drawCircle(
                color = preyColor.copy(alpha = 0.30f * pulse),
                radius = 9.dp.toPx() + 12.dp.toPx() * pulse,
                center = blip,
            )
            // Solid dot, or a hollow ring when the prey is beyond the radar range
            drawCircle(
                color = preyColor,
                radius = 6.dp.toPx(),
                center = blip,
                style = if (outOfRange) Stroke(width = 2.5.dp.toPx()) else Fill,
            )
        }

        // You: white dot at the centre, with a short tick showing where the phone points
        if (headingDeg != null) {
            drawLine(
                color = Color.White,
                start = c,
                end = Offset(c.x, c.y - 20.dp.toPx()),
                strokeWidth = 2.dp.toPx(),
            )
        }
        drawCircle(Color.White, 6.dp.toPx(), c)

        // North marker, on top of everything so the prey cannot hide it
        val northPos = polar(c, radius * 0.88f, northScreenDeg)
        drawCircle(Color(0xFF05100A), 11.dp.toPx(), northPos)
        textPaint.color = 0xFFFF5252.toInt()
        textPaint.textSize = 13.sp.toPx()
        drawIntoCanvas { canvas ->
            // Nudge down by ~a third of the text height so the "N" looks vertically centred.
            canvas.nativeCanvas.drawText("N", northPos.x, northPos.y + textPaint.textSize * 0.35f, textPaint)
        }
    }
}

/** Point at [radius] pixels from [center], at [screenAngleDeg] clockwise from "up". */
private fun polar(center: Offset, radius: Float, screenAngleDeg: Double): Offset {
    val a = Math.toRadians(screenAngleDeg)
    return Offset(
        x = center.x + (radius * sin(a)).toFloat(),
        y = center.y - (radius * cos(a)).toFloat(),
    )
}
