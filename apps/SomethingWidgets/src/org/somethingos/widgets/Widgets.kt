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

/** Hours over minutes in dot-matrix digits, on a 2×2 square. Tap: clock app. */
class DotClockWidget : SomethingWidget(R.layout.widget_dot_clock) {
    override fun tapIntent(context: Context) = clockIntent()

    /**
     * Sizes the digits to the square. Doto's digits are only 0.69 of the font size tall, but a
     * line takes 1.2 (ascent 0.95, descent 0.25), so two auto-sized rows came out small. Instead
     * the font size is a share of the square, and each row is placed so its digits sit between
     * [DIGITS_TOP] and [DIGITS_BOTTOM] of the height; the rows' empty space overlaps.
     */
    override fun sized(views: RemoteViews, side: Float) {
        val size = side * FONT_OF_SIDE
        for (id in intArrayOf(R.id.clock_hours, R.id.clock_minutes)) {
            views.setTextViewTextSize(id, TypedValue.COMPLEX_UNIT_DIP, size)
        }
        // A row's digits start (ASCENT - DIGIT_HEIGHT) below its top and end ASCENT below it
        views.setViewLayoutMargin(
            R.id.clock_hours,
            RemoteViews.MARGIN_TOP,
            side * DIGITS_TOP - size * (ASCENT - DIGIT_HEIGHT),
            TypedValue.COMPLEX_UNIT_DIP,
        )
        views.setViewLayoutMargin(
            R.id.clock_minutes,
            RemoteViews.MARGIN_TOP,
            side * DIGITS_BOTTOM - size * ASCENT,
            TypedValue.COMPLEX_UNIT_DIP,
        )
    }

    private companion object {
        /** Font size as a share of the square (two digits are then about half its width). */
        const val FONT_OF_SIDE = 0.45f
        /** Where the hours' digits start and the minutes' digits end, as shares of the height. */
        const val DIGITS_TOP = 0.15f
        const val DIGITS_BOTTOM = 0.85f
        /** Doto's metrics, in font sizes: ascent, and the digits' height above the baseline. */
        const val ASCENT = 0.95f
        const val DIGIT_HEIGHT = 0.69f
    }
}

/** Analogue clock, two thick hands and a red seconds dot, on a 2×2 circle. Tap: clock app. */
class AnalogueClockWidget : SomethingWidget(R.layout.widget_analogue_clock) {
    override fun tapIntent(context: Context) = clockIntent()
}

/** The day of the week (small, red) and of the month (large serif), on a 2×2 square. Tap: the calendar app. */
class DateWidget : SomethingWidget(R.layout.widget_date) {
    // The calendar app opens on today by itself; a link to a specific day would go stale,
    // as this intent is only set when the widget is added.
    override fun tapIntent(context: Context): Intent =
        Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_CALENDAR)
}
