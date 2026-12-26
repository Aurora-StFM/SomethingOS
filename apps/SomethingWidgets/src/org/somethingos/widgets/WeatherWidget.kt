/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.job.JobInfo
import android.app.job.JobParameters
import android.app.job.JobScheduler
import android.app.job.JobService
import android.content.ComponentName
import android.content.Context
import android.graphics.Paint
import android.util.Log
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.roundToInt
import org.json.JSONObject

/** One day of the forecast. */
data class WeatherDay(
    /** Day of the week, 1 (Monday) to 7 (Sunday). */
    val weekday: Int,
    val code: Int,
    val high: Double,
    val low: Double,
)

/** The weather now, from Open-Meteo. */
data class Weather(
    val temperature: Double,
    val code: Int,
    val isDay: Boolean,
    /** Highest chance of rain or snow over the next hours, in percent. */
    val precipitationChance: Int,
    val precipitationKind: String,
    val fetchedAt: Long,
    /** Today and the next days (Forecast, Square and Quick Look widgets). */
    val days: List<WeatherDay> = emptyList(),
    /** European air quality index now (Air quality widget), or -1 if not known. */
    val airQuality: Int = -1,
)

/**
 * Weather for the weather widget, from Open-Meteo (open-meteo.com): free, no account or key,
 * open data. The request sends only the location ([LocationStore]); results are kept in shared
 * preferences and fetched again every half hour by [WidgetUpdateJob].
 */
object WeatherStore {
    private const val TAG = "SomethingWeather"
    private const val PREFS = "weather"
    private const val KEY_JSON = "json"
    /** Refetch after this long. */
    const val MAX_AGE_MS = 25 * 60_000L

    fun load(context: Context): Weather? {
        val text =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_JSON, null)
                ?: return null
        return try {
            val json = JSONObject(text)
            val daysJson = json.optJSONArray("days")
            val days =
                (0 until (daysJson?.length() ?: 0)).map { i ->
                    val day = daysJson!!.getJSONObject(i)
                    WeatherDay(day.getInt("weekday"), day.getInt("code"), day.getDouble("high"), day.getDouble("low"))
                }
            Weather(
                json.getDouble("temperature"),
                json.getInt("code"),
                json.getBoolean("isDay"),
                json.getInt("chance"),
                json.getString("kind"),
                json.getLong("fetchedAt"),
                days,
                json.optInt("aqi", -1),
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun save(context: Context, weather: Weather) {
        val json =
            JSONObject()
                .put("temperature", weather.temperature)
                .put("code", weather.code)
                .put("isDay", weather.isDay)
                .put("chance", weather.precipitationChance)
                .put("kind", weather.precipitationKind)
                .put("fetchedAt", weather.fetchedAt)
                .put("aqi", weather.airQuality)
                .put(
                    "days",
                    org.json.JSONArray().apply {
                        for (day in weather.days) {
                            put(
                                JSONObject()
                                    .put("weekday", day.weekday)
                                    .put("code", day.code)
                                    .put("high", day.high)
                                    .put("low", day.low)
                            )
                        }
                    },
                )
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_JSON, json.toString())
            .apply()
    }

    /** Fetches the weather for [place] (network; not on the main thread). */
    fun fetch(context: Context, place: Place): Boolean {
        val fahrenheit = usesFahrenheit()
        val url =
            "https://api.open-meteo.com/v1/forecast" +
                "?latitude=${"%.3f".format(Locale.ROOT, place.latitude)}" +
                "&longitude=${"%.3f".format(Locale.ROOT, place.longitude)}" +
                "&current=temperature_2m,weather_code,is_day" +
                "&hourly=precipitation_probability,weather_code" +
                "&daily=weather_code,temperature_2m_max,temperature_2m_min" +
                "&forecast_days=$FORECAST_DAYS" +
                "&forecast_hours=$PRECIPITATION_HOURS&timezone=auto" +
                if (fahrenheit) "&temperature_unit=fahrenheit" else ""
        return try {
            val json = JSONObject(get(url))
            val current = json.getJSONObject("current")
            val hourly = json.getJSONObject("hourly")
            val chances = hourly.getJSONArray("precipitation_probability")
            val codes = hourly.getJSONArray("weather_code")
            var chance = 0
            var kindCode = current.getInt("weather_code")
            for (i in 0 until chances.length()) {
                val value = chances.optInt(i, 0)
                if (value > chance) {
                    chance = value
                    kindCode = codes.optInt(i, kindCode)
                }
            }
            val days = mutableListOf<WeatherDay>()
            json.optJSONObject("daily")?.let { daily ->
                val dates = daily.getJSONArray("time")
                val dayCodes = daily.getJSONArray("weather_code")
                val highs = daily.getJSONArray("temperature_2m_max")
                val lows = daily.getJSONArray("temperature_2m_min")
                for (i in 0 until dates.length()) {
                    val weekday = java.time.LocalDate.parse(dates.getString(i)).dayOfWeek.value
                    days += WeatherDay(weekday, dayCodes.optInt(i, 3), highs.optDouble(i, 0.0), lows.optDouble(i, 0.0))
                }
            }
            save(
                context,
                Weather(
                    current.getDouble("temperature_2m"),
                    current.getInt("weather_code"),
                    current.optInt("is_day", 1) == 1,
                    chance,
                    precipitationKind(kindCode),
                    System.currentTimeMillis(),
                    days,
                    fetchAirQuality(place),
                ),
            )
            true
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't fetch the weather", e)
            false
        }
    }

    /**
     * The European air quality index now, from Open-Meteo's air quality API (also open data, no
     * key), or -1 if it can't be fetched (it isn't worth failing the weather for).
     */
    private fun fetchAirQuality(place: Place): Int =
        try {
            val url =
                "https://air-quality-api.open-meteo.com/v1/air-quality" +
                    "?latitude=${"%.3f".format(Locale.ROOT, place.latitude)}" +
                    "&longitude=${"%.3f".format(Locale.ROOT, place.longitude)}" +
                    "&current=european_aqi"
            JSONObject(get(url)).getJSONObject("current").optDouble("european_aqi", -1.0).roundToInt()
        } catch (e: Exception) {
            Log.w(TAG, "Couldn't fetch the air quality", e)
            -1
        }

    /**
     * Fahrenheit or Celsius: the temperature unit set in Settings > System > Languages >
     * Regional preferences if there is one (Android puts it in the locale as "mu"), otherwise
     * what the region usually uses.
     */
    private fun usesFahrenheit(): Boolean {
        val locale = Locale.getDefault()
        when (locale.getUnicodeLocaleType("mu")) {
            "fahrenhe" -> return true
            "celsius", "kelvin" -> return false
        }
        return locale.country in setOf("US", "LR", "MM", "BS", "BZ", "KY", "PW")
    }

    /** Rain, snow or sleet, from a WMO weather code (what Open-Meteo uses). */
    private fun precipitationKind(code: Int): String =
        when (code) {
            in 71..77, 85, 86 -> "snow"
            56, 57, 66, 67 -> "sleet"
            else -> "rain"
        }

    internal fun get(url: String): String {
        val connection = URL(url).openConnection() as HttpURLConnection
        connection.connectTimeout = 15_000
        connection.readTimeout = 15_000
        connection.setRequestProperty("User-Agent", "SomethingOS-widgets")
        return try {
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    /** Hours of forecast the precipitation chance looks at. */
    private const val PRECIPITATION_HOURS = 3
    /** Today and six more days (the Forecast widget shows six). */
    private const val FORECAST_DAYS = 7
}

/**
 * Keeps the sun and weather widgets current: every half hour (and when asked, for example after
 * the location changes) it fetches the weather if it's old and redraws the widgets, so the sun
 * moves along its curve. JobScheduler runs it with little battery cost; it's kept across
 * reboots.
 */
class WidgetUpdateJob : JobService() {
    override fun onStartJob(params: JobParameters): Boolean {
        val context = applicationContext
        Thread {
                val timed = TimedWidgets.all()
                val weatherWidgets = timed.filter { it.second }.sumOf { it.first.count(context) }
                if (weatherWidgets > 0) {
                    val place = LocationStore.current(context)
                    val weather = WeatherStore.load(context)
                    val old =
                        weather == null ||
                            System.currentTimeMillis() - weather.fetchedAt > WeatherStore.MAX_AGE_MS
                    if (place != null && (old || params.jobId == JOB_NOW)) {
                        WeatherStore.fetch(context, place)
                    }
                }
                for ((widget, _) in timed) widget.refreshAll(context)
                jobFinished(params, false)
            }
            .start()
        return true
    }

    override fun onStopJob(params: JobParameters) = true

    companion object {
        private const val JOB_PERIODIC = 1
        private const val JOB_NOW = 2
        private const val PERIOD_MS = 30 * 60_000L

        /** Starts the half-hourly updates (does nothing if already scheduled). */
        fun schedule(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            if (scheduler.getPendingJob(JOB_PERIODIC) != null) return
            scheduler.schedule(
                JobInfo.Builder(JOB_PERIODIC, ComponentName(context, WidgetUpdateJob::class.java))
                    .setPeriodic(PERIOD_MS)
                    .setPersisted(true)
                    .build()
            )
        }

        /**
         * Updates as soon as there's a network (fetching the weather). No deadline: Android
         * warns that a deadline with a network requirement may run without the network.
         */
        fun runNow(context: Context) {
            val scheduler = context.getSystemService(JobScheduler::class.java) ?: return
            try {
                scheduler.schedule(
                    JobInfo.Builder(JOB_NOW, ComponentName(context, WidgetUpdateJob::class.java))
                        .setRequiredNetworkType(JobInfo.NETWORK_TYPE_ANY)
                        .build()
                )
            } catch (e: RuntimeException) {
                // Never crash the widget settings over an update; the half-hourly one follows
                Log.w("SomethingWeather", "Couldn't schedule an update", e)
            }
        }

        /** Stops the updates once no sun or weather widget is left. */
        fun cancelIfUnused(context: Context) {
            if (TimedWidgets.all().sumOf { it.first.count(context) } > 0) return
            context.getSystemService(JobScheduler::class.java)?.cancelAll()
        }
    }
}

/**
 * NothingOS's multichoice weather widget (1 × 1 circle), showing one of: the condition (a
 * dot-matrix icon), the temperature, or the chance of rain or snow (its icon and percentage).
 * Chosen when it's added ([WidgetSettingsActivity]). Tap: widget settings.
 */
class WeatherWidget : CanvasWidget() {
    override val roundWhenSquare = true

    override fun tapIntent(context: Context, appWidgetId: Int) =
        WidgetSettingsActivity.intent(context, appWidgetId)

    override fun onEnabled(context: Context) {
        WidgetUpdateJob.schedule(context)
        WidgetUpdateJob.runNow(context)
    }

    override fun onDisabled(context: Context) = WidgetUpdateJob.cancelIfUnused(context)

    override fun onDeleted(context: Context, appWidgetIds: IntArray) {
        appWidgetIds.forEach { WidgetSettings.forget(context, it) }
    }

    override fun describe(context: Context, appWidgetId: Int): String {
        val weather = WeatherStore.load(context) ?: return context.getString(R.string.widget_weather_none)
        return when (WidgetSettings.weatherMode(context, appWidgetId)) {
            WidgetSettings.MODE_TEMPERATURE ->
                context.getString(R.string.widget_weather_temperature, weather.temperature.roundToInt())
            WidgetSettings.MODE_PRECIPITATION ->
                context.getString(R.string.widget_weather_chance, weather.precipitationChance)
            else -> context.getString(conditionName(weather.code))
        }
    }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val side = minOf(layers.width, layers.height).toFloat()
        val cx = layers.width / 2f
        val cy = layers.height / 2f
        val weather = WeatherStore.load(context)
        if (weather == null) {
            val message =
                if (LocationStore.current(context) == null) R.string.widget_set_location_short
                else R.string.widget_weather_loading
            drawCentredText(layers, context.getString(message), layers.width.toFloat(), layers.height.toFloat())
            return
        }
        when (WidgetSettings.weatherMode(context, appWidgetId)) {
            WidgetSettings.MODE_TEMPERATURE -> {
                val paint = layers.textPaint(side * 0.3f).apply { textAlign = Paint.Align.CENTER }
                val text = "${weather.temperature.roundToInt()}°"
                layers.foregroundCanvas.drawText(text, cx, cy - (paint.descent() + paint.ascent()) / 2, paint)
            }
            WidgetSettings.MODE_PRECIPITATION -> {
                val icon =
                    when (weather.precipitationKind) {
                        "snow" -> DotIcons.SNOWFLAKE
                        "sleet" -> DotIcons.SLEET
                        else -> DotIcons.DROP
                    }
                DotIcons.draw(layers, icon, cx, cy - side * 0.1f, side * 0.34f)
                val paint = layers.textPaint(side * 0.16f).apply { textAlign = Paint.Align.CENTER }
                layers.foregroundCanvas.drawText("${weather.precipitationChance}%", cx, cy + side * 0.27f, paint)
            }
            else -> DotIcons.draw(layers, DotIcons.forCode(weather.code, weather.isDay), cx, cy, side * 0.5f)
        }
    }

    private fun conditionName(code: Int): Int = weatherConditionName(code)
}

/** The name of a WMO weather code (Open-Meteo's), as a string resource. */
internal fun weatherConditionName(code: Int): Int =
        when (code) {
            0 -> R.string.widget_weather_clear
            1, 2 -> R.string.widget_weather_partly_cloudy
            3 -> R.string.widget_weather_cloudy
            45, 48 -> R.string.widget_weather_fog
            in 51..67, in 80..82 -> R.string.widget_weather_rain
            in 71..77, 85, 86 -> R.string.widget_weather_snow
            in 95..99 -> R.string.widget_weather_thunder
            else -> R.string.widget_weather_cloudy
        }

/**
 * Original dot-matrix weather icons (SomethingOS's own drawings), as grids of dots: `o` is a
 * dot. Every icon is drawn on the same 13-dot pitch, so the dots are the same size whichever
 * icon is showing.
 */
object DotIcons {
    const val SUN = 0
    const val MOON = 1
    const val PARTLY = 2
    const val CLOUD = 3
    const val FOG = 4
    const val RAIN = 5
    const val SNOW = 6
    const val THUNDER = 7
    const val DROP = 8
    const val SNOWFLAKE = 9
    const val SLEET = 10

    private const val PITCH = 13

    private val CLOUD_ROWS =
        listOf(
            ".....oooo....",
            "...oooooooo..",
            ".ooooooooooo.",
            "ooooooooooooo",
            "ooooooooooooo",
            ".ooooooooooo.",
        )

    private val GRIDS: Map<Int, List<String>> =
        mapOf(
            SUN to
                listOf(
                    ".....o.....",
                    ".o.......o.",
                    "...ooooo...",
                    "..ooooooo..",
                    "..ooooooo..",
                    "o.ooooooo.o",
                    "..ooooooo..",
                    "..ooooooo..",
                    "...ooooo...",
                    ".o.......o.",
                    ".....o.....",
                ),
            MOON to
                listOf(
                    "...ooo.....",
                    ".ooo.......",
                    ".oo........",
                    "ooo........",
                    "ooo........",
                    "ooo.......o",
                    "oooo.....oo",
                    ".ooooooooo.",
                    "..ooooooo..",
                    "....ooo....",
                ),
            PARTLY to
                listOf(
                    "..o..........",
                    "o.ooo.o......",
                    ".ooooo.......",
                    "oooooo.......",
                    ".ooo..oooo...",
                    "o...oooooooo.",
                    "..ooooooooooo",
                    ".oooooooooooo",
                    ".oooooooooooo",
                    "..ooooooooooo",
                ),
            CLOUD to CLOUD_ROWS,
            FOG to
                listOf(
                    "ooooooooooo..",
                    ".............",
                    "..ooooooooooo",
                    ".............",
                    "ooooooooooo..",
                    ".............",
                    "..ooooooooooo",
                ),
            RAIN to
                CLOUD_ROWS +
                    listOf(
                        ".............",
                        "...o...o...o.",
                        "..o...o...o..",
                        ".o...o...o...",
                    ),
            SNOW to
                CLOUD_ROWS +
                    listOf(
                        ".............",
                        "..o...o...o..",
                        ".............",
                        "....o...o....",
                    ),
            THUNDER to
                CLOUD_ROWS +
                    listOf(
                        ".............",
                        "......oo.....",
                        ".....oo......",
                        "....oooo.....",
                        "......oo.....",
                        ".....oo......",
                    ),
            DROP to
                listOf(
                    "....o....",
                    "....o....",
                    "...ooo...",
                    "...ooo...",
                    "..ooooo..",
                    ".ooooooo.",
                    "ooooooooo",
                    "ooooooooo",
                    "ooooooooo",
                    ".ooooooo.",
                    "..ooooo..",
                ),
            SNOWFLAKE to
                listOf(
                    ".....o.....",
                    "...o.o.o...",
                    "....ooo....",
                    ".o...o...o.",
                    "..o..o..o..",
                    "ooooooooooo",
                    "..o..o..o..",
                    ".o...o...o.",
                    "....ooo....",
                    "...o.o.o...",
                    ".....o.....",
                ),
            SLEET to
                listOf(
                    "..o......o...",
                    "..o....o.o.o.",
                    ".ooo....ooo..",
                    ".ooo..ooooooo",
                    "ooooo...ooo..",
                    "ooooo..o.o.o.",
                    "ooooo....o...",
                    ".ooo.........",
                ),
        )

    /** The icon for a WMO weather code (what Open-Meteo uses). */
    fun forCode(code: Int, isDay: Boolean): Int =
        when (code) {
            0 -> if (isDay) SUN else MOON
            1, 2 -> if (isDay) PARTLY else MOON
            3 -> CLOUD
            45, 48 -> FOG
            in 51..67, in 80..82 -> RAIN
            in 71..77, 85, 86 -> SNOW
            in 95..99 -> THUNDER
            else -> CLOUD
        }

    /** Draws [icon] centred on [cx], [cy], on a [size] px square of 13 x 13 dots. */
    fun draw(layers: WidgetLayers, icon: Int, cx: Float, cy: Float, size: Float) {
        val rows = GRIDS[icon] ?: return
        val cell = size / PITCH
        val width = rows.maxOf { it.length }
        val left = cx - width * cell / 2
        val top = cy - rows.size * cell / 2
        val paint = layers.paint()
        rows.forEachIndexed { row, line ->
            line.forEachIndexed { col, char ->
                if (char == 'o') {
                    layers.foregroundCanvas.drawCircle(
                        left + (col + 0.5f) * cell,
                        top + (row + 0.5f) * cell,
                        cell * 0.42f,
                        paint,
                    )
                }
            }
        }
    }
}
