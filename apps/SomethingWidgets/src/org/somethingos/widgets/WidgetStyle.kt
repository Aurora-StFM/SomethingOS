/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.app.WallpaperManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.res.ColorStateList
import android.provider.Settings
import android.widget.RemoteViews

/**
 * The SomethingOS style picked in Wallpaper & style > Theme & Style (docs/design/theme-and-style.md),
 * and the widget colours it gives:
 * - Classic: solid surfaces in NothingOS's greys (SystemUI keeps the system palette grey), red
 *   accents. This is what the layouts' own colours already are, so nothing is changed.
 * - Translucent: see-through surfaces (the launcher and SystemUI blur the wallpaper behind
 *   them), accents in the colour picked from the wallpaper.
 * - Dynamic: surfaces and accents from Android's wallpaper colours.
 *
 * Colours that differ between light and dark theme are sent as a pair, so the host picks the
 * right one when the theme changes without the widget being sent again. Dynamic colours are sent
 * as resources, so the host resolves them against the current palette.
 */
enum class WidgetStyle {
    CLASSIC,
    TRANSLUCENT,
    DYNAMIC;

    companion object {
        /** Secure settings written by the theme picker (SomethingThemeStyleViewModel). */
        private const val STYLE_SETTING = "somethingos_theme_style"
        private const val COLOUR_SETTING = "somethingos_translucent_colour"

        /**
         * Translucent: a black (white in light theme) wash over the lightly blurred wallpaper,
         * about 43%, matched to NothingOS (Phone (4a) Pro) with the same wallpaper.
         */
        private const val TRANSLUCENT_ALPHA = 0x6E
        private const val DARK_SURFACE = 0x000000
        private const val LIGHT_SURFACE = 0xFFFFFF
        /** Accent if no colour was picked yet: SomethingOS red. */
        private const val DEFAULT_ACCENT = 0xFFE5322D.toInt()

        fun current(context: Context): WidgetStyle =
            when (Settings.Secure.getString(context.contentResolver, STYLE_SETTING)) {
                "translucent" -> TRANSLUCENT
                "dynamic" -> DYNAMIC
                else -> CLASSIC
            }

        /** The picked colour, or (none picked yet) the wallpaper's main colour. */
        private fun translucentAccent(context: Context): Int {
            val colour = Settings.Secure.getInt(context.contentResolver, COLOUR_SETTING, 0)
            if (colour != 0) return colour or 0xFF000000.toInt()
            return try {
                WallpaperManager.getInstance(context)
                    .getWallpaperColors(WallpaperManager.FLAG_SYSTEM)
                    ?.primaryColor
                    ?.toArgb() ?: DEFAULT_ACCENT
            } catch (e: RuntimeException) {
                DEFAULT_ACCENT
            }
        }

        private fun csl(colour: Int) = ColorStateList.valueOf(colour)

        private fun alpha(colour: Int, alpha: Int) = (alpha shl 24) or (colour and 0xFFFFFF)

        /**
         * Colours [views] for the current style. [accentText] and [secondHand] are the views
         * drawn in the accent colour, [track] the battery pies' tracks; any may be absent from
         * the layout (0). Nothing is changed for Classic or on the always-on display.
         */
        fun apply(
            context: Context,
            views: RemoteViews,
            aod: Boolean,
            accentImages: IntArray = intArrayOf(),
            accentText: IntArray = intArrayOf(),
            secondHand: Int = 0,
            track: Int = 0,
        ) {
            if (aod) return
            when (current(context)) {
                CLASSIC -> return
                TRANSLUCENT -> {
                    views.setColorStateList(
                        android.R.id.background,
                        "setBackgroundTintList",
                        csl(alpha(LIGHT_SURFACE, TRANSLUCENT_ALPHA)),
                        csl(alpha(DARK_SURFACE, TRANSLUCENT_ALPHA)),
                    )
                    val accent = csl(translucentAccent(context))
                    for (id in accentImages) views.setColorStateList(id, "setImageTintList", accent)
                    for (id in accentText) views.setColorStateList(id, "setTextColor", accent)
                    if (secondHand != 0) {
                        views.setColorStateList(secondHand, "setSecondHandTintList", accent)
                    }
                    if (track != 0) {
                        // The text colour, faint, so the track shows the wallpaper's tint
                        views.setColorStateList(
                            track,
                            "setImageTintList",
                            csl(0x33000000),
                            csl(0x40FFFFFF),
                        )
                    }
                }
                DYNAMIC -> {
                    views.setColorStateList(
                        android.R.id.background,
                        "setBackgroundTintList",
                        R.color.widget_background_dynamic,
                    )
                    for (id in accentImages) {
                        views.setColorStateList(id, "setImageTintList", R.color.widget_accent_dynamic)
                    }
                    for (id in accentText) {
                        views.setColorStateList(id, "setTextColor", R.color.widget_accent_dynamic)
                    }
                    if (secondHand != 0) {
                        views.setColorStateList(
                            secondHand,
                            "setSecondHandTintList",
                            R.color.widget_accent_dynamic,
                        )
                    }
                    if (track != 0) {
                        views.setColorStateList(track, "setImageTintList", R.color.widget_track_dynamic)
                    }
                }
            }
        }
    }
}

/**
 * Sends every widget again after the style or its colour changes. The theme picker sends
 * [ACTION_STYLE_CHANGED] to this app when it writes the settings.
 */
class WidgetStyleReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_STYLE_CHANGED) return
        val pending = goAsync()
        try {
            for (widget in ALL) widget.refreshAll(context)
        } finally {
            pending.finish()
        }
    }

    companion object {
        /** Must match SomethingThemeStyleViewModel in the theme picker. */
        const val ACTION_STYLE_CHANGED = "org.somethingos.widgets.action.STYLE_CHANGED"

        private val ALL: List<SomethingWidget>
            get() =
                listOf(
                    DotClockWidget(),
                    AnalogueClockWidget(),
                    DateWidget(),
                    BatteryWidget(),
                    SunWidget(),
                    WeatherWidget(),
                )
    }
}
