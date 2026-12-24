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
 * NothingOS's Sunrise/sunset widget (2 × 1 pill): a fixed wave for the day with the horizon
 * dotted through it, the sun as a red dot placed by the real sunrise and sunset (rising at the
 * left crossing, setting at the right one), and the sunrise and sunset times above the curve.
 * In polar night or midnight sun there are no times. Needs only a location ([LocationStore]);
 * tap: widget settings.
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
        // A fixed curve, the same everywhere (NothingOS): one wave over the day, the horizon
        // through its middle, so it crosses the horizon a quarter and three quarters along.
        // Measured from the Phone (4a) Pro (shares of the height): peak 0.375, troughs 0.765,
        // horizon 0.578, the curve inset 0.2 of the height from each end.
        val left = h * INSET
        val right = w - h * INSET
        val middle = h * (PEAK + TROUGH) / 2
        val amplitude = h * (TROUGH - PEAK) / 2
        fun x(f: Float) = left + (right - left) * f
        fun y(f: Float) = (middle - amplitude * cos(2 * PI * (f - 0.5))).toFloat()

        val horizonY = h * HORIZON
        val dotted =
            layers.paint(Paint.Style.STROKE, alpha = 170).apply {
                strokeWidth = layers.dp(1.5f)
                pathEffect = DashPathEffect(floatArrayOf(layers.dp(0.1f), layers.dp(4f)), 0f)
            }
        layers.foregroundCanvas.drawLine(left, horizonY, right, horizonY, dotted)

        val curve = Path()
        for (i in 0..SAMPLES) {
            val f = i.toFloat() / SAMPLES
            if (i == 0) curve.moveTo(x(f), y(f)) else curve.lineTo(x(f), y(f))
        }
        layers.foregroundCanvas.drawPath(
            curve,
            layers.paint(Paint.Style.STROKE, alpha = 150).apply { strokeWidth = layers.dp(1.5f) },
        )

        // The sun: sunrise at the left crossing, noon at the peak, sunset at the right crossing,
        // the night either side; without a sunrise or sunset (polar night, midnight sun) it just
        // follows the clock.
        val zone = ZoneId.systemDefault()
        val today = LocalDate.now(zone)
        val start = today.atStartOfDay(zone).toInstant().toEpochMilli()
        val end = today.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli()
        val now = System.currentTimeMillis()
        val (rise, set) = SunMath.riseAndSet(place.latitude, place.longitude, today, zone)
        val f =
            (if (rise != null && set != null && set > rise) {
                when {
                    now < rise -> 0.25f * (now - start) / (rise - start).coerceAtLeast(1)
                    now < set -> 0.25f + 0.5f * (now - rise) / (set - rise).coerceAtLeast(1)
                    else -> 0.75f + 0.25f * (now - set) / (end - set).coerceAtLeast(1)
                }
            } else {
                (now - start).toFloat() / (end - start)
            }).coerceIn(0f, 1f)
        layers.accentCanvas.drawCircle(x(f), y(f), h * 0.055f, layers.paint())

        // Sunrise and sunset above the curve, left and right
        val text = layers.textPaint(h * 0.15f)
        if (rise != null) {
            text.textAlign = Paint.Align.LEFT
            layers.foregroundCanvas.drawText(time(context, rise), left, h * 0.27f, text)
        }
        if (set != null) {
            text.textAlign = Paint.Align.RIGHT
            layers.foregroundCanvas.drawText(time(context, set), right, h * 0.27f, text)
        }
    }

    private fun time(context: Context, epochMillis: Long): String =
        DateFormat.getTimeFormat(context).format(Date(epochMillis))

    private companion object {
        /** Points drawn along the curve. */
        const val SAMPLES = 96
        /** The curve, as shares of the widget's height (NothingOS). */
        const val PEAK = 0.375f
        const val TROUGH = 0.765f
        const val HORIZON = 0.57f
        const val INSET = 0.2f
    }
}

/** Centred text for "Set location" and similar. */
internal fun drawCentredText(layers: WidgetLayers, text: String, w: Float, h: Float) {
    val paint = layers.textPaint(minOf(w, h) * 0.14f).apply { textAlign = Paint.Align.CENTER }
    val y = h / 2 - (paint.descent() + paint.ascent()) / 2
    layers.foregroundCanvas.drawText(text, w / 2, y, paint)
}
