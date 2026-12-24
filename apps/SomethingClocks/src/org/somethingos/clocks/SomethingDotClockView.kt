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
    /**
     * The large clock's dot diameter as a share of the width. Float.MAX_VALUE sizes the dots so
     * the widest time fills [fitFraction] of the width (tablets, where the clock fills the lock
     * screen column).
     */
    private val dotOfWidth: Float = DOT_OF_WIDTH,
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
        // Digits have different widths, so the small clock's width can change with the time
        val sizeChanged = !fillWidth && widthInDots(newDigits) != widthInDots(digits)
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

    /** Width in dot diameters of [digit]: only the columns it uses (a 1 is narrow). */
    private fun digitWidth(digit: Char): Float {
        val (first, last) = GLYPH_COLUMNS[digit - '0']
        return (last - first) * COLUMN_PITCH + 1f
    }

    /** Width in dot diameters of [text]'s digits, including the gaps between them. */
    private fun widthInDots(text: String): Float {
        if (text.isEmpty()) return 0f
        val gaps = (text.length - 1).coerceAtLeast(0) * DIGIT_GAP
        return text.sumOf { digitWidth(it).toDouble() }.toFloat() + gaps
    }

    private val heightInDots = (ROWS - 1) * ROW_PITCH + 1f

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(widthMeasureSpec)
        val bounded = MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED
        // The widest possible time must always fit
        val widestFits = if (bounded) available * fitFraction / widthInDots(WIDEST) else Float.MAX_VALUE
        dot =
            if (fillWidth && bounded) {
                // Large clock: dots a fixed share of the width, as on NothingOS, so the clock
                // keeps its size whatever the time
                minOf(available * dotOfWidth, widestFits)
            } else {
                val byHeight = requestedSizePx * SMALL_HEIGHT_OF_TEXT_SIZE / heightInDots
                if (byHeight > 0f) minOf(byHeight, widestFits) else 0f
            }
        // The large clock takes the whole width (digits are centred in it) so it doesn't jump
        // around as their width changes; the small one is as wide as its digits.
        val contentWidth = if (fillWidth && bounded) available else (widthInDots(digits) * dot).roundToInt()
        val width = contentWidth + if (fillWidth && bounded) 0 else paddingLeft + paddingRight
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
                (width - paddingLeft - paddingRight - widthInDots(digits) * dot) / 2f
        val top = paddingTop + (height - paddingTop - paddingBottom - heightInDots * dot) / 2f
        digits.forEachIndexed { index, c ->
            if (index in from until until) {
                val glyph = GLYPHS[c - '0']
                val firstColumn = GLYPH_COLUMNS[c - '0'].first
                for (row in 0 until ROWS) {
                    for (column in 0 until COLUMNS) {
                        if (glyph[row][column] == '#') {
                            draw(
                                index,
                                x + (column - firstColumn) * COLUMN_PITCH * dot + dot / 2f,
                                top + row * ROW_PITCH * dot + dot / 2f,
                            )
                        }
                    }
                }
            }
            x += digitWidth(c) * dot
            if (index < digits.length - 1) x += DIGIT_GAP * dot
        }
    }

    internal companion object {
        const val ROWS = 5
        const val COLUMNS = 5

        /** Spacing between dot centres, as fractions of a dot's diameter. */
        const val COLUMN_PITCH = 0.68f
        const val ROW_PITCH = 1f

        /** Gap between digits, in dot diameters (NothingOS: even, about three quarters). */
        const val DIGIT_GAP = 0.75f

        /** The large clock's dot diameter as a share of the width (NothingOS: about 4.5%). */
        const val DOT_OF_WIDTH = 0.045f

        /** The widest time these digits can make. */
        const val WIDEST = "0000"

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
                listOf(".###.", "#...#", "..##.", ".#...", "#####"),
                listOf(".###.", "#...#", "..##.", "#...#", ".###."),
                listOf("..#..", ".##..", "#.#..", "####.", "..#.."),
                listOf("#####", "#....", "####.", "....#", "####."),
                listOf("..##.", ".#...", "####.", "#...#", ".###."),
                listOf("#####", "....#", "...#.", "..#..", "..#.."),
                listOf(".###.", "#...#", ".###.", "#...#", ".###."),
                listOf(".###.", "#...#", ".####", "...#.", ".##.."),
            )

        /** The first and last column each digit uses. */
        val GLYPH_COLUMNS: List<Pair<Int, Int>> =
            GLYPHS.map { rows ->
                val used = (0 until COLUMNS).filter { column -> rows.any { it[column] == '#' } }
                used.first() to used.last()
            }
    }
}
