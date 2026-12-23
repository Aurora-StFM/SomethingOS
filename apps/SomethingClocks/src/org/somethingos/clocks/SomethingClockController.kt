/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.icu.util.TimeZone
import com.android.systemui.customization.clocks.DigitalTimeFormatter
import com.android.systemui.customization.clocks.TimeKeeper
import com.android.systemui.plugins.keyguard.data.model.AlarmData
import com.android.systemui.plugins.keyguard.data.model.WeatherData
import com.android.systemui.plugins.keyguard.data.model.ZenData
import com.android.systemui.plugins.keyguard.ui.clocks.ClockConfig
import com.android.systemui.plugins.keyguard.ui.clocks.ClockController
import com.android.systemui.plugins.keyguard.ui.clocks.ClockEventListeners
import com.android.systemui.plugins.keyguard.ui.clocks.ClockEvents
import com.android.systemui.plugins.keyguard.ui.clocks.ClockMessageBuffers
import com.android.systemui.plugins.keyguard.ui.clocks.ClockSettings
import com.android.systemui.plugins.keyguard.ui.clocks.TimeFormatKind
import java.io.PrintWriter
import java.util.Locale

/**
 * One SomethingOS clock [face]: a small version (above notifications) and a large one (when
 * there are none), kept to the time, time zone, 12/24-hour setting and language.
 */
class SomethingClockController(
    hostCtx: Context,
    pluginCtx: Context,
    settings: ClockSettings,
    messageBuffers: ClockMessageBuffers,
    timeKeeper: TimeKeeper,
    face: SomethingClockFace,
) : ClockController {
    private val timeFormatter = DigitalTimeFormatter("hh:mm", timeKeeper)

    override val smallClock =
        SomethingClockFaceController(
            hostCtx,
            pluginCtx,
            settings,
            timeFormatter,
            timeKeeper,
            messageBuffers.smallClockMessageBuffer,
            face,
            isLargeClock = false,
        )

    override val largeClock =
        SomethingClockFaceController(
            hostCtx,
            pluginCtx,
            settings,
            timeFormatter,
            timeKeeper,
            messageBuffers.largeClockMessageBuffer,
            face,
            isLargeClock = true,
        )

    override val config =
        ClockConfig(
            face.clockId,
            pluginCtx.resources.getString(face.nameRes),
            pluginCtx.resources.getString(face.descriptionRes),
        )

    override val eventListeners = ClockEventListeners()

    override val events =
        object : ClockEvents {
            override fun onTimeZoneChanged(timeZone: TimeZone) {
                timeFormatter.timeKeeper.timeZone = timeZone
                tick()
            }

            override fun onTimeFormatChanged(formatKind: TimeFormatKind) {
                timeFormatter.formatKind = formatKind
                tick()
            }

            override fun onLocaleChanged(locale: Locale) {
                timeFormatter.locale = locale
                tick()
            }

            override fun onWeatherDataChanged(data: WeatherData) {}

            override fun onAlarmDataChanged(data: AlarmData) {}

            override fun onZenDataChanged(data: ZenData) {}
        }

    private fun tick() {
        smallClock.events.onTimeTick()
        largeClock.events.onTimeTick()
    }

    override fun initialize(isDarkTheme: Boolean, dozeFraction: Float, foldFraction: Float) {
        for (clock in listOf(smallClock, largeClock)) {
            clock.events.onThemeChanged(clock.theme.copy(isDarkTheme = isDarkTheme))
            clock.animations.doze(dozeFraction)
            clock.animations.fold(foldFraction)
            clock.events.onTimeTick()
        }
    }

    override fun dump(pw: PrintWriter) {}
}
