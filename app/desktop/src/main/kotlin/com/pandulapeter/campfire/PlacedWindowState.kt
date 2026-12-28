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
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.WindowPlacement
import androidx.compose.ui.window.WindowPosition
import androidx.compose.ui.window.WindowState
import com.pandulapeter.campfire.presentation.ui.theme.interfaceScale
import java.awt.Dimension
import java.awt.GraphicsConfiguration
import java.awt.GraphicsEnvironment
import java.awt.Toolkit
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * The window's state, opening it where [places] remembers it ([windowOpeningOf]) and writing there where it comes to rest;
 * with no [places], it opens as on a first launch and nothing is kept.
 *
 * @param isScreenFilled Whether the window fills the screen by a way [WindowState] knows nothing of ([X11WindowFullscreen]),
 *   from a snapshot state.
 */
@Composable
internal fun rememberPlacedWindowState(places: WindowPlaceStore?, isScreenFilled: () -> Boolean): WindowState {
    val opened = remember { places?.read() }
    val state = remember {
        val opening = windowOpeningOf(
            place = opened,
            screens = screenAreas(),
            initialWidth = INITIAL_WINDOW_SIZE.width.value.roundToInt(),
            initialHeight = INITIAL_WINDOW_SIZE.height.value.roundToInt(),
            minimumWidth = MINIMUM_WINDOW_WIDTH,
            minimumHeight = MINIMUM_WINDOW_HEIGHT,
        )
        if (opened != null) println("Window opened where it was left: $opening")
        // Maximized from the start, Compose gives the window its own bounds before it is shown, to go back to.
        WindowState(
            placement = if (opening.isMaximized) WindowPlacement.Maximized else WindowPlacement.Floating,
            position = if (opening.x == null || opening.y == null) WindowPosition.PlatformDefault else WindowPosition(opening.x.dp, opening.y.dp),
            size = DpSize(opening.width.dp, opening.height.dp),
        )
    }
    if (places != null) {
        LaunchedEffect(state) {
            var last = opened
            snapshotFlow { state.read(isScreenFilled = isScreenFilled()) }.collectLatest { window ->
                // A drag reports every step of it, and maximizing the bounds and the placement apart, the bounds of an
                // animation among them.
                delay(SETTLE_DELAY)
                if (window.bounds == null) return@collectLatest
                val place = windowPlaceAfter(
                    last = last,
                    bounds = window.bounds,
                    screens = screenAreas(),
                    isMaximized = window.placement == WindowPlacement.Maximized,
                    isFullscreen = window.placement == WindowPlacement.Fullscreen,
                    isMinimized = window.isMinimized,
                ) ?: return@collectLatest
                last = place
                withContext(Dispatchers.IO) { places.write(place) }
            }
        }
    }
    return state
}

/**
 * A window smaller than its minimum is grown to it, past the edge of the screen if need be, so on a display with less
 * room than it asks for, the minimum is brought down to the area the task bar or the dock leaves free.
 */
internal fun ComposeWindow.setMinimumSizeWithinScreen() {
    val available = graphicsConfiguration.availableArea()
    minimumSize = Dimension(minOf(MINIMUM_WINDOW_WIDTH, available.width), minOf(MINIMUM_WINDOW_HEIGHT, available.height))
}

/** What [WindowState] says at one moment; no [bounds] until the platform has picked a place. */
private data class WindowReading(val bounds: WindowBounds?, val placement: WindowPlacement, val isMinimized: Boolean)

private fun WindowState.read(isScreenFilled: Boolean) = WindowReading(
    bounds = position.takeIf { it.isSpecified }?.let {
        WindowBounds(
            x = it.x.value.roundToInt(),
            y = it.y.value.roundToInt(),
            width = size.width.value.roundToInt(),
            height = size.height.value.roundToInt(),
        )
    },
    placement = if (isScreenFilled) WindowPlacement.Fullscreen else placement,
    isMinimized = isMinimized,
)

/** The area each screen leaves free, the main one first. */
private fun screenAreas(): List<WindowBounds> {
    val environment = GraphicsEnvironment.getLocalGraphicsEnvironment()
    val main = environment.defaultScreenDevice
    return (listOf(main) + environment.screenDevices.filter { it != main }).map { it.defaultConfiguration.availableArea() }
}

private fun GraphicsConfiguration.availableArea(): WindowBounds {
    val insets = Toolkit.getDefaultToolkit().getScreenInsets(this)
    return bounds.let { WindowBounds(it.x + insets.left, it.y + insets.top, it.width - insets.left - insets.right, it.height - insets.top - insets.bottom) }
}

/**
 * The initial size is in AWT's units, which are the scaled ones the platform's dp map to, so it looks the same at any
 * display scaling, and it gives the lists room without covering a laptop's screen. The minimum is in the app's own dp
 * instead - the smallest window its layouts are made for - and the app draws a dp smaller than the platform does
 * (`interfaceScale`), so the window it takes is smaller by the same amount.
 */
private val INITIAL_WINDOW_SIZE = DpSize(800.dp, 600.dp)
private val MINIMUM_CONTENT_SIZE = DpSize(480.dp, 480.dp)
private val MINIMUM_WINDOW_WIDTH = (MINIMUM_CONTENT_SIZE.width * interfaceScale).value.toInt()
private val MINIMUM_WINDOW_HEIGHT = (MINIMUM_CONTENT_SIZE.height * interfaceScale).value.toInt()

/** How long the window has to keep still before its place is written. */
private val SETTLE_DELAY = 300.milliseconds
