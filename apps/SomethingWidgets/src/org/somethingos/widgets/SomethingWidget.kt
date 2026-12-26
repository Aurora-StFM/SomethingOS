/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews

/**
 * Base for SomethingOS widgets.
 *
 * Widgets live in another app (the launcher, or SystemUI on the lock screen), which draws them
 * from [RemoteViews]: a layout plus a list of changes to apply, sent across processes. Clocks and
 * dates use TextClock and AnalogClock, which the host keeps up to date by itself; widgets that
 * show data (battery, weather) are sent again when it changes ([refreshAll]).
 *
 * NothingOS's widgets are squares, circles and pills. A host's grid cells needn't match, so each
 * layout has a full-size frame with the visible shape (`@android:id/background`) inside it, and
 * here the shape is sized to fit the cell: the largest square for a roughly square cell, or the
 * whole cell, with fully rounded ends, for a tall (1 × 2) or wide (2 × 1) one. The host can show
 * a widget at several sizes (portrait, landscape), so it's given one layout per size and picks
 * the right one itself.
 */
abstract class SomethingWidget(private val layout: Int) : AppWidgetProvider() {

    /**
     * Whether this widget comes as a pill (1 x 2 or 2 x 1); the others are always a square or
     * circle, whatever the cell's shape.
     */
    protected open val hasPillSizes = false

    /**
     * Fills the whole cell as a rounded rectangle instead of the largest square (4 x 2 widgets
     * such as the weather forecast).
     */
    protected open val fillsCell = false

    /**
     * A layout for the always-on display (SomethingOS lock screen), or null to keep [layout].
     * SystemUI sets the app widget option [OPTION_AOD] while dozing.
     */
    protected open val aodLayout: Int? = null

    /**
     * Views drawn in the accent colour, recoloured for the Translucent and Dynamic styles
     * ([WidgetStyle]): images (tinted), text, an AnalogClock's seconds hand, and the battery
     * pies' track.
     */
    protected open val accentImageIds: IntArray = intArrayOf()
    protected open val accentTextIds: IntArray = intArrayOf()
    protected open val secondHandId: Int = 0
    protected open val trackId: Int = 0

    /** What tapping the widget opens, or null for nothing. */
    protected abstract fun tapIntent(context: Context, appWidgetId: Int): Intent?

    /**
     * Lets a widget fill in its contents for a shape [width] x [height] dp, once that's known.
     * [pill] is true for tall or wide shapes (fully rounded ends).
     */
    protected open fun sized(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
        pill: Boolean,
    ) {}

    override fun onUpdate(context: Context, manager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) update(context, manager, id)
    }

    /** Called when the widget is resized, or the launcher's grid changes. */
    override fun onAppWidgetOptionsChanged(
        context: Context,
        manager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle,
    ) {
        update(context, manager, appWidgetId)
    }

    /** How many widgets of this kind there are (on any host). */
    fun count(context: Context): Int =
        AppWidgetManager.getInstance(context)
            ?.getAppWidgetIds(ComponentName(context, javaClass))
            ?.size ?: 0

    /** Sends every widget of this kind again (their data changed). */
    fun refreshAll(context: Context) {
        val manager = AppWidgetManager.getInstance(context) ?: return
        for (id in manager.getAppWidgetIds(ComponentName(context, javaClass))) {
            update(context, manager, id)
        }
    }

    private fun update(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val options = manager.getAppWidgetOptions(appWidgetId)
        val sizes =
            options.getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        val aod = options.getBoolean(OPTION_AOD, false)
        val layoutNow = aodLayout?.takeIf { aod } ?: layout
        val views =
            if (sizes.isNullOrEmpty()) {
                // Size not known yet: fill the cell for now, the host sends the sizes next
                views(context, appWidgetId, size = null, layoutNow, aod)
            } else {
                RemoteViews(
                    sizes.associateWith { size -> views(context, appWidgetId, size, layoutNow, aod) }
                )
            }
        manager.updateAppWidget(appWidgetId, views)
    }

    /**
     * The widget as it looks at [width] x [height] dp, for the widget picker's preview
     * (published by [WidgetPreviews]); not tied to a placed widget.
     */
    fun previewViews(context: Context, width: Float, height: Float): RemoteViews =
        views(context, AppWidgetManager.INVALID_APPWIDGET_ID, SizeF(width, height), layout, false)

    /** The layout, with its shape sized to fit [size] dp (or the whole cell if null). */
    private fun views(
        context: Context,
        appWidgetId: Int,
        size: SizeF?,
        layoutId: Int,
        aod: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, layoutId)
        if (size != null) {
            val (width, height, pill) =
                if (fillsCell) Triple(size.width, size.height, false)
                else shapeFor(size.width, size.height, hasPillSizes)
            views.setViewLayoutWidth(android.R.id.background, width, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(android.R.id.background, height, TypedValue.COMPLEX_UNIT_DIP)
            if (pill) {
                views.setInt(
                    android.R.id.background,
                    "setBackgroundResource",
                    R.drawable.widget_background_pill,
                )
            }
            sized(context, appWidgetId, views, width, height, pill)
        }
        tapIntent(context, appWidgetId)?.let { intent ->
            val pending =
                PendingIntent.getActivity(
                    context,
                    appWidgetId,
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            views.setOnClickPendingIntent(android.R.id.background, pending)
        }
        // After any change of background drawable (pills), so the tint applies to the new one
        WidgetStyle.apply(
            context,
            views,
            aod,
            accentImages = accentImageIds,
            accentText = accentTextIds,
            secondHand = secondHandId,
            track = trackId,
        )
        return views
    }

    companion object {
        /** Must match SomethingLockscreenWidgets.OPTION_AOD in SystemUI. */
        const val OPTION_AOD = "org.somethingos.widget.AOD"

        /** A cell this much longer one way than the other is a pill (1 x 2 or 2 x 1). */
        private const val PILL_RATIO = 1.5f

        /** The visible shape for a [width] x [height] dp cell: width, height, and if a pill. */
        fun shapeFor(width: Float, height: Float, allowPill: Boolean): Triple<Float, Float, Boolean> =
            when {
                allowPill && (height >= width * PILL_RATIO || width >= height * PILL_RATIO) ->
                    Triple(width, height, true)
                else -> minOf(width, height).let { Triple(it, it, false) }
            }
    }
}
