/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.content.Context
import android.content.Intent
import android.provider.AlarmClock

/** Opens the clock app's alarms (any clock app that handles the standard intent). */
private fun clockIntent(): Intent = Intent(AlarmClock.ACTION_SHOW_ALARMS)

/** Hours over minutes in dot-matrix digits, on a 2×2 square. Tap: clock app. */
class DotClockWidget : SomethingWidget(R.layout.widget_dot_clock) {
    override fun tapIntent(context: Context) = clockIntent()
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
