/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import com.android.compose.animation.scene.ElementContentScope
import com.android.systemui.customization.clocks.view.DefaultClockFaceLayout
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceLayout
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope

/**
 * The large clock's layout: the default one, plus our own version of the large clock region.
 *
 * SystemUI's region (ClockRegionElementProvider) puts the large clock in the middle of the
 * screen, with the date only if a smartspace plugin is installed (LineageOS has none). NothingOS
 * has the date near the top, with the clock right under it, both centred. A clock can replace a
 * region by providing an element with the same key and a higher [ElementSource], which is what
 * this does.
 */
class SomethingLargeClockLayout(
    private val base: DefaultClockFaceLayout,
    private val dateView: View,
    private val hostCtx: Context,
) : ClockFaceLayout by base {

    override val elements: List<BaseLockscreenElement> by lazy { base.elements + LargeClockRegion() }

    /** SystemUI's top margin for the clock, so we start where its own region would. */
    private val topMarginPx: Int by lazy {
        val res = hostCtx.resources
        val id = res.getIdentifier("keyguard_clock_top_margin", "dimen", hostCtx.packageName)
        if (id != 0) res.getDimensionPixelSize(id) else 0
    }

    private inner class LargeClockRegion : LockscreenElement {
        override val key = LockscreenElementKeys.Region.Clock.Large
        override val context: Context = dateView.context
        override val source = ElementSource.DYNAMIC

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            val topMargin = with(LocalDensity.current) { topMarginPx.toDp() }
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.fillMaxSize().padding(top = topMargin),
            ) {
                DefaultClockFaceLayout.ClockView(
                    dateView,
                    Modifier.wrapContentSize().burnInAware(isClock = false).nonAuthUI(),
                )
                LockscreenElement(LockscreenElementKeys.Clock.Large, Modifier)
            }
        }
    }
}
