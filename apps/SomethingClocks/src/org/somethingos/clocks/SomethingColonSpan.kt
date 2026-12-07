/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Rect
import android.text.style.ReplacementSpan
import kotlin.math.roundToInt

/**
 * Draws the time's colon as two small dots, narrower than the font's own colon, so the large
 * clock's digits sit close together (as on NothingOS). The dots are placed against the height
 * of the digits, not the font's colon, so they line up whatever the font.
 */
class SomethingColonSpan : ReplacementSpan() {

    private val digitBounds = Rect()

    private fun digitHeight(paint: Paint): Int {
        paint.getTextBounds("0", 0, 1, digitBounds)
        return digitBounds.height()
    }

    override fun getSize(
        paint: Paint,
        text: CharSequence?,
        start: Int,
        end: Int,
        fm: Paint.FontMetricsInt?,
    ): Int {
        // Keep the line as tall as the digits' font, as the colon glyph would.
        fm?.let { paint.getFontMetricsInt(it) }
        return (digitHeight(paint) * WIDTH).roundToInt()
    }

    override fun draw(
        canvas: Canvas,
        text: CharSequence?,
        start: Int,
        end: Int,
        x: Float,
        top: Int,
        y: Int,
        bottom: Int,
        paint: Paint,
    ) {
        val height = digitHeight(paint)
        val digitTop = y + digitBounds.top
        val centreX = x + height * WIDTH / 2f
        val radius = height * DOT_RADIUS
        canvas.drawCircle(centreX, digitTop + height * UPPER_DOT, radius, paint)
        canvas.drawCircle(centreX, digitTop + height * LOWER_DOT, radius, paint)
    }

    private companion object {
        /** All as fractions of the digits' height. */
        const val WIDTH = 0.2f
        const val DOT_RADIUS = 0.03f
        const val UPPER_DOT = 0.37f
        const val LOWER_DOT = 0.74f
    }
}
