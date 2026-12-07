/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.util.TypedValue
import android.view.View.MeasureSpec
import android.widget.TextView

/**
 * The clock's text, at the size SystemUI asks for ([requestTextSize]) unless the time is wider
 * than the space it's given, in which case it shrinks to fit. SystemUI picks the large clock's
 * size for its own narrow digits; wider faces (like the serif one) would run off the screen.
 */
class SomethingClockTextView(context: Context) : TextView(context) {

    private var requestedSizePx = 0f

    fun requestTextSize(sizePx: Float) {
        requestedSizePx = sizePx
        setTextSize(TypedValue.COMPLEX_UNIT_PX, sizePx)
    }

    override fun onMeasure(widthMeasureSpec: Int, heightMeasureSpec: Int) {
        val available = MeasureSpec.getSize(widthMeasureSpec)
        if (requestedSizePx > 0f && MeasureSpec.getMode(widthMeasureSpec) != MeasureSpec.UNSPECIFIED) {
            val room = (available - paddingLeft - paddingRight) * FIT_FRACTION
            val widthAtRequested = paint.measureText(text, 0, text.length) / textSize * requestedSizePx
            val target =
                if (widthAtRequested > room && widthAtRequested > 0f) {
                    requestedSizePx * room / widthAtRequested
                } else {
                    requestedSizePx
                }
            if (kotlin.math.abs(target - textSize) > 0.5f) {
                setTextSize(TypedValue.COMPLEX_UNIT_PX, target)
            }
        }
        super.onMeasure(widthMeasureSpec, heightMeasureSpec)
    }

    private companion object {
        /** Leave a little room at the sides. */
        const val FIT_FRACTION = 0.92f
    }
}
