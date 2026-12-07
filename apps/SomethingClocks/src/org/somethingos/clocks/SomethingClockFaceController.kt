/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.graphics.Typeface
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.TextView
import com.android.systemui.customization.clocks.DigitalFormatter
import com.android.systemui.customization.clocks.DigitalTimespec
import com.android.systemui.customization.clocks.DigitalTimespecHandler
import com.android.systemui.customization.clocks.view.DefaultClockFaceLayout
import com.android.systemui.log.core.Logger
import com.android.systemui.log.core.MessageBuffer
import com.android.systemui.plugins.keyguard.VRect
import com.android.systemui.plugins.keyguard.ui.clocks.ClockAnimations
import com.android.systemui.plugins.keyguard.ui.clocks.ClockAxisStyle
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceConfig
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceController
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceEvents
import com.android.systemui.plugins.keyguard.ui.clocks.ClockPositionAnimationArgs
import com.android.systemui.plugins.keyguard.ui.clocks.ClockSettings
import com.android.systemui.plugins.keyguard.ui.clocks.ClockViewIds
import com.android.systemui.plugins.keyguard.ui.clocks.ThemeConfig

/**
 * The small or large version of a text-based [face]: the time in the face's font, in the
 * theme's clock colour, at the size SystemUI asks for.
 */
class SomethingClockFaceController(
    hostCtx: Context,
    private val pluginCtx: Context,
    settings: ClockSettings,
    timeFormatter: DigitalFormatter,
    messageBuffer: MessageBuffer,
    face: SomethingClockFace,
    isLargeClock: Boolean,
) : ClockFaceController {

    private val logger = Logger(messageBuffer, "SomethingClock")
    private val timespecHandler =
        DigitalTimespecHandler(DigitalTimespec.TIME_FULL_FORMAT, timeFormatter)

    override val config = ClockFaceConfig()
    override var theme = ThemeConfig(isDarkTheme = true, settings.seedColor)

    override val view: TextView =
        TextView(pluginCtx).apply {
            // DefaultClockFaceLayout finds the clock by these ids
            id =
                if (isLargeClock) ClockViewIds.LOCKSCREEN_CLOCK_VIEW_LARGE
                else ClockViewIds.LOCKSCREEN_CLOCK_VIEW_SMALL
            typeface = Typeface.create(face.fontFamily, Typeface.NORMAL)
            // The large clock sits centred under the date, as in NothingOS
            gravity = if (isLargeClock) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
            includeFontPadding = false
            text = timespecHandler.getText()
            visibility = View.VISIBLE
            setSingleLine(true)
        }

    override val layout = DefaultClockFaceLayout(view)

    override val events =
        object : ClockFaceEvents {
            override fun onTimeTick() {
                view.text = timespecHandler.getText()
            }

            override fun onThemeChanged(theme: ThemeConfig) {
                this@SomethingClockFaceController.theme = theme
                view.setTextColor(theme.getDefaultColor(pluginCtx))
            }

            override fun onFontSettingChanged(fontSizePx: Float) {
                view.setTextSize(TypedValue.COMPLEX_UNIT_PX, fontSizePx)
                logger.i("Clock text size set to $fontSizePx px")
            }

            override fun onTargetRegionChanged(targetRegion: VRect) {}

            override fun onSecondaryDisplayChanged(onSecondaryDisplay: Boolean) {}
        }

    override val animations =
        object : ClockAnimations {
            override fun enter() {}

            override fun doze(fraction: Float) {}

            override fun fold(fraction: Float) {}

            override fun charge() {}

            override fun onPickerCarouselSwiping(swipingFraction: Float) {}

            override fun onPositionAnimated(args: ClockPositionAnimationArgs) {}

            override fun onFidgetTap(x: Float, y: Float) {}

            override fun onFontAxesChanged(style: ClockAxisStyle) {}
        }
}
