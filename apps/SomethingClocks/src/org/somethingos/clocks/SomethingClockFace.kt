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
 * @param bold whether to use the family's bold weight
 * @param letterSpacing extra space between the large clock's digits, in ems (negative is tighter)
 * @param dotColon whether the large clock draws its colon as two small dots
 */
enum class SomethingClockFace(
    val clockId: String,
    val nameRes: Int,
    val descriptionRes: Int,
    val thumbnailRes: Int,
    val fontFamily: String,
    val bold: Boolean = false,
    val letterSpacing: Float = 0f,
    val dotColon: Boolean = false,
) {
    /** Large high-contrast serif digits (Old Standard TT), the date above. */
    SERIF(
        clockId = "SOMETHINGOS_SERIF",
        nameRes = R.string.clock_serif_name,
        descriptionRes = R.string.clock_serif_description,
        thumbnailRes = R.drawable.clock_serif_thumbnail,
        fontFamily = "somethingos-serif",
        // NothingOS's serif clock has its digits nearly touching and a small colon. (Bold
        // was tried and looked further from it than the regular weight.)
        letterSpacing = -0.05f,
        dotColon = true,
    ),
}
