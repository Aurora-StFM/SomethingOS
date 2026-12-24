/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.app.AlarmManager
import android.content.res.Resources
import android.graphics.Color
import android.graphics.Typeface
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ImageSpan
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
import com.android.systemui.customization.clocks.TimeKeeper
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
    private val timeKeeper: TimeKeeper,
    messageBuffer: MessageBuffer,
    face: SomethingClockFace,
    private val isLargeClock: Boolean,
) : ClockFaceController {

    private val logger = Logger(messageBuffer, "SomethingClock")
    private val timespecHandler =
        DigitalTimespecHandler(DigitalTimespec.TIME_FULL_FORMAT, timeFormatter)

    override val config = ClockFaceConfig()
    override var theme = ThemeConfig(isDarkTheme = true, settings.seedColor)

    /**
     * Tablets: the lock screen puts the large clock in a column as wide as the widgets and
     * notifications below it (frameworks_base fork), and the clock fills that column.
     */
    private val isTablet = pluginCtx.resources.configuration.smallestScreenWidthDp >= 600

    /** The time itself: text in the face's font, or drawn dot digits. */
    private val timeDisplay: SomethingTimeDisplay =
        if (face.dots) {
            SomethingDotClockView(
                pluginCtx,
                fitFraction =
                    when {
                        !isLargeClock -> SMALL_FIT_FRACTION
                        isTablet -> TABLET_FIT_FRACTION
                        else -> DOTS_FIT_FRACTION
                    },
                fillWidth = isLargeClock,
                dotOfWidth =
                    if (isTablet) Float.MAX_VALUE else SomethingDotClockView.DOT_OF_WIDTH,
            )
        } else {
            SomethingClockTextView(
                    pluginCtx,
                    fitFraction =
                        when {
                            !isLargeClock -> SMALL_FIT_FRACTION
                            isTablet -> TABLET_FIT_FRACTION
                            else -> LARGE_FIT_FRACTION
                        },
                    dotColon = isLargeClock && face.dotColon,
                    fillWidth = isLargeClock,
                )
                .apply {
                    typeface =
                        Typeface.create(
                            face.fontFamily,
                            if (face.bold) Typeface.BOLD else Typeface.NORMAL,
                        )
                    if (isLargeClock) letterSpacing = face.letterSpacing
                    // The large clock sits centred under the date, as in NothingOS
                    gravity =
                        if (isLargeClock) Gravity.CENTER
                        else Gravity.START or Gravity.CENTER_VERTICAL
                    includeFontPadding = false
                    setSingleLine(true)
                }
        }

    private val timeView: View = timeDisplay as View

    init {
        timeDisplay.setTime(timespecHandler.getText())
        timeDisplay.setTimeColor(Color.WHITE)
        timeView.visibility = View.VISIBLE
    }

    /** Colour of the time and date: white, or the colour the user picked for the clock. */
    private var textColor = Color.WHITE

    /**
     * The line above the large clock, as in NothingOS: the date ("Mon 7 Dec"), then the next
     * alarm, if there is one ("⏰ 06:20"). In the system UI font (Geist, or Roboto if chosen).
     */
    private val dateView: TextView? =
        if (!isLargeClock) null
        else
            TextView(pluginCtx).apply {
                setTextSize(TypedValue.COMPLEX_UNIT_SP, DATE_TEXT_SIZE_SP)
                typeface = Typeface.create(systemBodyFontFamily(), Typeface.NORMAL)
                includeFontPadding = false
                gravity = Gravity.CENTER
                setSingleLine(true)
                setTextColor(Color.WHITE)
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
                    addView(
                        timeView,
                        LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT).apply {
                            topMargin = dp(DATE_GAP_DP)
                        },
                    )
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

    private fun dp(value: Float): Int =
        TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP,
                value,
                pluginCtx.resources.displayMetrics,
            )
            .toInt()

    /** The system's UI font family, as set by SomethingOS's font overlays. */
    private fun systemBodyFontFamily(): String {
        val res = Resources.getSystem()
        val id = res.getIdentifier("config_bodyFontFamily", "string", "android")
        return if (id != 0) res.getString(id) else "sans-serif"
    }

    private fun dateText(): CharSequence {
        val locale = Locale.getDefault()
        val pattern = DateFormat.getBestDateTimePattern(locale, "EEEdMMM")
        val line = SpannableStringBuilder(DateFormat.format(pattern, Date()))
        nextAlarmText()?.let { alarm ->
            val icon = pluginCtx.getDrawable(R.drawable.ic_alarm)?.mutate()
            if (icon != null) {
                val size = (dateView?.textSize ?: dp(DATE_TEXT_SIZE_SP).toFloat()).toInt()
                icon.setBounds(0, 0, size, size)
                icon.setTint(textColor)
                line.append(ALARM_GAP)
                val start = line.length
                line.append(" ")
                line.setSpan(
                    ImageSpan(icon, ImageSpan.ALIGN_CENTER),
                    start,
                    start + 1,
                    Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
                )
                line.append(" ")
            } else {
                line.append(ALARM_GAP)
            }
            line.append(alarm)
        }
        return line
    }

    /** The next alarm's time ("06:20"), or null if no alarm is set. */
    private fun nextAlarmText(): String? {
        val alarm =
            pluginCtx.getSystemService(AlarmManager::class.java)?.nextAlarmClock ?: return null
        val pattern = if (DateFormat.is24HourFormat(pluginCtx)) "HH:mm" else "h:mm"
        return DateFormat.format(pattern, alarm.triggerTime).toString()
    }

    /** How far into the always-on display we are (0 awake, 1 fully dozing). */
    private var dozeFraction = 0f

    /**
     * On the always-on display NothingOS keeps the large clock full size and moves it down the
     * screen, then slides it back up on waking; the doze fraction drives that here. While
     * dozing it also drifts by a few pixels each minute so the same pixels aren't lit all
     * night (what SystemUI's own anti-burn-in does, which we've turned off for the large clock,
     * see SomethingLargeClockLayout). The small clock keeps SystemUI's handling.
     */
    private fun applyDozePosition() {
        if (!isLargeClock) return
        val metrics = pluginCtx.resources.displayMetrics
        val drop = metrics.heightPixels * AOD_DROP_OF_SCREEN
        // A new small offset each minute, the same one all minute
        val minute = (System.currentTimeMillis() / 60_000L)
        val random = java.util.Random(minute)
        val driftX = (random.nextFloat() * 2f - 1f) * dp(BURN_IN_DRIFT_DP)
        val driftY = (random.nextFloat() * 2f - 1f) * dp(BURN_IN_DRIFT_DP)
        view.translationX = driftX * dozeFraction
        view.translationY = (drop + driftY) * dozeFraction
    }

    private fun applyColor() {
        timeDisplay.setTimeColor(textColor)
        dateView?.setTextColor(textColor)
        dateView?.text = dateText()
    }

    override val events =
        object : ClockFaceEvents {
            override fun onTimeTick() {
                // The formatter reads the time keeper's calendar, which only moves when it's
                // told to: without this the clock stays at the time it was created.
                timeKeeper.updateTime()
                applyDozePosition()
                timeDisplay.setTime(timespecHandler.getText())
                dateView?.text = dateText()
            }

            override fun onThemeChanged(theme: ThemeConfig) {
                this@SomethingClockFaceController.theme = theme
                // NothingOS's clock is plain white unless a colour is picked for it
                textColor = theme.seedColor ?: Color.WHITE
                applyColor()
            }

            override fun onFontSettingChanged(fontSizePx: Float) {
                timeDisplay.requestTextSize(fontSizePx)
                logger.i("Clock text size set to $fontSizePx px")
            }

            override fun onTargetRegionChanged(targetRegion: VRect) {}

            override fun onSecondaryDisplayChanged(onSecondaryDisplay: Boolean) {}
        }

    override val animations =
        object : ClockAnimations {
            override fun enter() {}

            override fun doze(fraction: Float) {
                dozeFraction = fraction
                timeDisplay.setOutlined(fraction >= OUTLINE_FROM_DOZE)
                applyDozePosition()
            }

            override fun fold(fraction: Float) {}

            override fun charge() {}

            override fun onPickerCarouselSwiping(swipingFraction: Float) {}

            override fun onPositionAnimated(args: ClockPositionAnimationArgs) {}

            override fun onFidgetTap(x: Float, y: Float) {}

            override fun onFontAxesChanged(style: ClockAxisStyle) {}
        }

    private companion object {
        const val DATE_TEXT_SIZE_SP = 20f
        /** Gap between the date line and the time. */
        const val DATE_GAP_DP = 4f
        /** Space between the date and the next alarm. */
        const val ALARM_GAP = "  "
        /** How much of the width the large clock may fill (NothingOS: about two thirds). */
        const val LARGE_FIT_FRACTION = 0.68f
        const val SMALL_FIT_FRACTION = 0.92f
        /** How far the large clock moves down on the always-on display (NothingOS: ~12%). */
        const val AOD_DROP_OF_SCREEN = 0.12f
        /** Most the clock drifts from its place on the always-on display, each way. */
        const val BURN_IN_DRIFT_DP = 8f
        /** The time is drawn as outlines once this far into dozing. */
        const val OUTLINE_FROM_DOZE = 0.5f
        /**
         * Most of the width the dot-matrix digits may take. They're sized by their dots (see
         * SomethingDotClockView), so this only stops the widest times running off the screen.
         */
        const val DOTS_FIT_FRACTION = 0.85f
        /**
         * Tablets: the widest time fills the lock screen column, minus the widget grid's inset
         * (6dp each side of 440dp), so the clock lines up with the widgets below it.
         */
        const val TABLET_FIT_FRACTION = 0.97f
    }
}
