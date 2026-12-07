/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

/**
 * The SomethingOS clock faces (NothingOS's styles, see docs/design/lockscreen.md), each drawn
 * as text in a font family registered by SomethingOS (vendor/somethingos/fonts). More faces are
 * added here as they're built.
 *
 * @param clockId the id SystemUI stores in the lock_screen_custom_clock_face setting
 * @param fontFamily a font family name from fonts_customization.xml
 */
enum class SomethingClockFace(
    val clockId: String,
    val nameRes: Int,
    val descriptionRes: Int,
    val thumbnailRes: Int,
    val fontFamily: String,
) {
    /** Large high-contrast serif digits (Old Standard TT), the date above. */
    SERIF(
        clockId = "SOMETHINGOS_SERIF",
        nameRes = R.string.clock_serif_name,
        descriptionRes = R.string.clock_serif_description,
        thumbnailRes = R.drawable.clock_serif_thumbnail,
        fontFamily = "somethingos-serif",
    ),
}
