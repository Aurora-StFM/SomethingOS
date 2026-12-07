/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

/**
 * A view that shows a clock face's time: text in a font ([SomethingClockTextView]) or drawn
 * digits ([SomethingDotClockView]).
 */
interface SomethingTimeDisplay {
    /** Shows [time] ("19:46"). */
    fun setTime(time: CharSequence)

    /** The size SystemUI asks for, in px (a text size). */
    fun requestTextSize(sizePx: Float)

    fun setTimeColor(color: Int)

    /** Draws the time as outlines (the always-on display) or filled. */
    fun setOutlined(outlined: Boolean)
}
