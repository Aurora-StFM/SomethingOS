/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.RectF
import android.provider.CalendarContract
import android.provider.MediaStore
import android.util.TypedValue
import android.widget.RemoteViews
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import java.util.TimeZone
import kotlin.math.roundToInt

/*
 * The widgets added to match NothingOS's set (docs/design/widgets.md): each is one size and
 * design, like NothingOS's own, and the widget picker groups them into families (Clock,
 * Weather, Battery, ...) by their `org.somethingos.widget.family` meta-data.
 */

// ---- Shared bits ------------------------------------------------------------------------------

/** A temperature as NothingOS shows it: "15°". */
internal fun degrees(value: Double) = "${value.roundToInt()}°"

/** Text drawn with its baseline placed so the text's middle is at [cy]. */
internal fun drawTextCentredAt(
    layers: WidgetLayers,
    text: String,
    x: Float,
    cy: Float,
    paint: Paint,
    canvas: android.graphics.Canvas = layers.foregroundCanvas,
) {
    canvas.drawText(text, x, cy - (paint.descent() + paint.ascent()) / 2, paint)
}

/** The weather, or null after drawing why there's none ("Set a location", "Loading…"). */
internal fun weatherOrMessage(context: Context, layers: WidgetLayers): Weather? {
    val weather = WeatherStore.load(context)
    if (weather == null) {
        val message =
            if (LocationStore.current(context) == null) R.string.widget_set_location_short
            else R.string.widget_weather_loading
        drawCentredText(layers, context.getString(message), layers.width.toFloat(), layers.height.toFloat())
    }
    return weather
}

internal fun shortWeekday(weekday: Int): String =
    DayOfWeek.of(weekday.coerceIn(1, 7)).getDisplayName(TextStyle.SHORT, Locale.getDefault()).uppercase()

/** Per-widget settings of the newer widgets (countdown, world clock), keyed by widget id. */
object MoreSettings {
    private const val PREFS = "more_widgets"

    fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun forget(context: Context, appWidgetId: Int) {
        val prefs = prefs(context)
        val editor = prefs.edit()
        for (key in prefs.all.keys) if (key.endsWith("_$appWidgetId")) editor.remove(key)
        editor.apply()
        File(context.filesDir, "photo_$appWidgetId.jpg").delete()
    }
}

/** Widgets whose settings [MoreSettings] keeps: forget them when the widget is removed. */
abstract class ConfiguredCanvasWidget : CanvasWidget() {
    override fun tapIntent(context: Context, appWidgetId: Int): Intent? =
        WidgetSetupActivity.intent(context, appWidgetId)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) MoreSettings.forget(context, id)
    }
}

// ---- Battery ----------------------------------------------------------------------------------

/** Battery > Single (1 x 1 circle): this device's charge as a pie, as NothingOS. */
class BatterySingleWidget : CanvasWidget() {
    override val roundWhenSquare = true

    override fun tapIntent(context: Context, appWidgetId: Int) = Intent(Intent.ACTION_POWER_USAGE_SUMMARY)

    override fun describe(context: Context, appWidgetId: Int): String {
        val device = BatteryData.load(context).firstOrNull() ?: return ""
        return context.getString(
            R.string.widget_battery_level,
            context.getString(R.string.widget_battery_this_device),
            device.level,
        )
    }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val device = BatteryData.load(context).firstOrNull() ?: return
        val side = minOf(layers.width, layers.height).toFloat()
        BatteryWidget().drawPie(layers, layers.width / 2f, layers.height / 2f, side * 0.4f, device, true)
    }
}

// ---- Weather ----------------------------------------------------------------------------------

/** Base of the weather family's new kinds: tapping opens the weather settings. */
abstract class WeatherKindWidget : CanvasWidget() {
    override fun tapIntent(context: Context, appWidgetId: Int) =
        WidgetSettingsActivity.intent(context, appWidgetId)

    override fun onEnabled(context: Context) = WidgetUpdateJob.schedule(context)

    override fun onDisabled(context: Context) = WidgetUpdateJob.cancelIfUnused(context)

    override fun describe(context: Context, appWidgetId: Int): String {
        val weather = WeatherStore.load(context) ?: return context.getString(R.string.widget_weather_none)
        return context.getString(weatherConditionName(weather.code)) + ", " + degrees(weather.temperature)
    }
}

/** Weather > Circle (2 x 2 circle): the condition, large, and the temperature. */
class WeatherCircleWidget : WeatherKindWidget() {
    override val roundWhenSquare = true

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val weather = weatherOrMessage(context, layers) ?: return
        val side = minOf(layers.width, layers.height).toFloat()
        val cx = layers.width / 2f
        val cy = layers.height / 2f
        DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), cx, cy - side * 0.06f, side * 0.42f)
        val paint = layers.textPaint(side * 0.1f).apply { textAlign = Paint.Align.CENTER }
        drawTextCentredAt(layers, degrees(weather.temperature), cx, cy + side * 0.3f, paint)
    }
}

/** Weather > Square (2 x 2): temperature, condition and place, as NothingOS's. */
class WeatherSquareWidget : WeatherKindWidget() {
    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val weather = weatherOrMessage(context, layers) ?: return
        val side = minOf(layers.width, layers.height).toFloat()
        val cx = layers.width / 2f
        val cy = layers.height / 2f
        val temperature = layers.textPaint(side * 0.13f).apply { textAlign = Paint.Align.CENTER }
        drawTextCentredAt(layers, degrees(weather.temperature), cx, cy - side * 0.3f, temperature)
        DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), cx, cy, side * 0.3f)
        val name =
            LocationStore.placeName(context)?.substringBefore(',')
                ?: context.getString(weatherConditionName(weather.code))
        val label = layers.textPaint(side * 0.085f).apply { textAlign = Paint.Align.CENTER }
        drawTextCentredAt(layers, name, cx, cy + side * 0.32f, label)
    }
}

/**
 * Weather > Forecast (4 x 2, a rounded rectangle): the weather now with today's high and low,
 * and the next six days.
 */
class ForecastWidget : WeatherKindWidget() {
    override val fillsCell = true

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val weather = weatherOrMessage(context, layers) ?: return
        val w = layers.width.toFloat()
        val h = layers.height.toFloat()
        val pad = h * 0.1f
        // Now: icon, temperature, high and low; place and condition on the right
        val topMid = pad + h * 0.15f
        DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), pad + h * 0.12f, topMid, h * 0.22f)
        val big = layers.textPaint(h * 0.2f)
        drawTextCentredAt(layers, degrees(weather.temperature), pad + h * 0.3f, topMid, big)
        val tempEnd = pad + h * 0.3f + big.measureText(degrees(weather.temperature))
        val today = weather.days.firstOrNull()
        if (today != null) {
            val small = layers.textPaint(h * 0.07f)
            drawTextCentredAt(layers, "↑ " + degrees(today.high), tempEnd + h * 0.06f, topMid - h * 0.045f, small)
            drawTextCentredAt(layers, "↓ " + degrees(today.low), tempEnd + h * 0.06f, topMid + h * 0.055f, small)
        }
        val right = layers.textPaint(h * 0.075f).apply { textAlign = Paint.Align.RIGHT }
        LocationStore.placeName(context)?.substringBefore(',')?.let {
            drawTextCentredAt(layers, it, w - pad, topMid - h * 0.05f, right)
        }
        drawTextCentredAt(layers, context.getString(weatherConditionName(weather.code)), w - pad, topMid + h * 0.06f, right)

        // The next six days
        val days = weather.days.drop(1).take(DAYS)
        if (days.isEmpty()) return
        val column = (w - 2 * pad) / DAYS
        val label = layers.textPaint(h * 0.065f).apply { textAlign = Paint.Align.CENTER }
        val faint = layers.textPaint(h * 0.065f, alpha = 150).apply { textAlign = Paint.Align.CENTER }
        days.forEachIndexed { i, day ->
            val x = pad + column * (i + 0.5f)
            drawTextCentredAt(layers, shortWeekday(day.weekday), x, h * 0.5f, label)
            DotIcons.draw(layers, DotIcons.forCode(day.code, true), x, h * 0.63f, h * 0.11f)
            drawTextCentredAt(layers, degrees(day.high), x, h * 0.77f, label)
            drawTextCentredAt(layers, degrees(day.low), x, h * 0.86f, faint)
        }
    }

    private companion object {
        const val DAYS = 6
    }
}

/** Weather > Air quality (2 x 1 pill): the European air quality index and what it means. */
class AirQualityWidget : WeatherKindWidget() {
    override val hasPillSizes = true

    override fun describe(context: Context, appWidgetId: Int): String {
        val aqi = WeatherStore.load(context)?.airQuality ?: -1
        return if (aqi < 0) context.getString(R.string.widget_weather_none)
        else context.getString(R.string.widget_air_quality_description, aqi, context.getString(category(aqi)))
    }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val weather = weatherOrMessage(context, layers) ?: return
        val w = layers.width.toFloat()
        val h = layers.height.toFloat()
        if (weather.airQuality < 0) {
            drawCentredText(layers, context.getString(R.string.widget_weather_loading), w, h)
            return
        }
        // Five dots, filled up to how poor the air is (one for good)
        val level = (weather.airQuality / 20).coerceIn(0, 4)
        val r = h * 0.045f
        val startX = h * 0.38f
        for (i in 0 until 5) {
            val canvas = if (i <= level) layers.foregroundCanvas else layers.trackCanvas
            canvas.drawCircle(startX + i * r * 3f, h / 2, r, layers.paint())
        }
        val text = "${weather.airQuality} · ${context.getString(category(weather.airQuality))}"
        val paint = layers.textPaint(h * 0.2f)
        drawTextCentredAt(layers, text, startX + 5 * r * 3f, h / 2, paint)
    }

    /** The European AQI's bands. */
    private fun category(aqi: Int): Int =
        when {
            aqi < 20 -> R.string.widget_air_quality_good
            aqi < 40 -> R.string.widget_air_quality_fair
            aqi < 60 -> R.string.widget_air_quality_moderate
            aqi < 80 -> R.string.widget_air_quality_poor
            aqi < 100 -> R.string.widget_air_quality_very_poor
            else -> R.string.widget_air_quality_extremely_poor
        }
}

// ---- Countdown --------------------------------------------------------------------------------

/**
 * Countdown (2 x 2): days to (or since) a date picked when it's added, with its name. Redrawn
 * every half hour, so the count turns over shortly after midnight.
 */
class CountdownWidget : ConfiguredCanvasWidget() {
    override fun onEnabled(context: Context) = WidgetUpdateJob.schedule(context)

    override fun onDisabled(context: Context) = WidgetUpdateJob.cancelIfUnused(context)

    private fun target(context: Context, appWidgetId: Int): LocalDate? {
        val day = MoreSettings.prefs(context).getLong("countdown_day_$appWidgetId", Long.MIN_VALUE)
        return if (day == Long.MIN_VALUE) null else LocalDate.ofEpochDay(day)
    }

    private fun title(context: Context, appWidgetId: Int) =
        MoreSettings.prefs(context).getString("countdown_title_$appWidgetId", "").orEmpty()

    override fun describe(context: Context, appWidgetId: Int): String {
        val target = target(context, appWidgetId) ?: return context.getString(R.string.widget_countdown)
        val days = target.toEpochDay() - LocalDate.now().toEpochDay()
        return title(context, appWidgetId) + ", " + label(context, days)
    }

    private fun label(context: Context, days: Long): String =
        when {
            days == 0L -> context.getString(R.string.widget_countdown_today)
            days > 0 -> context.resources.getQuantityString(R.plurals.widget_countdown_left, days.toInt(), days.toInt())
            else -> context.resources.getQuantityString(R.plurals.widget_countdown_since, (-days).toInt(), (-days).toInt())
        }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val side = minOf(layers.width, layers.height).toFloat()
        val w = layers.width.toFloat()
        val target = target(context, appWidgetId)
        if (target == null) {
            drawCentredText(layers, context.getString(R.string.widget_countdown_set), w, layers.height.toFloat())
            return
        }
        val days = target.toEpochDay() - LocalDate.now().toEpochDay()
        val pad = side * 0.12f
        val titlePaint = layers.textPaint(side * 0.09f)
        layers.foregroundCanvas.drawText(title(context, appWidgetId), pad, pad + side * 0.08f, titlePaint)
        val count = kotlin.math.abs(days).toString()
        val big =
            layers.textPaint(side * if (count.length > 3) 0.28f else 0.38f, dots = true).apply {
                textAlign = Paint.Align.CENTER
            }
        drawTextCentredAt(layers, count, w / 2, layers.height / 2f + side * 0.02f, big)
        val small = layers.textPaint(side * 0.075f, alpha = 170).apply { textAlign = Paint.Align.CENTER }
        drawTextCentredAt(layers, label(context, days), w / 2, layers.height - pad, small)
    }
}

// ---- Photos ------------------------------------------------------------------------------------

/**
 * Photos (2 x 2): a photo picked when it's added, square or round. The photo is copied (scaled
 * down) into the app's own storage, so it stays if the original moves.
 */
abstract class PhotoWidget(private val round: Boolean) : SomethingWidget(R.layout.widget_photo) {
    override fun tapIntent(context: Context, appWidgetId: Int): Intent? =
        WidgetSetupActivity.intent(context, appWidgetId)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) MoreSettings.forget(context, id)
    }

    override fun sized(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
        pill: Boolean,
    ) {
        if (round) {
            views.setInt(android.R.id.background, "setBackgroundResource", R.drawable.widget_background_circle)
        }
        val file = File(context.filesDir, "photo_$appWidgetId.jpg")
        val bitmap = if (file.exists()) BitmapFactory.decodeFile(file.path) else null
        if (bitmap != null) {
            views.setImageViewBitmap(R.id.photo, bitmap)
            views.setViewVisibility(R.id.photo_hint, android.view.View.GONE)
        } else {
            views.setViewVisibility(R.id.photo_hint, android.view.View.VISIBLE)
        }
    }

    companion object {
        /** The longest side a photo is kept at (a widget's pictures must stay small). */
        const val MAX_SIDE = 720
    }
}

class PhotoSquareWidget : PhotoWidget(round = false)

class PhotoRoundWidget : PhotoWidget(round = true)

// ---- Camera and Recorder ----------------------------------------------------------------------

/** Camera > Shortcut (2 x 2): opens the camera, ready for a photo. */
class CameraWidget : CanvasWidget() {
    override fun tapIntent(context: Context, appWidgetId: Int) = Intent(MediaStore.INTENT_ACTION_STILL_IMAGE_CAMERA)

    override fun describe(context: Context, appWidgetId: Int) = context.getString(R.string.widget_camera)

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val side = minOf(layers.width, layers.height).toFloat()
        val cx = layers.width / 2f
        val cy = layers.height / 2f - side * 0.06f
        val stroke = layers.paint(Paint.Style.STROKE).apply { strokeWidth = side * 0.025f }
        // A plain camera: body, viewfinder bump, lens (original drawing)
        val body = RectF(cx - side * 0.22f, cy - side * 0.13f, cx + side * 0.22f, cy + side * 0.15f)
        layers.foregroundCanvas.drawRoundRect(body, side * 0.04f, side * 0.04f, stroke)
        layers.foregroundCanvas.drawRoundRect(
            RectF(cx - side * 0.08f, cy - side * 0.18f, cx + side * 0.08f, cy - side * 0.13f),
            side * 0.015f,
            side * 0.015f,
            stroke,
        )
        layers.foregroundCanvas.drawCircle(cx, cy + side * 0.01f, side * 0.08f, stroke)
        layers.accentCanvas.drawCircle(cx + side * 0.15f, cy - side * 0.07f, side * 0.018f, layers.paint())
        val label = layers.textPaint(side * 0.085f, dots = true).apply { textAlign = Paint.Align.CENTER }
        drawTextCentredAt(layers, context.getString(R.string.widget_camera_photo).uppercase(), cx, cy + side * 0.32f, label)
    }
}

/** Recorder > Quick record (2 x 1 pill): opens the sound recorder. */
class RecorderWidget : CanvasWidget() {
    override val hasPillSizes = true

    override fun tapIntent(context: Context, appWidgetId: Int) = Intent(MediaStore.Audio.Media.RECORD_SOUND_ACTION)

    override fun describe(context: Context, appWidgetId: Int) = context.getString(R.string.widget_recorder)

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val h = layers.height.toFloat()
        val w = layers.width.toFloat()
        val dotX = w * 0.28f
        layers.accentCanvas.drawCircle(dotX, h / 2, h * 0.16f, layers.paint())
        val text = layers.textPaint(h * 0.28f, dots = true)
        drawTextCentredAt(layers, "REC", dotX + h * 0.32f, h / 2, text)
    }
}

// ---- Clock > World ----------------------------------------------------------------------------

/**
 * Clock > World (2 x 2): the time in a city picked when it's added (its time zone comes from
 * the place search). A TextClock, so the host keeps it current.
 */
class WorldClockWidget : SomethingWidget(R.layout.widget_world_clock) {
    override fun tapIntent(context: Context, appWidgetId: Int): Intent? =
        WidgetSetupActivity.intent(context, appWidgetId)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        for (id in appWidgetIds) MoreSettings.forget(context, id)
    }

    override fun sized(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
        pill: Boolean,
    ) {
        val prefs = MoreSettings.prefs(context)
        val zone = prefs.getString("world_zone_$appWidgetId", null) ?: TimeZone.getDefault().id
        val name =
            prefs.getString("world_name_$appWidgetId", null)
                ?: zone.substringAfterLast('/').replace('_', ' ')
        views.setString(R.id.world_time, "setTimeZone", zone)
        views.setTextViewText(R.id.world_city, name.uppercase())
        views.setTextViewTextSize(R.id.world_city, TypedValue.COMPLEX_UNIT_DIP, width * 0.09f)
        views.setTextViewTextSize(R.id.world_time, TypedValue.COMPLEX_UNIT_DIP, width * 0.2f)
        views.setContentDescription(android.R.id.background, name)
    }
}

// ---- Quick Look -------------------------------------------------------------------------------

/**
 * Quick Look (2 x 2 square, 4 x 1 pill): today's date, the next event in the calendar (within a
 * day) and the weather, in the dot font. Redrawn every half hour.
 */
class QuickLookWidget : CanvasWidget() {
    override val hasPillSizes = true

    override fun tapIntent(context: Context, appWidgetId: Int): Intent =
        Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)

    override fun onEnabled(context: Context) = WidgetUpdateJob.schedule(context)

    override fun onDisabled(context: Context) = WidgetUpdateJob.cancelIfUnused(context)

    override fun describe(context: Context, appWidgetId: Int): String =
        lines(context, wide = false).joinToString(", ")

    /** The next event starting within a day, as "13:30 Lunch", or null. */
    private fun nextEvent(context: Context): String? {
        if (context.checkSelfPermission(Manifest.permission.READ_CALENDAR) != PackageManager.PERMISSION_GRANTED) {
            return null
        }
        val now = System.currentTimeMillis()
        val uri =
            CalendarContract.Instances.CONTENT_URI.buildUpon()
                .appendPath(now.toString())
                .appendPath((now + DAY_MS).toString())
                .build()
        return try {
            context.contentResolver
                .query(
                    uri,
                    arrayOf(CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN, CalendarContract.Instances.ALL_DAY),
                    "${CalendarContract.Instances.BEGIN} >= ?",
                    arrayOf(now.toString()),
                    "${CalendarContract.Instances.BEGIN} ASC",
                )
                ?.use { cursor ->
                    if (!cursor.moveToFirst()) return@use null
                    val title = cursor.getString(0).orEmpty()
                    val time =
                        android.text.format.DateFormat.getTimeFormat(context).format(java.util.Date(cursor.getLong(1)))
                    if (cursor.getInt(2) == 1) title else "$time $title"
                }
        } catch (e: RuntimeException) {
            null
        }
    }

    private fun lines(context: Context, wide: Boolean): List<String> {
        val today = LocalDate.now(ZoneId.systemDefault())
        val weekday = today.dayOfWeek.getDisplayName(if (wide) TextStyle.SHORT else TextStyle.FULL, Locale.getDefault())
        val date = "${today.dayOfMonth} ${today.month.getDisplayName(TextStyle.SHORT, Locale.getDefault())}"
        val weather = WeatherStore.load(context)
        val condition = weather?.let { context.getString(weatherConditionName(it.code)) }
        return listOfNotNull(
            if (wide) "$weekday, $date" else weekday,
            if (wide) null else date,
            nextEvent(context) ?: condition,
            weather?.let { degrees(it.temperature) + if (wide) " " + condition.orEmpty() else "" },
        ).map { it.uppercase() }
    }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val w = layers.width.toFloat()
        val h = layers.height.toFloat()
        val wide = w >= h * 2f
        val weather = WeatherStore.load(context)
        if (wide) {
            // One line: date, weather icon and temperature
            val lines = lines(context, wide = true)
            val paint = layers.textPaint(h * 0.24f, dots = true)
            var x = h * 0.45f
            drawTextCentredAt(layers, lines[0], x, h / 2, paint)
            x += paint.measureText(lines[0]) + h * 0.35f
            if (weather != null) {
                DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), x, h / 2, h * 0.34f)
                x += h * 0.3f
            }
            lines.drop(1).lastOrNull()?.let { drawTextCentredAt(layers, it, x, h / 2, paint) }
            return
        }
        val side = minOf(w, h)
        val pad = side * 0.1f
        val paint = layers.textPaint(side * 0.115f, dots = true)
        val lines = lines(context, wide = false)
        // Day, date, event or condition; then the weather icon and temperature
        lines.take(3).forEachIndexed { i, line ->
            layers.foregroundCanvas.drawText(line, pad, pad + side * (0.12f + i * 0.14f), paint)
        }
        if (weather != null) {
            val y = pad + side * 0.5f
            DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), pad + side * 0.07f, y, side * 0.14f)
            drawTextCentredAt(layers, degrees(weather.temperature), pad + side * 0.18f, y, paint)
        }
    }

    private companion object {
        const val DAY_MS = 24 * 60 * 60 * 1000L
    }
}

/** Every widget redrawn by [WidgetUpdateJob], and whether it needs the weather. */
object TimedWidgets {
    fun all(): List<Pair<SomethingWidget, Boolean>> =
        listOf(
            SunWidget() to false,
            WeatherWidget() to true,
            WeatherCircleWidget() to true,
            WeatherSquareWidget() to true,
            ForecastWidget() to true,
            AirQualityWidget() to true,
            QuickLookWidget() to true,
            CountdownWidget() to false,
        )
}
