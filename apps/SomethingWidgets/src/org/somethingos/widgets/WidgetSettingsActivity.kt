/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.Manifest
import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.Editable
import android.text.TextWatcher
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import java.net.URLEncoder
import org.json.JSONObject

/** Per-widget choices. */
object WidgetSettings {
    const val MODE_CONDITION = "condition"
    const val MODE_TEMPERATURE = "temperature"
    const val MODE_PRECIPITATION = "precipitation"
    private const val PREFS = "widgets"

    fun weatherMode(context: Context, appWidgetId: Int): String =
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString("mode_$appWidgetId", MODE_CONDITION) ?: MODE_CONDITION

    fun setWeatherMode(context: Context, appWidgetId: Int, mode: String) {
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString("mode_$appWidgetId", mode)
            .apply()
    }

    fun forget(context: Context, appWidgetId: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().remove("mode_$appWidgetId").apply()
    }
}

/**
 * Settings for the sun and weather widgets, in the NothingOS style: what a weather widget shows
 * (this is also its configuration screen when it's added, so the choice is made then), and the
 * location both use: the device's own, or a place searched for with Open-Meteo's place search.
 */
class WidgetSettingsActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private val mainHandler = Handler(Looper.getMainLooper())
    private lateinit var locationLine: TextView
    private lateinit var results: LinearLayout
    private var searchGeneration = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId =
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Opened as the configuration screen: keep the widget even if this is closed straight
        // away (it then shows the condition)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

        val provider =
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider
        val isWeather = provider?.className == WeatherWidget::class.java.name

        val column =
            LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(dp(24), dp(48), dp(24), dp(24))
            }
        column.addView(title(getString(R.string.widget_settings_title)))

        if (isWeather) {
            column.addView(heading(getString(R.string.widget_settings_show)))
            val group = RadioGroup(this)
            val current = WidgetSettings.weatherMode(this, appWidgetId)
            for ((mode, label) in
                listOf(
                    WidgetSettings.MODE_CONDITION to R.string.widget_settings_condition,
                    WidgetSettings.MODE_TEMPERATURE to R.string.widget_settings_temperature,
                    WidgetSettings.MODE_PRECIPITATION to R.string.widget_settings_precipitation,
                )) {
                group.addView(
                    RadioButton(this).apply {
                        id = View.generateViewId()
                        text = getString(label)
                        setTextColor(Color.WHITE)
                        textSize = 17f
                        isChecked = mode == current
                        setPadding(dp(8), dp(12), dp(8), dp(12))
                        setOnClickListener {
                            WidgetSettings.setWeatherMode(this@WidgetSettingsActivity, appWidgetId, mode)
                            WeatherWidget().refreshAll(this@WidgetSettingsActivity)
                        }
                    }
                )
            }
            column.addView(group)
        }

        column.addView(heading(getString(R.string.widget_settings_location)))
        locationLine = body("")
        column.addView(locationLine)
        column.addView(
            pillButton(getString(R.string.widget_settings_use_device)) { useDeviceLocation() }
        )
        val search =
            EditText(this).apply {
                hint = getString(R.string.widget_settings_search_hint)
                setTextColor(Color.WHITE)
                setHintTextColor(0x99FFFFFF.toInt())
                isSingleLine = true
                imeOptions = EditorInfo.IME_ACTION_SEARCH
                background = rounded(0xFF2B2B2B.toInt(), dp(16).toFloat())
                setPadding(dp(16), dp(14), dp(16), dp(14))
            }
        search.addTextChangedListener(
            object : TextWatcher {
                override fun afterTextChanged(text: Editable?) {
                    val query = text?.toString()?.trim().orEmpty()
                    mainHandler.removeCallbacksAndMessages(null)
                    if (query.length >= 2) mainHandler.postDelayed({ searchPlaces(query) }, 400)
                }

                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            }
        )
        column.addView(search, marginTop(16))
        results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(results)
        column.addView(body(getString(R.string.widget_settings_attribution)).apply { textSize = 12f }, marginTop(24))
        column.addView(pillButton(getString(R.string.widget_settings_done)) { finish() }, marginTop(24))

        setContentView(
            ScrollView(this).apply {
                setBackgroundColor(0xFF000000.toInt())
                addView(column)
            }
        )
        showLocation()
    }

    override fun onDestroy() {
        super.onDestroy()
        mainHandler.removeCallbacksAndMessages(null)
        WidgetUpdateJob.schedule(this)
        WidgetUpdateJob.runNow(this)
    }

    private fun showLocation() {
        val name = LocationStore.placeName(this)
        locationLine.text =
            when {
                name != null -> name
                LocationStore.current(this) != null -> getString(R.string.widget_settings_device_location)
                else -> getString(R.string.widget_settings_no_location)
            }
    }

    private fun useDeviceLocation() {
        LocationStore.useDevice(this)
        if (!LocationStore.hasLocationPermission(this)) {
            requestPermissions(arrayOf(Manifest.permission.ACCESS_COARSE_LOCATION), 1)
        }
        showLocation()
        WidgetUpdateJob.runNow(this)
    }

    override fun onRequestPermissionsResult(code: Int, permissions: Array<String>, grants: IntArray) {
        showLocation()
        WidgetUpdateJob.runNow(this)
    }

    /** Open-Meteo's place search (geocoding-api.open-meteo.com), off the main thread. */
    private fun searchPlaces(query: String) {
        val generation = ++searchGeneration
        val language = resources.configuration.locales[0].language
        Thread {
                val places =
                    try {
                        val url =
                            "https://geocoding-api.open-meteo.com/v1/search?count=6&format=json" +
                                "&language=$language&name=" + URLEncoder.encode(query, "UTF-8")
                        val array = JSONObject(WeatherStore.get(url)).optJSONArray("results")
                        (0 until (array?.length() ?: 0)).map { i ->
                            val item = array!!.getJSONObject(i)
                            val detail =
                                listOfNotNull(item.optString("admin1").ifEmpty { null }, item.optString("country").ifEmpty { null })
                            Place(
                                item.getDouble("latitude"),
                                item.getDouble("longitude"),
                                (listOf(item.getString("name")) + detail).joinToString(", "),
                            )
                        }
                    } catch (e: Exception) {
                        null
                    }
                runOnUiThread { if (generation == searchGeneration) showResults(places) }
            }
            .start()
    }

    private fun showResults(places: List<Place>?) {
        results.removeAllViews()
        if (places == null) {
            results.addView(body(getString(R.string.widget_settings_search_failed)), marginTop(8))
            return
        }
        for (place in places) {
            results.addView(
                body(place.name).apply {
                    setPadding(dp(16), dp(14), dp(16), dp(14))
                    background = rounded(0xFF1B1B1B.toInt(), dp(16).toFloat())
                    setOnClickListener {
                        LocationStore.usePlace(this@WidgetSettingsActivity, place)
                        results.removeAllViews()
                        showLocation()
                        WidgetUpdateJob.runNow(this@WidgetSettingsActivity)
                    }
                },
                marginTop(8),
            )
        }
    }

    // ---- Small view helpers, NothingOS-like: black, white text, rounded dark cards ----------

    private fun dp(value: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun marginTop(value: Int) =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(value) }

    private fun rounded(colour: Int, radius: Float) =
        GradientDrawable().apply {
            setColor(colour)
            cornerRadius = radius
        }

    private fun title(text: String) =
        TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 30f
            setPadding(0, 0, 0, dp(16))
        }

    private fun heading(text: String) =
        TextView(this).apply {
            this.text = text.uppercase()
            setTextColor(0x99FFFFFF.toInt())
            textSize = 13f
            letterSpacing = 0.08f
            setPadding(0, dp(24), 0, dp(8))
        }

    private fun body(text: String) =
        TextView(this).apply {
            this.text = text
            setTextColor(Color.WHITE)
            textSize = 16f
        }

    private fun pillButton(text: String, onClick: () -> Unit) =
        Button(this).apply {
            this.text = text
            isAllCaps = false
            setTextColor(Color.BLACK)
            background = rounded(Color.WHITE, dp(100).toFloat())
            gravity = Gravity.CENTER
            setOnClickListener { onClick() }
        }

    companion object {
        /** Opens the settings for one widget (its tap action). */
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetSettingsActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                // One task per widget, so two widgets' settings don't share a screen; tapping the
                // widget again replaces the screen instead of stacking another copy on it
                .setData(Uri.parse("somethingos-widget://$appWidgetId"))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}
