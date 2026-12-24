/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.SizeF
import android.util.TypedValue
import android.widget.RemoteViews

/**
 * Base for SomethingOS widgets that only need their layout set up once.
 *
 * Widgets live in another app (the launcher), which draws them from [RemoteViews]: a layout
 * plus a list of changes to apply, sent across processes. Clocks and dates use TextClock and
 * AnalogClock, which the launcher keeps up to date by itself, so these widgets don't need any
 * code running to tick.
 *
 * NothingOS's widgets are squares and circles. A launcher's grid cells needn't be square, so
 * each layout has a full-size frame with the visible shape (`@android:id/background`) centred
 * inside it, and here the shape is sized to the largest square that fits. The launcher can
 * show a widget at several sizes (portrait, landscape), so it's given one layout per size
 * and picks the right one itself.
 */
abstract class SomethingWidget(private val layout: Int) : AppWidgetProvider() {

    /** What tapping the widget opens, or null for nothing. */
    protected abstract fun tapIntent(context: Context): Intent?

    /** Lets a widget size its contents to its [side] dp square, once that's known. */
    protected open fun sized(views: RemoteViews, side: Float) {}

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

    private fun update(context: Context, manager: AppWidgetManager, appWidgetId: Int) {
        val sizes =
            manager
                .getAppWidgetOptions(appWidgetId)
                .getParcelableArrayList(AppWidgetManager.OPTION_APPWIDGET_SIZES, SizeF::class.java)
        val views =
            if (sizes.isNullOrEmpty()) {
                // Size not known yet: fill the cell for now, the launcher sends the sizes next
                views(context, side = null)
            } else {
                RemoteViews(sizes.associateWith { size -> views(context, minOf(size.width, size.height)) })
            }
        manager.updateAppWidget(appWidgetId, views)
    }

    /** The layout, with its shape sized to a [side] dp square (or the whole cell if null). */
    private fun views(context: Context, side: Float?): RemoteViews {
        val views = RemoteViews(context.packageName, layout)
        if (side != null) {
            views.setViewLayoutWidth(android.R.id.background, side, TypedValue.COMPLEX_UNIT_DIP)
            views.setViewLayoutHeight(android.R.id.background, side, TypedValue.COMPLEX_UNIT_DIP)
            sized(views, side)
        }
        tapIntent(context)?.let { intent ->
            val pending =
                PendingIntent.getActivity(
                    context,
                    0,
                    intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
                )
            views.setOnClickPendingIntent(android.R.id.background, pending)
        }
        return views
    }
}
