/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.net.Uri
import android.os.Bundle
import android.provider.MediaStore
import android.text.Editable
import android.text.TextWatcher
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.widget.DatePicker
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import java.io.File
import java.net.URLEncoder
import java.time.LocalDate
import org.json.JSONObject

/**
 * The set-up screen of the newer widgets that need a choice (docs/design/widgets.md), shown when
 * one is added and when it's tapped later: a city for Clock > World, a name and date for
 * Countdown, a photo for Photos. NothingOS-like: black, white text, rounded dark fields.
 */
class WidgetSetupActivity : Activity() {
    private var appWidgetId = AppWidgetManager.INVALID_APPWIDGET_ID
    private lateinit var column: LinearLayout
    private var searchGeneration = 0

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        appWidgetId =
            intent.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
        // Leaving without finishing cancels the widget being added
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        val provider =
            AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)?.provider?.className
        if (provider == null) {
            finish()
            return
        }
        column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(48), dp(24), dp(24))
        }
        setContentView(ScrollView(this).apply {
            setBackgroundColor(Color.BLACK)
            addView(column)
        })
        when (provider) {
            WorldClockWidget::class.java.name -> setUpWorldClock()
            CountdownWidget::class.java.name -> setUpCountdown()
            PhotoSquareWidget::class.java.name, PhotoRoundWidget::class.java.name -> pickPhoto()
            else -> finish()
        }
    }

    // ---- Clock > World -----------------------------------------------------------------------

    private fun setUpWorldClock() {
        column.addView(text(getString(R.string.widget_world_clock_pick), 24f))
        val search = field(getString(R.string.widget_settings_search_hint))
        column.addView(search, margins(top = 24))
        val results = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        column.addView(results)
        search.addTextChangedListener(
            object : TextWatcher {
                override fun afterTextChanged(text: Editable?) {
                    val query = text?.toString()?.trim().orEmpty()
                    if (query.length >= 2) searchPlaces(query, results)
                }

                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}

                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            }
        )
    }

    /** Open-Meteo's place search, which also gives each place's time zone. */
    private fun searchPlaces(query: String, results: LinearLayout) {
        val generation = ++searchGeneration
        val language = resources.configuration.locales[0].language
        Thread {
                val places =
                    try {
                        val url =
                            "https://geocoding-api.open-meteo.com/v1/search?count=6&format=json" +
                                "&language=$language&name=" + URLEncoder.encode(query, "UTF-8")
                        val array = JSONObject(WeatherStore.get(url)).optJSONArray("results")
                        (0 until (array?.length() ?: 0)).mapNotNull { i ->
                            val item = array!!.getJSONObject(i)
                            val zone = item.optString("timezone")
                            if (zone.isEmpty()) null
                            else Place(item.getDouble("latitude"), item.getDouble("longitude"), item.getString("name"), zone) to
                                listOfNotNull(item.optString("admin1").ifEmpty { null }, item.optString("country").ifEmpty { null })
                                    .joinToString(", ")
                        }
                    } catch (e: Exception) {
                        null
                    }
                runOnUiThread {
                    if (generation != searchGeneration) return@runOnUiThread
                    results.removeAllViews()
                    if (places == null) {
                        results.addView(text(getString(R.string.widget_settings_search_failed), 15f), margins(top = 12))
                        return@runOnUiThread
                    }
                    for ((place, detail) in places) {
                        results.addView(
                            card(place.name + if (detail.isEmpty()) "" else "\n$detail") {
                                MoreSettings.prefs(this)
                                    .edit()
                                    .putString("world_name_$appWidgetId", place.name)
                                    .putString("world_zone_$appWidgetId", place.timeZone)
                                    .apply()
                                done(WorldClockWidget())
                            },
                            margins(top = 8),
                        )
                    }
                }
            }
            .start()
    }

    // ---- Countdown ---------------------------------------------------------------------------

    private fun setUpCountdown() {
        val prefs = MoreSettings.prefs(this)
        column.addView(text(getString(R.string.widget_countdown), 24f))
        val name = field(getString(R.string.widget_countdown_name_hint))
        name.setText(prefs.getString("countdown_title_$appWidgetId", ""))
        column.addView(name, margins(top = 24))
        val picker = DatePicker(this)
        val saved = prefs.getLong("countdown_day_$appWidgetId", Long.MIN_VALUE)
        val start = if (saved == Long.MIN_VALUE) LocalDate.now().plusDays(7) else LocalDate.ofEpochDay(saved)
        picker.updateDate(start.year, start.monthValue - 1, start.dayOfMonth)
        column.addView(picker, margins(top = 16))
        column.addView(
            card(getString(R.string.widget_settings_done)) {
                val day = LocalDate.of(picker.year, picker.month + 1, picker.dayOfMonth)
                prefs.edit()
                    .putString("countdown_title_$appWidgetId", name.text.toString().trim())
                    .putLong("countdown_day_$appWidgetId", day.toEpochDay())
                    .apply()
                done(CountdownWidget())
            },
            margins(top = 16),
        )
    }

    // ---- Photos ------------------------------------------------------------------------------

    private fun pickPhoto() {
        try {
            startActivityForResult(Intent(MediaStore.ACTION_PICK_IMAGES).setType("image/*"), REQUEST_PHOTO)
        } catch (e: RuntimeException) {
            startActivityForResult(Intent(Intent.ACTION_GET_CONTENT).setType("image/*"), REQUEST_PHOTO)
        }
    }

    @Deprecated("Activity result API kept simple here")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != REQUEST_PHOTO) return
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null || !savePhoto(uri)) {
            finish()
            return
        }
        val info = AppWidgetManager.getInstance(this).getAppWidgetInfo(appWidgetId)
        done(if (info?.provider?.className == PhotoRoundWidget::class.java.name) PhotoRoundWidget() else PhotoSquareWidget())
    }

    /** Copies the photo, scaled down to [PhotoWidget.MAX_SIDE], into the app's storage. */
    private fun savePhoto(uri: Uri): Boolean =
        try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            var sample = 1
            while (maxOf(bounds.outWidth, bounds.outHeight) / (sample * 2) >= PhotoWidget.MAX_SIDE) sample *= 2
            val decoded =
                contentResolver.openInputStream(uri)?.use {
                    BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
                } ?: throw IllegalStateException("Couldn't decode the photo")
            val scale = minOf(1f, PhotoWidget.MAX_SIDE / maxOf(decoded.width, decoded.height).toFloat())
            val bitmap =
                if (scale < 1f) {
                    Bitmap.createScaledBitmap(decoded, (decoded.width * scale).toInt(), (decoded.height * scale).toInt(), true)
                } else decoded
            File(filesDir, "photo_$appWidgetId.jpg").outputStream().use {
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, it)
            }
            true
        } catch (e: Exception) {
            Log.w("SomethingWidgets", "Couldn't keep the photo", e)
            false
        }

    // ---- Finishing ---------------------------------------------------------------------------

    private fun done(widget: SomethingWidget) {
        widget.refreshAll(this)
        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))
        finish()
    }

    // ---- Views -------------------------------------------------------------------------------

    private fun dp(value: Int) =
        TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_DIP, value.toFloat(), resources.displayMetrics).toInt()

    private fun margins(top: Int) =
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT)
            .apply { topMargin = dp(top) }

    private fun text(value: String, size: Float) =
        TextView(this).apply {
            text = value
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, size)
        }

    private fun field(hint: String) =
        EditText(this).apply {
            this.hint = hint
            setHintTextColor(0xFF8A8A8A.toInt())
            setTextColor(Color.WHITE)
            isSingleLine = true
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xFF1B1B1B.toInt())
            }
        }

    private fun card(label: String, onClick: () -> Unit) =
        TextView(this).apply {
            text = label
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 16f)
            gravity = Gravity.CENTER_VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
            background = GradientDrawable().apply {
                cornerRadius = dp(16).toFloat()
                setColor(0xFF1B1B1B.toInt())
            }
            setOnClickListener { onClick() }
        }

    companion object {
        private const val REQUEST_PHOTO = 1

        /** Opens the set-up for one widget again (its tap action). */
        fun intent(context: Context, appWidgetId: Int): Intent =
            Intent(context, WidgetSetupActivity::class.java)
                .putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                .setData(Uri.parse("somethingos-widget-setup://$appWidgetId"))
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK)
    }
}

/**
 * The widget picker's previews of widgets drawn in code: each widget is drawn as it looks now
 * and handed to Android as its generated preview (AppWidgetManager.setWidgetPreview), which the
 * SomethingOS launcher's picker shows. Android limits how often this may be done, so it's done
 * after a boot or an update of this app; refused calls are ignored.
 */
object WidgetPreviews {
    private const val TAG = "SomethingWidgets"

    /** Each widget with a preview size in dp (about 70dp a cell). */
    private fun all(): List<Triple<SomethingWidget, Float, Float>> =
        listOf(
            Triple(BatterySingleWidget(), 70f, 70f),
            Triple(WeatherCircleWidget(), 140f, 140f),
            Triple(WeatherSquareWidget(), 140f, 140f),
            Triple(ForecastWidget(), 280f, 140f),
            Triple(AirQualityWidget(), 140f, 70f),
            Triple(CountdownWidget(), 140f, 140f),
            Triple(CameraWidget(), 140f, 140f),
            Triple(RecorderWidget(), 140f, 70f),
            Triple(WorldClockWidget(), 140f, 140f),
            Triple(QuickLookWidget(), 140f, 140f),
        )

    fun publish(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        // Called by name: it's a newer (flagged) API, so it may be missing from the SDK this
        // app builds against, or switched off on the device
        val setPreview =
            try {
                AppWidgetManager::class.java.getMethod(
                    "setWidgetPreview",
                    ComponentName::class.java,
                    Int::class.javaPrimitiveType,
                    android.widget.RemoteViews::class.java,
                )
            } catch (e: NoSuchMethodException) {
                Log.i(TAG, "No generated widget previews on this Android")
                return
            }
        for ((widget, w, h) in all()) {
            try {
                setPreview.invoke(
                    manager,
                    ComponentName(context, widget.javaClass),
                    android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_HOME_SCREEN or
                        android.appwidget.AppWidgetProviderInfo.WIDGET_CATEGORY_KEYGUARD,
                    widget.previewViews(context, w, h),
                )
            } catch (e: Exception) {
                Log.w(TAG, "Couldn't publish the preview of ${widget.javaClass.simpleName}", e)
            }
        }
    }
}

/** Publishes the previews after a boot or an update of this app ([WidgetPreviews]). */
class WidgetPreviewReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pending = goAsync()
        Thread {
                try {
                    WidgetPreviews.publish(context)
                } finally {
                    pending.finish()
                }
            }
            .start()
    }
}
