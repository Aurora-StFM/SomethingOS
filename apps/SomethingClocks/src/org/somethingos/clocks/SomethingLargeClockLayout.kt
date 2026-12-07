/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.android.compose.animation.scene.ElementContentScope
import com.android.compose.animation.scene.MovableElementContentScope
import com.android.systemui.customization.clocks.view.DefaultClockFaceLayout
import com.android.systemui.plugins.keyguard.ui.clocks.ClockFaceLayout
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.BaseLockscreenElement.ElementSource
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElement
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenElementKeys
import com.android.systemui.plugins.keyguard.ui.composable.elements.LockscreenScope
import com.android.systemui.plugins.keyguard.ui.composable.elements.MovableLockscreenElement

/**
 * The large clock's layout: the default one, plus our own version of the large clock region.
 *
 * SystemUI's region (ClockRegionElementProvider) puts the large clock in the middle of the
 * screen. NothingOS has it near the top, centred, with the date above it (the date is part of
 * the clock's view, see SomethingClockFaceController). A clock can replace a region by
 * providing an element with the same key and a higher [ElementSource], which is what this does.
 *
 * Careful with Compose here: the plugin's code runs against SystemUI's copy of Compose, which
 * R8 has stripped of the tracing calls that inline composables (Column, Row, Box,
 * CompositionLocal.current, ...) compile to. Calling one crashes SystemUI with
 * NoSuchMethodError (sourceInformationMarkerStart). Only call non-inline composables, and
 * place things with modifiers.
 *
 * The clock element itself is ours too: SystemUI's (in DefaultClockFaceLayout) applies its
 * anti-burn-in modifier, which shrinks the clock on the always-on display. NothingOS keeps the
 * clock full size and moves it down the screen instead, which SomethingClockFaceController does
 * from the doze animation.
 */
class SomethingLargeClockLayout(
    private val base: DefaultClockFaceLayout,
    private val hostCtx: Context,
) : ClockFaceLayout by base {

    override val elements: List<BaseLockscreenElement> by lazy {
        listOf(LargeClockElement(), LargeClockRegion())
    }

    /** SystemUI's top margin for the clock, in dp, so we start where its own region would. */
    private val topMarginDp: Float by lazy {
        val res = hostCtx.resources
        val id = res.getIdentifier("keyguard_clock_top_margin", "dimen", hostCtx.packageName)
        if (id != 0) res.getDimensionPixelSize(id) / res.displayMetrics.density else 0f
    }

    private inner class LargeClockElement : MovableLockscreenElement {
        override val key = LockscreenElementKeys.Clock.Large
        override val context: Context = base.view.context
        override val source = ElementSource.DYNAMIC

        @Composable
        override fun LockscreenScope<MovableElementContentScope>.LockscreenElement() {
            // Like SystemUI's, without burnInAware (see the class comment)
            DefaultClockFaceLayout.ClockView(base.view, Modifier.wrapContentSize().nonAuthUI())
        }
    }

    private inner class LargeClockRegion : LockscreenElement {
        override val key = LockscreenElementKeys.Region.Clock.Large
        override val context: Context = base.view.context
        override val source = ElementSource.DYNAMIC

        @Composable
        override fun LockscreenScope<ElementContentScope>.LockscreenElement() {
            LockscreenElement(
                LockscreenElementKeys.Clock.Large,
                Modifier.fillMaxWidth()
                    .wrapContentWidth(Alignment.CenterHorizontally)
                    .padding(top = topMarginDp.dp),
            )
        }
    }
}
