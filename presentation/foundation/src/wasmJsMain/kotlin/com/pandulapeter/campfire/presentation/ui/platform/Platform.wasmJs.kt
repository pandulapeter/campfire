/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
@file:OptIn(ExperimentalWasmJsInterop::class)

package com.pandulapeter.campfire.presentation.ui.platform

import androidx.compose.ui.dom.domEventOrNull
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEvent
import androidx.compose.ui.input.pointer.PointerInputChange
import androidx.compose.ui.input.pointer.PointerType
import androidx.compose.ui.unit.dp
import kotlin.js.ExperimentalWasmJsInterop
import org.w3c.dom.events.WheelEvent
import org.w3c.dom.pointerevents.PointerEvent as DomPointerEvent

// The page can be open on a phone just as well as on a computer, so the input method decides: with a touchscreen the
// touch treatment is used (a long press and a bottom sheet), without one the desktop treatment is.
actual val isDesktopPlatform = !hasTouchScreen()

// The page's own loading screen is over the app until the launch screen has gone, whatever the input.
actual val isLaunchScreenWholeStartup = false

actual val isStartupScreenHeldUntilAppReady = true

actual val isImportBoundToPage = true

// The Origin Private File System is not reachable from outside the page.
actual val isBackGestureFollowedMidTransition = false

actual val isLibraryEditableOutsideApp = false

// The page runs on every operating system and knows none of them well enough to pick a store, and it is served by
// the project itself, with no store's rules to follow.
actual val appIconSurface: AppIconSurface? = AppIconSurface.BROWSER_TAB

actual val platformStore: Distribution? = null

actual fun PointerEvent.wheelNotches(): Offset {
    val delta = changes.fold(Offset.Zero) { total, change -> total + change.scrollDelta }
    return when ((domEventOrNull as? WheelEvent)?.deltaMode) {
        WheelEvent.DOM_DELTA_LINE -> delta / LINES_PER_WHEEL_NOTCH
        WheelEvent.DOM_DELTA_PAGE -> delta
        else -> delta / PIXELS_PER_WHEEL_NOTCH
    }
}

actual fun PointerEvent.pressedWith(change: PointerInputChange): PointerType {
    val pen = (domEventOrNull as? DomPointerEvent)?.takeIf { it.pointerType == "pen" && it.pointerId.toLong() == change.id.value }
    return when {
        pen == null -> change.type
        pen.buttons.toInt() and PEN_ERASER_BUTTON != 0 -> PointerType.Eraser
        else -> PointerType.Stylus
    }
}

actual val wheelNotchDistance = PIXELS_PER_WHEEL_NOTCH.dp

/**
 * True if the browser reports any touchscreen. `maxTouchPoints` covers every current browser, `ontouchstart` is the
 * fallback for older ones.
 */
private fun hasTouchScreen(): Boolean = js("navigator.maxTouchPoints > 0 || 'ontouchstart' in window")

private const val PIXELS_PER_WHEEL_NOTCH = 100f // What Chrome, Edge and Safari report for one notch at 100 % zoom.
private const val LINES_PER_WHEEL_NOTCH = 3f // What Firefox reports for one notch in line mode.

private const val PEN_ERASER_BUTTON = 32 // Among a pointer event's buttons, for a pen turned over.

actual val appBuild = AppBuild.WEB

/** The development build's page says so (`app/web/webpack.config.d/development-build.js`); a production one never does. */
actual val isDebugBuild by lazy { isDevelopmentBuild() }

private fun isDevelopmentBuild(): Boolean = js("window.campfireDevelopmentBuild === true")
