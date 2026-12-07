/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.text.Layout
import android.text.SpannableString
import android.text.Spanned
import android.text.TextPaint
import android.util.TypedValue
import android.view.View.MeasureSpec
import android.widget.TextView
import kotlin.math.abs

/**
 * The clock's text, at the size SystemUI asks for ([requestTextSize]) unless that would be wider
 * than [fitFraction] of the space it's given, in which case it shrinks to fit. SystemUI picks
 * the large clock's size for its own digits, so it suits other faces badly: too big for wide
 * ones, too small for tightly set ones. With [fillWidth] the text is always sized to fill
 * [fitFraction] of the width, larger or smaller than SystemUI's size.
 *
 * The width is measured with the widest time ("88:88"), not the current one, so the clock
 * doesn't change size from minute to minute.
 *
 * @param dotColon draw the colon as two small dots ([SomethingColonSpan])
 * @param fillWidth size the text to [fitFraction] of the width, even if larger than asked
 */
class SomethingClockTextView(
    context: Context,
    private val fitFraction: Float,
    private val dotColon: Boolean,
    private val fillWidth: Boolean,
) : TextView(context), SomethingTimeDisplay {

    private var requestedSizePx = 0f

    override fun requestTextSize(sizePx: Float) {
        requestedSizePx = sizePx
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
    }

    /** Shows [time], with the colon drawn as dots if asked to. */
    override fun setTime(time: CharSequence) {
        text = styled(time)
    }

    override fun setTimeColor(color: Int) = setTextColor(color)

    override fun setOutlined(outlined: Boolean) {
        paint.style = if (outlined) android.graphics.Paint.Style.STROKE else android.graphics.Paint.Style.FILL
        paint.strokeWidth = textSize * OUTLINE_WIDTH
        invalidate()
    }

    private fun styled(time: CharSequence): CharSequence {
        if (!dotColon) return time
        val spannable = SpannableString(time)
        time.forEachIndexed { i, c ->
            if (c == ':') {
                spannable.setSpan(SomethingColonSpan(), i, i + 1, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            }
        }
        return spannable
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(widthMeasureSpec)
        if (requestedSizePx > 0f && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val room = (available - paddingLeft - paddingRight) * fitFraction
            val measurePaint = TextPaint(paint).apply { textSize = requestedSizePx }
            val widest = Layout.getDesiredWidth(styled(WIDEST_TIME), measurePaint)
            val target =
                if (widest > 0f && (widest > room || fillWidth)) requestedSizePx * room / widest
                else requestedSizePx
            if (abs(target - textSize) > 0.5f) {
                setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private companion object {
        const val WIDEST_TIME = "88:88"
        /** Outline thickness on the always-on display, as a fraction of the text size. */
        const val OUTLINE_WIDTH = 0.012f
    }
}
