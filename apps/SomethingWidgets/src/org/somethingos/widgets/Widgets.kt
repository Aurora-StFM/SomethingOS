/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import android.util.TypedValue
import android.widget.RemoteViews

/** Opens the clock app's alarms (any clock app that handles the standard intent). */
private fun clockIntent(): Intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)

/**
 * Hours over minutes in dot-matrix digits, on a 2 × 2 square or a 1 × 2 pill (NothingOS's two
 * sizes). Tap: clock app.
 */
class DotClockWidget : SomethingWidget(R.layout.widget_dot_clock) {
    override val hasPillSizes = true

    override fun tapIntent(context: Context, appWidgetId: Int) = clockIntent()

    /**
     * Sizes the digits to the shape. Doto's digits are only 0.69 of the font size tall, but a
     * line takes 1.2 (ascent 0.95, descent 0.25), so two auto-sized rows came out small. Instead
     * the font size is a share of the width, and each row is placed so its digits sit between
     * a top and bottom share of the height; the rows' empty space overlaps. Measured from
     * NothingOS (Phone (4a) Pro) for the pill.
     */
    override fun sized(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
        pill: Boolean,
    ) {
        val size = width * if (pill) PILL_FONT_OF_WIDTH else FONT_OF_SIDE
        val top = height * if (pill) PILL_DIGITS_TOP else DIGITS_TOP
        val bottom = height * if (pill) PILL_DIGITS_BOTTOM else DIGITS_BOTTOM
        for (id in intArrayOf(R.id.clock_hours, R.id.clock_minutes)) {
            views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size)
        }
        // A row's digits start (ASCENT - DIGIT_HEIGHT) below its top and end ASCENT below it
        views.setViewLayoutMargin(
            R.id.clock_hours,
            RemoteViews.MARGIN_TOP,
            top - size * (ASCENT - DIGIT_HEIGHT),
            TypedValue.COMPLEX_UNIT_DIP,
        )
        views.setViewLayoutMargin(
            R.id.clock_minutes,
            RemoteViews.MARGIN_TOP,
            bottom - size * ASCENT,
            TypedValue.COMPLEX_UNIT_DIP,
        )
    }

    private companion object {
        /** Square: font size as a share of the side (two digits are then about half its width). */
        const val FONT_OF_SIDE = 0.45f
        /** Square: where the hours' digits start and the minutes' digits end (share of height). */
        const val DIGITS_TOP = 0.15f
        const val DIGITS_BOTTOM = 0.85f
        /** Pill: font size as a share of the width, and the digits' top and bottom. */
        const val PILL_FONT_OF_WIDTH = 0.5f
        const val PILL_DIGITS_TOP = 0.283f
        const val PILL_DIGITS_BOTTOM = 0.72f
        /** Doto's metrics, in font sizes: ascent, and the digits' height above the baseline. */
        const val ASCENT = 0.95f
        const val DIGIT_HEIGHT = 0.69f
    }
}

/** Analogue clock, two thick hands and a red seconds dot, on a 2×2 circle. Tap: clock app. */
class AnalogueClockWidget : SomethingWidget(R.layout.widget_analogue_clock) {
    // AOD, as on NothingOS: no seconds dot, the hour hand as an outline
    override val aodLayout = R.layout.widget_analogue_clock_aod
    override val secondHandId = R.id.analogue_clock

    override fun tapIntent(context: Context, appWidgetId: Int) = clockIntent()
}

/** The day of the week (small, red) and of the month (large serif), on a 2×2 square. Tap: the calendar app. */
class DateWidget : SomethingWidget(R.layout.widget_date) {
    override val accentTextIds = intArrayOf(R.id.date_day)

    // The calendar app opens on today by itself; a link to a specific day would go stale,
    // as this intent is only set when the widget is added.
    override fun tapIntent(context: Context, appWidgetId: Int): Intent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
}
