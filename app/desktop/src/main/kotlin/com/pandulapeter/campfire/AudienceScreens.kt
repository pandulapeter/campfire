/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.pandulapeter.campfire.presentation.ui.audience.AudienceController
import com.pandulapeter.campfire.presentation.ui.audience.AudienceScreenListing
import com.pandulapeter.campfire.presentation.ui.audience.AudienceTarget
import java.awt.GraphicsDevice
import java.awt.GraphicsEnvironment
import java.awt.Window
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Tells [controller] which screens there are beside the one [appWindow] is on. AWT says nothing of a screen plugged in or
 * out, so they are looked at every second, but only while it matters: with the picker open, or a song on one of them.
 */
@Composable
internal fun AudienceScreensEffect(controller: AudienceController, appWindow: Window) {
    val isPickerOpen by controller.isPickerOpen.collectAsState()
    val target by controller.target.collectAsState()
    LaunchedEffect(controller, appWindow, isPickerOpen, target) {
        do {
            // Asked at once rather than as composed: a window filling the app's own screen meanwhile is on one offered to it alone.
            controller.onTargetsChanged(
                targets = audienceTargets(appWindow = appWindow, target = controller.target.value),
                screenListing = if (isWayland) AudienceScreenListing.UNSUPPORTED_BY_SYSTEM else AudienceScreenListing.LISTED,
            )
            delay(1.seconds)
        } while (isPickerOpen || target != null)
    }
}

/**
 * The screens to offer and a new window, which is all there is on Wayland, where a window is not told its screen nor can
 * choose one. The app's own is left out, unless the song is on it already: the app dragged there covers nothing of its
 * own doing.
 */
private fun audienceTargets(appWindow: Window, target: AudienceTarget?): List<AudienceTarget> {
    if (isWayland) return listOf(AudienceTarget.NewWindow)
    val ownDevice = appWindow.graphicsConfiguration?.device?.iDstring
    val screens = GraphicsEnvironment.getLocalGraphicsEnvironment().screenDevices
        .filter { it.iDstring != ownDevice || it.iDstring == (target as? AudienceTarget.Screen)?.id }
        .map { it.toAudienceTarget() }
    return screens + AudienceTarget.NewWindow
}

internal fun GraphicsDevice.toAudienceTarget(): AudienceTarget.Screen {
    val configuration = defaultConfiguration
    val scale = configuration.defaultTransform
    return AudienceTarget.Screen(
        id = iDstring,
        // What AWT calls a screen ("\\.\DISPLAY2") is no name anybody knows it by.
        name = "",
        size = (configuration.bounds.width * scale.scaleX).roundToInt() to (configuration.bounds.height * scale.scaleY).roundToInt(),
    )
}

internal val isWayland = isLinux && !System.getenv("WAYLAND_DISPLAY").isNullOrEmpty()
