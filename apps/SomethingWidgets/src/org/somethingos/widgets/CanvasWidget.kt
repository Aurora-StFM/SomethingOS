/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.widgets

import android.appwidget.AppWidgetManager
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Typeface
import android.widget.RemoteViews
import kotlin.math.roundToInt

/**
 * The three layers a [CanvasWidget] draws into, each in white: the layout tints them (track:
 * mid grey, foreground: text colour, accent: red), so one drawing works in light and dark theme.
 * Sizes are in pixels; [dp] converts.
 */
class WidgetLayers(
    val width: Int,
    val height: Int,
    val density: Float,
    /** On the always-on display (SomethingOS lock screen): draw outlines, not fills. */
    val aod: Boolean = false,
) {
    val track: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val foreground: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val accent: Bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ALPHA_8)
    val trackCanvas = Canvas(track)
    val foregroundCanvas = Canvas(foreground)
    val accentCanvas = Canvas(accent)

    fun dp(value: Float) = value * density

    /** A white fill or stroke paint, antialiased. */
    fun paint(style: Paint.Style = Paint.Style.FILL, alpha: Int = 255) =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = android.graphics.Color.WHITE
            this.alpha = alpha
            this.style = style
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }

    /** Text in the UI font (Geist), or the dot font, [size] px. */
    fun textPaint(size: Float, dots: Boolean = false, alpha: Int = 255) =
        paint(alpha = alpha).apply {
            textSize = size
            typeface =
                if (dots) Typeface.create(DOT_FONT, Typeface.NORMAL)
                else Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }

    companion object {
        /** SomethingOS's dot-matrix family (Doto), registered by the overlays fork. */
        const val DOT_FONT = "somethingos-dot"
    }
}

/**
 * A widget drawn in code ([draw]) instead of from layout views: battery pies, the sun's curve,
 * weather icons. It's drawn for each size the host may show it at.
 */
abstract class CanvasWidget : SomethingWidget(R.layout.widget_canvas) {

    /** Draws the widget into [layers]; [appWidgetId] picks per-widget settings. */
    protected abstract fun draw(context: Context, appWidgetId: Int, layers: WidgetLayers)

    /** What the widget says to screen readers. */
    protected abstract fun describe(context: Context, appWidgetId: Int): String

    override val accentImageIds = intArrayOf(R.id.layer_accent)
    override val trackId = R.id.layer_track

    /** Round when square (1 x 1 weather), instead of a rounded square. */
    protected open val roundWhenSquare = false

    override fun sized(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
        pill: Boolean,
    ) {
        if (!pill && roundWhenSquare) {
            views.setInt(
                android.R.id.background,
                "setBackgroundResource",
                R.drawable.widget_background_circle,
            )
        }
        val density = context.resources.displayMetrics.density
        // Drawn at the real size; capped so a huge launcher cell can't exceed the memory a
        // widget may send.
        val scale = minOf(density, MAX_SIDE_PX / maxOf(width, height))
        // SystemUI sets this option while the lock screen is on the always-on display
        val aod =
            appWidgetId != AppWidgetManager.INVALID_APPWIDGET_ID &&
                try {
                    AppWidgetManager.getInstance(context)
                        ?.getAppWidgetOptions(appWidgetId)
                        ?.getBoolean(OPTION_AOD, false) ?: false
                } catch (e: RuntimeException) {
                    false
                }
        val layers =
            WidgetLayers(
                (width * scale).roundToInt().coerceAtLeast(1),
                (height * scale).roundToInt().coerceAtLeast(1),
                scale,
                aod,
            )
        draw(context, appWidgetId, layers)
        views.setImageViewBitmap(R.id.layer_track, layers.track)
        views.setImageViewBitmap(R.id.layer_foreground, layers.foreground)
        views.setImageViewBitmap(R.id.layer_accent, layers.accent)
        views.setContentDescription(android.R.id.background, describe(context, appWidgetId))
        decorate(context, appWidgetId, views, width, height)
    }

    /** Adds anything beyond the picture, such as tap areas, for a [width] x [height] dp shape. */
    protected open fun decorate(
        context: Context,
        appWidgetId: Int,
        views: RemoteViews,
        width: Float,
        height: Float,
    ) {}

    private companion object {
        const val MAX_SIDE_PX = 900f
        /** Must match SomethingLockscreenWidgets.OPTION_AOD in SystemUI. */
        const val OPTION_AOD = "org.somethingos.widget.AOD"
    }
}
