/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.view.View
import kotlin.math.roundToInt

/**
 * The Dot matrix face's time: each digit drawn as large dots on a 5 × 5 grid, the hours bright
 * and the minutes dimmed, with no colon (as on NothingOS). The dots overlap sideways (columns
 * are closer than a dot is wide) and touch top to bottom, which is what gives the digits their
 * soft, bubbly look; Doto's evenly spaced dots don't match it, so the digits are drawn here.
 * The digit shapes are SomethingOS's own.
 *
 * Sizing works like [SomethingClockTextView]: the large clock fills [fitFraction] of the width
 * ([fillWidth]); the small one takes its height from the text size SystemUI asks for.
 */
class SomethingDotClockView(
    context: Context,
    private val fitFraction: Float,
    private val fillWidth: Boolean,
) : View(context), SomethingTimeDisplay {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private var color = Color.WHITE
    private var digits: String = ""
    private var requestedSizePx = 0f

    /** Dot diameter in px, worked out in [onMeasure]. */
    private var dot = 0f

    override fun setTime(time: CharSequence) {
        val newDigits = time.filter { it.isDigit() }.toString()
        if (newDigits == digits) return
        val sizeChanged = newDigits.length != digits.length
        digits = newDigits
        contentDescription = time
        if (sizeChanged) requestLayout()
        invalidate()
    }

    override fun requestTextSize(sizePx: Float) {
        requestedSizePx = sizePx
        requestLayout()
    }

    private var outlined = false

    override fun setOutlined(outlined: Boolean) {
        if (this.outlined == outlined) return
        this.outlined = outlined
        invalidate()
    }

    override fun setTimeColor(color: Int) {
        this.color = color
        invalidate()
    }

    /** Width in dot diameters of [count] digits, including the gaps. */
    private fun widthInDots(count: Int): Float {
        if (count == 0) return 0f
        val digitWidth = (COLUMNS - 1) * COLUMN_PITCH + 1f
        // One gap between hours and minutes, the rest between digits
        val gaps = if (count > 1) HOURS_MINUTES_GAP + (count - 2) * DIGIT_GAP else 0f
        return count * digitWidth + gaps
    }

    private val heightInDots = (ROWS - 1) * ROW_PITCH + 1f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        // Size for four digits whatever the time, so the clock doesn't change size.
        val units = widthInDots(4)
        val available = MeasureSpec.getSize(widthMeasureSpec)
        val byHeight = requestedSizePx * SMALL_HEIGHT_OF_TEXT_SIZE / heightInDots
        val byWidth =
            if (MeasureSpec.getMode(widthMeasureSpec) == MeasureSpec.UNSPECIFIED) Float.MAX_VALUE
            else available * fitFraction / units
        dot =
            when {
                fillWidth && byWidth != Float.MAX_VALUE -> byWidth
                byHeight > 0f -> minOf(byHeight, byWidth)
                else -> 0f
            }
        val width = (units * dot).roundToInt() + paddingLeft + paddingRight
        val height = (heightInDots * dot).roundToInt() + paddingTop + paddingBottom
        setMeasuredDimension(
            resolveSize(width, widthMeasureSpec),
            resolveSize(height, heightMeasureSpec),
        )
    }

    override fun onDraw(canvas: Canvas) {
        if (dot <= 0f || digits.isEmpty()) return
        val half = digits.length / 2
        val firstMinute = digits.length - half
        paint.color = color
        paint.style = Paint.Style.FILL

        if (outlined) {
            // On the always-on display only the outline of the merged dots is drawn (as on
            // NothingOS), with the minutes as bright as the hours. Fill the dots in a layer,
            // then cut a slightly smaller copy of each dot out of it: what's left is a band
            // along the outside edge of the combined shape.
            val ring = dot * RING_WIDTH
            canvas.saveLayer(null, null)
            forEachDot { _, cx, cy -> canvas.drawCircle(cx, cy, dot / 2f, paint) }
            forEachDot { _, cx, cy -> canvas.drawCircle(cx, cy, dot / 2f - ring, cutPaint) }
            canvas.restore()
            return
        }

        // Hours bright, minutes dimmed. The minutes are drawn solid into a layer that's then
        // faded as a whole, so the overlapping dots don't show darker where they overlap.
        forEachDot(until = firstMinute) { _, cx, cy -> canvas.drawCircle(cx, cy, dot / 2f, paint) }
        if (half > 0) {
            canvas.saveLayerAlpha(null, (255 * MINUTES_ALPHA).toInt())
            forEachDot(from = firstMinute) { _, cx, cy ->
                canvas.drawCircle(cx, cy, dot / 2f, paint)
            }
            canvas.restore()
        }
    }

    private val cutPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            style = Paint.Style.FILL
            xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
        }

    /** Calls [draw] with the centre of every dot of digits [from] until [until]. */
    private inline fun forEachDot(
        from: Int = 0,
        until: Int = digits.length,
        draw: (index: Int, cx: Float, cy: Float) -> Unit,
    ) {
        // Centre the digits in the view (the small clock may be given more room than it needs).
        var x =
            paddingLeft +
                (width - paddingLeft - paddingRight - widthInDots(digits.length) * dot) / 2f
        val top = paddingTop + (height - paddingTop - paddingBottom - heightInDots * dot) / 2f
        val firstMinute = digits.length - digits.length / 2
        digits.forEachIndexed { index, c ->
            if (index in from until until) {
                val glyph = GLYPHS[c - '0']
                for (row in 0 until ROWS) {
                    for (column in 0 until COLUMNS) {
                        if (glyph[row][column] == '#') {
                            draw(
                                index,
                                x + column * COLUMN_PITCH * dot + dot / 2f,
                                top + row * ROW_PITCH * dot + dot / 2f,
                            )
                        }
                    }
                }
            }
            x += ((COLUMNS - 1) * COLUMN_PITCH + 1f) * dot
            if (index < digits.length - 1) {
                x += (if (index == firstMinute - 1) HOURS_MINUTES_GAP else DIGIT_GAP) * dot
            }
        }
    }

    private companion object {
        const val ROWS = 5
        const val COLUMNS = 5

        /** Spacing between dot centres, as fractions of a dot's diameter. */
        const val COLUMN_PITCH = 0.68f
        const val ROW_PITCH = 1f

        /** Gaps between digits, in dot diameters. */
        const val DIGIT_GAP = 0.45f
        const val HOURS_MINUTES_GAP = 1f

        const val MINUTES_ALPHA = 0.55f

        /** Outline thickness on the always-on display, as a fraction of a dot's diameter. */
        const val RING_WIDTH = 0.1f

        /** The small clock's dot digits are this tall, as a fraction of SystemUI's text size. */
        const val SMALL_HEIGHT_OF_TEXT_SIZE = 0.72f

        /** Digits 0–9, five rows of five columns; '#' is a dot. */
        val GLYPHS =
            listOf(
                listOf(".###.", "#...#", "#...#", "#...#", ".###."),
                listOf("..#..", ".##..", "..#..", "..#..", "..#.."),
                listOf(".###.", "#...#", "...#.", ".##..", "#####"),
                listOf("####.", "....#", ".###.", "....#", "####."),
                listOf("...#.", "..##.", ".#.#.", "#####", "...#."),
                listOf("#####", "#....", "####.", "....#", "####."),
                listOf(".###.", "#....", "####.", "#...#", ".###."),
                listOf("#####", "....#", "...#.", "..#..", "..#.."),
                listOf(".###.", "#...#", ".###.", "#...#", ".###."),
                listOf(".###.", "#...#", ".####", "....#", ".###."),
            )
    }
}
