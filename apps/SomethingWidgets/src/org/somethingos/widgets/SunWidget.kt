/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.content.Context
import android.content.Intent
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.Path
import android.text.format.DateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * The sun's height above the horizon, worked out on the device (NOAA's simplified equations,
 * good to a fraction of a degree), so the sun widget needs no internet.
 */
object SunMath {
    /** Elevation in degrees at [epochMillis] for [latitude], [longitude]. */
    fun elevation(latitude: Double, longitude: Double, epochMillis: Long): Double {
        val days = epochMillis / 86_400_000.0 // days since 1970-01-01 UTC
        val utcHours = (days - Math.floor(days)) * 24
        val gamma = 2 * PI / 365 * (dayOfYearOf(epochMillis) - 1 + (utcHours - 12) / 24)
        val eqTime =
            229.18 *
                (0.000075 + 0.001868 * cos(gamma) - 0.032077 * sin(gamma) -
                    0.014615 * cos(2 * gamma) - 0.040849 * sin(2 * gamma))
        val decl =
            0.006918 - 0.399912 * cos(gamma) + 0.070257 * sin(gamma) - 0.006758 * cos(2 * gamma) +
                0.000907 * sin(2 * gamma) - 0.002697 * cos(3 * gamma) + 0.00148 * sin(3 * gamma)
        // True solar time in minutes, then the hour angle
        val solarMinutes = utcHours * 60 + eqTime + 4 * longitude
        val hourAngle = Math.toRadians(solarMinutes / 4 - 180)
        val lat = Math.toRadians(latitude)
        val cosZenith = sin(lat) * sin(decl) + cos(lat) * cos(decl) * cos(hourAngle)
        return 90 - Math.toDegrees(Math.acos(cosZenith.coerceIn(-1.0, 1.0)))
    }

    private fun dayOfYearOf(epochMillis: Long): Int =
        java.time.Instant.ofEpochMilli(epochMillis).atZone(ZoneId.of("UTC")).dayOfYear

    /** Sunrise and sunset ("official": centre 0.833° below the horizon) on [date], or null. */
    fun riseAndSet(
        latitude: Double,
        longitude: Double,
        date: LocalDate,
        zone: ZoneId,
    ): Pair<Long?, Long?> {
        val start = date.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = date.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        var rise: Long? = null
        var set: Long? = null
        var previous = elevation(latitude, longitude, start) + HORIZON
        var t = start
        while (t < end) {
            val next = minOf(t + STEP_MS, end)
            val value = elevation(latitude, longitude, next) + HORIZON
            if (previous < 0 && value >= 0 && rise == null) rise = crossing(t, next, previous, value)
            if (previous >= 0 && value < 0 && set == null) set = crossing(t, next, previous, value)
            previous = value
            t = next
        }
        return rise to set
    }

    private fun crossing(t0: Long, t1: Long, v0: Double, v1: Double): Long =
        t0 + ((t1 - t0) * (-v0 / (v1 - v0))).toLong()

    private const val HORIZON = 0.833
    private const val STEP_MS = 2 * 60_000L
}

/**
 * NothingOS's Sunrise/sunset widget (2 × 1 pill): the sun's height over today as a curve, the
 * horizon as a dotted line, the sun as a red dot where it is now, and the sunrise and sunset
 * times above the curve. In polar night or midnight sun there are no times (the curve stays
 * below or above the line). Needs only a location ([LocationStore]); tap: widget settings.
 */
class SunWidget : CanvasWidget() {
    override val hasPillSizes = true

    override fun tapIntent(context: Context, appWidgetId: Int) =
        WidgetSettingsActivity.intent(context, appWidgetId)

    // Redrawn every half hour so the sun moves along the curve
    override fun onEnabled(context: Context) = WidgetUpdateJob.schedule(context)

    override fun onDisabled(context: Context) = WidgetUpdateJob.cancelIfUnused(context)

    override fun describe(context: Context, appWidgetId: Int): String {
        val place = LocationStore.current(context) ?: return context.getString(R.string.widget_set_location)
        val (rise, set) = SunMath.riseAndSet(place.latitude, place.longitude, LocalDate.now(), ZoneId.systemDefault())
        return context.getString(
            R.string.widget_sun_description,
            rise?.let { time(context, it) } ?: "–",
            set?.let { time(context, it) } ?: "–",
        )
    }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val w = layers.width.toFloat()
        val h = layers.height.toFloat()
        val place = LocationStore.current(context)
        if (place == null) {
            drawCentredText(layers, context.getString(R.string.widget_set_location), w, h)
            return
        }
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val dayLength = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli() - start

        // The curve sits in the lower part, the times above it (the user's NothingOS layout)
        val left = h * 0.45f
        val right = w - h * 0.45f
        val top = h * 0.42f
        val bottom = h * 0.86f
        val samples = (0..SAMPLES).map { i ->
            SunMath.elevation(place.latitude, place.longitude, start + dayLength * i / SAMPLES)
        }
        // Scaled to the day's own range, horizon (0°) mapped in proportion, so even a low
        // winter sun fills the height
        val highest = max(samples.maxOrNull() ?: 1.0, 1.0)
        val lowest = minOf(samples.minOrNull() ?: -1.0, -1.0)
        fun y(elevation: Double) =
            (bottom - (elevation - lowest) / (highest - lowest) * (bottom - top)).toFloat()
        fun x(fraction: Double) = (left + (right - left) * fraction).toFloat()

        val horizonY = y(0.0).coerceIn(top, bottom)
        val dotted =
            layers.paint(Paint.Style.STROKE, alpha = 170).apply {
                strokeWidth = layers.dp(1.5f)
                pathEffect = DashPathEffect(floatArrayOf(layers.dp(0.1f), layers.dp(4f)), 0f)
            }
        layers.foregroundCanvas.drawLine(left, horizonY, right, horizonY, dotted)

        val curve = Path()
        samples.forEachIndexed { i, elevation ->
            val px = x(i.toDouble() / SAMPLES)
            val py = y(elevation)
            if (i == 0) curve.moveTo(px, py) else curve.lineTo(px, py)
        }
        layers.foregroundCanvas.drawPath(
            curve,
            layers.paint(Paint.Style.STROKE, alpha = 150).apply { strokeWidth = layers.dp(1.5f) },
        )

        // The sun, now
        val now = System.currentTimeMillis()
        val fraction = ((now - start).toDouble() / dayLength).coerceIn(0.0, 1.0)
        val sunElevation = SunMath.elevation(place.latitude, place.longitude, now)
        layers.accentCanvas.drawCircle(x(fraction), y(sunElevation), h * 0.055f, layers.paint())

        // Sunrise and sunset above the curve, left and right
        val (rise, set) = SunMath.riseAndSet(place.latitude, place.longitude, today, zone)
        val text = layers.textPaint(h * 0.15f)
        if (rise != null) {
            text.textAlign = Paint.Align.LEFT
            layers.foregroundCanvas.drawText(time(context, rise), left, h * 0.3f, text)
        }
        if (set != null) {
            text.textAlign = Paint.Align.RIGHT
            layers.foregroundCanvas.drawText(time(context, set), right, h * 0.3f, text)
        }
    }

    private fun time(context: Context, epochMillis: Long): String =
        DateFormat.getTimeFormat(context).format(Date(epochMillis))

    private companion object {
        /** Points on the day's curve (every 15 minutes). */
        const val SAMPLES = 96
    }
}

/** Centred text for "Set location" and similar. */
internal fun drawCentredText(layers: WidgetLayers, text: String, w: Float, h: Float) {
    val paint = layers.textPaint(minOf(w, h) * 0.14f).apply { textAlign = Paint.Align.CENTER }
    val y = h / 2 - (paint.descent() + paint.ascent()) / 2
    layers.foregroundCanvas.drawText(text, w / 2, y, paint)
}
