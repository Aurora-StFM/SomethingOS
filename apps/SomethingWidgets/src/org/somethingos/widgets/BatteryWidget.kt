/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.res.Configuration
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.os.BatteryManager
import android.os.Bundle
import android.provider.Settings
import android.widget.RemoteViews
import android.util.TypedValue
import android.view.View
import org.json.JSONArray
import org.json.JSONObject

/** One device on the Battery widget; [address] is empty for this device. */
data class BatteryDevice(
    val name: String,
    val level: Int,
    val kind: String,
    val charging: Boolean,
    val address: String = "",
)

/**
 * Battery levels for the Battery widget, sent by SystemUI (SomethingWidgetData in the
 * frameworks_base fork) whenever they change: this device's, and every connected Bluetooth
 * device that reports one. Kept in shared preferences, as widgets are drawn again later.
 */
object BatteryData {
    // Must match SomethingWidgetData in SystemUI
    const val ACTION_BATTERY = "org.somethingos.widgets.action.BATTERY"
    private const val EXTRA_LEVEL = "level"
    private const val EXTRA_CHARGING = "charging"
    private const val EXTRA_DEVICES = "devices"
    private const val EXTRA_NAME = "name"
    private const val EXTRA_KIND = "kind"
    private const val EXTRA_ADDRESS = "address"
    private const val EXTRA_DETAILS = "details"

    /**
     * Each Bluetooth device's "open its Settings page" link, made by SystemUI (it has the
     * Bluetooth permission the page needs). Links can't be saved, so they're kept while this
     * app runs; without one a device opens the Bluetooth settings.
     */
    private val details = mutableMapOf<String, PendingIntent>()

    fun detailsIntent(address: String): PendingIntent? = details[address]

    private const val PREFS = "battery"
    private const val KEY_DEVICES = "devices"

    fun save(context: Context, intent: Intent) {
        val devices = JSONArray()
        val others =
            intent.getParcelableArrayListExtra(EXTRA_DEVICES, Bundle::class.java) ?: arrayListOf()
        for (device in others) {
            val address = device.getString(EXTRA_ADDRESS).orEmpty()
            device.getParcelable(EXTRA_DETAILS, PendingIntent::class.java)?.let { details[address] = it }
            devices.put(
                JSONObject()
                    .put(EXTRA_ADDRESS, address)
                    .put(EXTRA_NAME, device.getString(EXTRA_NAME).orEmpty())
                    .put(EXTRA_LEVEL, device.getInt(EXTRA_LEVEL))
                    .put(EXTRA_KIND, device.getString(EXTRA_KIND) ?: "other")
            )
        }
        context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_DEVICES, devices.toString())
            .apply()
    }

    /** This device first (read now, so it's never stale), then the Bluetooth devices. */
    fun load(context: Context): List<BatteryDevice> {
        val own = ownBattery(context)
        val stored =
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_DEVICES, null)
        val others =
            try {
                val array = JSONArray(stored ?: "[]")
                (0 until array.length()).map { i ->
                    val device = array.getJSONObject(i)
                    BatteryDevice(
                        device.optString(EXTRA_NAME),
                        device.optInt(EXTRA_LEVEL),
                        device.optString(EXTRA_KIND, "other"),
                        charging = false,
                        address = device.optString(EXTRA_ADDRESS),
                    )
                }
            } catch (e: Exception) {
                emptyList()
            }
        return listOf(own) + others
    }

    /** This device's level and charging state, from the system's sticky battery broadcast. */
    private fun ownBattery(context: Context): BatteryDevice {
        val status = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = status?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = status?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val plugged = (status?.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) ?: 0) != 0
        val tablet = context.resources.configuration.smallestScreenWidthDp >= 600
        val name =
            Settings.Global.getString(context.contentResolver, Settings.Global.DEVICE_NAME).orEmpty()
        return BatteryDevice(
            name,
            if (level < 0 || scale <= 0) 0 else level * 100 / scale,
            if (tablet) "tablet" else "phone",
            plugged,
        )
    }
}

/** Receives SystemUI's battery levels and redraws the Battery widgets. */
class BatteryDataReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != BatteryData.ACTION_BATTERY) return
        BatteryData.save(context, intent)
        BatteryWidget().refreshAll(context)
    }
}

/**
 * NothingOS's Battery widget (2 × 2): this device and up to three connected Bluetooth devices
 * (watch, earbuds, …), each a pie showing its charge with the device's icon in the middle.
 * Alone, this device's pie sits top left with its percentage bottom right in the dot font.
 * Charging adds a red badge with a bolt under the icon. Measured from the Phone (4a) Pro: pies
 * 0.4 of the widget across, centred at 0.28 / 0.72.
 *
 * Tap this device: battery settings. Tap a Bluetooth device: its page in Settings.
 */
class BatteryWidget : CanvasWidget() {

    override fun tapIntent(context: Context, appWidgetId: Int) =
        Intent(Intent.ACTION_POWER_USAGE_SUMMARY)

    override fun describe(context: Context, appWidgetId: Int): String =
        BatteryData.load(context).joinToString(", ") { device ->
            context.getString(
                R.string.widget_battery_level,
                device.name.ifEmpty { context.getString(R.string.widget_battery_this_device) },
                device.level,
            )
        }

    override fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers) {
        val devices = BatteryData.load(context).take(SLOTS.size)
        val side = minOf(layers.width, layers.height).toFloat()
        val alone = devices.size == 1
        devices.forEachIndexed { index, device ->
            val (cx, cy) = SLOTS[index]
            drawPie(layers, cx * side, cy * side, side * PIE_RADIUS, device, alone)
        }
        if (alone) {
            // Alone: the percentage, bottom right, in the dot font
            val text = context.getString(R.string.widget_battery_percent, devices[0].level)
            val paint =
                layers.textPaint(side * PERCENT_SIZE, dots = true).apply {
                    textAlign = Paint.Align.RIGHT
                }
            layers.foregroundCanvas.drawText(text, side * 0.9f, side * 0.86f, paint)
        }
    }

    /** A tap area over each device: battery settings for this one, Settings' page for others. */
    override fun decorate(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
    ) {
        val devices = BatteryData.load(context).take(SLOTS.size)
        val side = minOf(width, height)
        val size = side * PIE_RADIUS * 2
        devices.forEachIndexed { index, device ->
            val id = SLOT_IDS[index]
            val (cx, cy) = SLOTS[index]
            views.setViewVisibility(id, View.VISIBLE)
            views.setViewLayoutWidth(id, size, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(id, size, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutMargin(id, RemoteViews.MARGIN_START, cx * side - size / 2, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutMargin(id, RemoteViews.MARGIN_TOP, cy * side - size / 2, TypedValue.COMPLEX_UNIT_DIP)
            val pending =
                if (index == 0) {
                    PendingIntent.getActivity(
                        context,
                        appWidgetId,
                        Intent(Intent.ACTION_POWER_USAGE_SUMMARY).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                        PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                    )
                } else {
                    BatteryData.detailsIntent(device.address)
                        ?: PendingIntent.getActivity(
                            context,
                            appWidgetId * 10 + index,
                            Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                        )
                }
            views.setOnClickPendingIntent(id, pending)
            views.setContentDescription(
                id,
                context.getString(
                    R.string.widget_battery_level,
                    device.name.ifEmpty { context.getString(R.string.widget_battery_this_device) },
                    device.level,
                ),
            )
        }
    }

    internal fun drawPie(
        layers: WidgetLayers,
        cx: Float,
        cy: Float,
        r: Float,
        device: BatteryDevice,
        alone: Boolean,
    ) {
        val sweep = 360f * device.level.coerceIn(0, 100) / 100f
        if (layers.aod) {
            // AOD (NothingOS): a thin ring as long as the charge, clockwise from 12 o'clock
            val stroke = layers.dp(1.5f)
            val ring = RectF(cx - r + stroke, cy - r + stroke, cx + r - stroke, cy + r - stroke)
            layers.foregroundCanvas.drawArc(
                ring,
                -90f,
                sweep,
                false,
                layers.paint(Paint.Style.STROKE).apply { strokeWidth = stroke },
            )
        } else {
            // A faint full disc, and the charged share over it, clockwise from 12 o'clock
            val oval = RectF(cx - r, cy - r, cx + r, cy + r)
            layers.trackCanvas.drawCircle(cx, cy, r, layers.paint(alpha = 110))
            layers.trackCanvas.drawArc(oval, -90f, sweep, true, layers.paint())
        }
        // The device's icon, raised when charging to make room for the badge
        val iconCy = if (device.charging) cy - r * 0.2f else cy
        DeviceIcons.draw(layers, device.kind, cx, iconCy, r * if (alone) 0.42f else 0.5f)
        if (device.charging) {
            if (layers.aod) {
                // Just the bolt on the AOD
                layers.foregroundCanvas.drawPath(boltPath(cx, cy + r * 0.4f, r * 0.14f), layers.paint())
            } else {
                drawChargingBadge(layers, cx, cy + r * 0.4f, r * 0.24f)
            }
        }
    }

    /** A red circle with a bolt cut through it, the bolt in the text colour. */
    private fun drawChargingBadge(layers: WidgetLayers, cx: Float, cy: Float, radius: Float) {
        layers.accentCanvas.drawCircle(cx, cy, radius, layers.paint())
        val bolt = boltPath(cx, cy, radius * 0.55f)
        layers.accentCanvas.drawPath(bolt, layers.paint().apply { xfermode = CLEAR })
        layers.foregroundCanvas.drawPath(bolt, layers.paint())
    }

    private fun boltPath(cx: Float, cy: Float, size: Float) =
        Path().apply {
            moveTo(cx + size * 0.2f, cy - size)
            lineTo(cx - size * 0.6f, cy + size * 0.15f)
            lineTo(cx, cy + size * 0.15f)
            lineTo(cx - size * 0.2f, cy + size)
            lineTo(cx + size * 0.6f, cy - size * 0.15f)
            lineTo(cx, cy - size * 0.15f)
            close()
        }

    private companion object {
        /** Pie centres (shares of the side): this device top left, then bottom right, ... */
        val SLOTS = listOf(0.28f to 0.28f, 0.72f to 0.72f, 0.72f to 0.28f, 0.28f to 0.72f)
        val SLOT_IDS = intArrayOf(R.id.slot_0, R.id.slot_1, R.id.slot_2, R.id.slot_3)
        const val PIE_RADIUS = 0.2f
        /** The percentage's font size (dot font: digits 0.69 of it, about 0.1 of the side). */
        const val PERCENT_SIZE = 0.155f
        val CLEAR = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
    }
}

/**
 * Simple line icons for the Battery widget, drawn here (original drawings, no icon files): a
 * phone, a tablet, a watch, headphones, a computer, a keyboard-like peripheral, or a plain
 * dot for anything else. [size] is the icon's height.
 */
object DeviceIcons {
    fun draw(layers: WidgetLayers, kind: String, cx: Float, cy: Float, size: Float) {
        val canvas = layers.foregroundCanvas
        val fill = layers.paint()
        val stroke = layers.paint(Paint.Style.STROKE).apply { strokeWidth = size * 0.1f }
        when (kind) {
            "phone" -> {
                val w = size * 0.5f
                val body = RectF(cx - w / 2, cy - size / 2, cx + w / 2, cy + size / 2)
                canvas.drawRoundRect(body, w * 0.22f, w * 0.22f, fill)
                // Camera: a dark dot near the top
                val camera = layers.paint().apply { xfermode = CLEAR }
                canvas.drawCircle(cx - w * 0.18f, cy - size * 0.33f, w * 0.1f, camera)
            }
            "tablet" -> {
                val h = size * 0.85f
                val w = h * 0.72f
                val body = RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2)
                canvas.drawRoundRect(body, w * 0.12f, w * 0.12f, stroke)
            }
            "watch" -> {
                val r = size * 0.3f
                canvas.drawCircle(cx, cy, r, stroke)
                val strap = size * 0.28f
                canvas.drawRoundRect(
                    RectF(cx - strap / 2, cy - size / 2, cx + strap / 2, cy - r),
                    strap * 0.2f,
                    strap * 0.2f,
                    fill,
                )
                canvas.drawRoundRect(
                    RectF(cx - strap / 2, cy + r, cx + strap / 2, cy + size / 2),
                    strap * 0.2f,
                    strap * 0.2f,
                    fill,
                )
            }
            "headphones" -> {
                val r = size * 0.38f
                canvas.drawArc(RectF(cx - r, cy - r * 1.1f, cx + r, cy + r * 0.9f), 180f, 180f, false, stroke)
                val cup = RectF(0f, 0f, size * 0.2f, size * 0.36f)
                cup.offsetTo(cx - r - cup.width() / 2, cy)
                canvas.drawRoundRect(cup, cup.width() / 2, cup.width() / 2, fill)
                cup.offsetTo(cx + r - cup.width() / 2, cy)
                canvas.drawRoundRect(cup, cup.width() / 2, cup.width() / 2, fill)
            }
            "computer" -> {
                val w = size * 0.9f
                val screen = RectF(cx - w / 2, cy - size * 0.4f, cx + w / 2, cy + size * 0.2f)
                canvas.drawRoundRect(screen, w * 0.06f, w * 0.06f, stroke)
                canvas.drawLine(cx - w * 0.6f, cy + size * 0.36f, cx + w * 0.6f, cy + size * 0.36f, stroke)
            }
            "peripheral" -> {
                val w = size * 0.95f
                val h = size * 0.5f
                canvas.drawRoundRect(RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), h * 0.2f, h * 0.2f, stroke)
            }
            else -> canvas.drawCircle(cx, cy, size * 0.18f, fill)
        }
    }

    private val CLEAR = android.graphics.PorterDuffXfermode(android.graphics.PorterDuff.Mode.CLEAR)
}
