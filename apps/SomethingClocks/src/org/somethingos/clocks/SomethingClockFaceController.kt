/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.graphics.Typeface
import android.text.format.DateFormat
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.widget.LinearLayout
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
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceLayout
import com.android.systemui.plugins.keyguard.ui.clocks.ClockPositionAnimationArgs
import com.android.systemui.plugins.keyguard.ui.clocks.ClockSettings
import com.android.systemui.plugins.keyguard.ui.clocks.ClockViewIds
import com.android.systemui.plugins.keyguard.ui.clocks.ThemeConfig
import java.util.Date
import java.util.Locale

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

    /** The time itself. */
    private val timeView: SomethingClockTextView =
        SomethingClockTextView(pluginCtx).apply {
            typeface = Typeface.create(face.fontFamily, Typeface.NORMAL)
            // The large clock sits centred under the date, as in NothingOS
            gravity = if (isLargeClock) Gravity.CENTER else Gravity.START or Gravity.CENTER_VERTICAL
            includeFontPadding = false
            text = timespecHandler.getText()
            visibility = View.VISIBLE
            setSingleLine(true)
        }

    /** The date above the large clock ("Mon 7 Dec"), as in NothingOS. */
    private val dateView: TextView? =
        if (!isLargeClock) null
        else
            TextView(pluginCtx).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, DATE_TEXT_SIZE_SP)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setSingleLine(true)
                text = dateText()
            }

    /**
     * What SystemUI places: the time on its own for the small clock; the date above the time
     * for the large one. Both are in one view, so SystemUI moves and animates them together.
     */
    override val view: View =
        (dateView?.let { date ->
                LinearLayout(pluginCtx).apply {
                    orientation = LinearLayout.VERTICAL
                    gravity = Gravity.CENTER_HORIZONTAL
                    clipChildren = false
                    clipToPadding = false
                    addView(date, WRAP_CONTENT, WRAP_CONTENT)
                    addView(timeView, WRAP_CONTENT, WRAP_CONTENT)
                }
            } ?: timeView)
            .apply {
                // DefaultClockFaceLayout finds the clock by these ids
                id =
                    if (isLargeClock) ClockViewIds.LOCKSCREEN_CLOCK_VIEW_LARGE
                    else ClockViewIds.LOCKSCREEN_CLOCK_VIEW_SMALL
            }

    override val layout: ClockFaceLayout =
        DefaultClockFaceLayout(view).let { base ->
            if (isLargeClock) SomethingLargeClockLayout(base, hostCtx) else base
        }

    private fun dateText(): String {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        return DateFormat.format(pattern, Date()).toString()
    }

    override val events =
        object : ClockFaceEvents {
            override fun onTimeTick() {
                timeView.text = timespecHandler.getText()
                dateView?.text = dateText()
            }

            override fun onThemeChanged(theme: ThemeConfig) {
                this@SomethingClockFaceController.theme = theme
                timeView.setTextColor(theme.getDefaultColor(pluginCtx))
                dateView?.setTextColor(theme.getDefaultColor(pluginCtx))
            }

            override fun onFontSettingChanged(fontSizePx: Float) {
                timeView.requestTextSize(fontSizePx)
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

    private companion object {
        const val DATE_TEXT_SIZE_SP = 18f
    }
}
