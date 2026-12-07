/*
 * SPDX-FileCopyrightText: 2026 The SomethingOS Project
 * SPDX-License-Identifier: Apache-2.0
 */

package org.somethingos.clocks

import android.content.Context
import com.android.internal.annotations.Keep
import com.android.systemui.customization.clocks.TimeKeeperImpl
import com.android.systemui.log.LogcatOnlyMessageBuffer
import com.android.systemui.log.core.LogLevel
import com.android.systemui.plugins.annotations.Requires
import com.android.systemui.plugins.keyguard.ui.clocks.ClockController
import com.android.systemui.plugins.keyguard.ui.clocks.ClockMessageBuffers
import com.android.systemui.plugins.keyguard.ui.clocks.ClockMetadata
import com.android.systemui.plugins.keyguard.ui.clocks.ClockPickerConfig
import com.android.systemui.plugins.keyguard.ui.clocks.ClockProviderPlugin
import com.android.systemui.plugins.keyguard.ui.clocks.ClockSettings

/**
 * SystemUI's entry point into the SomethingOS clock faces (see [SomethingClockFace]). SystemUI
 * lists the faces in its clock picker and creates the chosen one.
 */
@Keep
@Requires(target = ClockProviderPlugin::class, version = ClockProviderPlugin.VERSION)
class SomethingClockProvider : ClockProviderPlugin {
    private lateinit var hostCtx: Context
    private lateinit var pluginCtx: Context
    private lateinit var messageBuffers: ClockMessageBuffers

    override fun onCreate(hostCtx: Context, pluginCtx: Context) {
        this.hostCtx = hostCtx
        this.pluginCtx = pluginCtx
    }

    override fun initialize(buffers: ClockMessageBuffers?) {
        messageBuffers = buffers ?: ClockMessageBuffers(LogcatOnlyMessageBuffer(LogLevel.DEBUG))
    }

    override fun getClocks(): List<ClockMetadata> =
        SomethingClockFace.entries.map { ClockMetadata(it.clockId) }

    override fun createClock(ctx: Context, settings: ClockSettings): ClockController {
        val face = faceFor(settings)
        return SomethingClockController(
            ctx,
            pluginCtx,
            settings,
            messageBuffers,
            TimeKeeperImpl(),
            face,
        )
    }

    override fun getClockPickerConfig(settings: ClockSettings): ClockPickerConfig {
        val face = faceFor(settings)
        return ClockPickerConfig(
            face.clockId,
            pluginCtx.resources.getString(face.nameRes),
            pluginCtx.resources.getString(face.descriptionRes),
            pluginCtx.resources.getDrawable(face.thumbnailRes, null),
        )
    }

    private fun faceFor(settings: ClockSettings): SomethingClockFace =
        SomethingClockFace.entries.firstOrNull { it.clockId == settings.clockId }
            ?: throw IllegalArgumentException("${settings.clockId} isn't a SomethingOS clock")
}
