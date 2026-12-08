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
import android.widget.RemoteViews

/**
 * Base for SomethingOS widgets that only need their layout set up once.
 *
 * Widgets live in another app (the launcher), which draws them from [RemoteViews]: a layout
 * plus a list of changes to apply, sent across processes. Clocks and dates use TextClock and
 * AnalogClock, which the launcher keeps up to date by itself, so these widgets don't need any
 * code running to tick; [onUpdate] just sends the layout and what to open on tap.
 */
abstract class SomethingWidget(private val layout: Int) : AppWidgetProvider() {

    /** What tapping the widget opens, or null for nothing. */
    protected abstract fun tapIntent(context: Context): Intent?

    override fun onUpdate(
        context: Context,
        manager: AppWidgetManager,
        appWidgetIds: IntArray,
    ) {
        val views = RemoteViews(context.packageName, layout)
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
        manager.updateAppWidget(appWidgetIds, views)
    }
}
