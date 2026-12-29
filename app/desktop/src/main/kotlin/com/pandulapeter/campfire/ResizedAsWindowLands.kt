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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.platform.WindowInfo
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.IntSize
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/**
 * Gives the [content] the size of the [window], a new one only once the system has done animating the window to it
 * ([WindowPhase]): what is rearranged before that is not seen moving, only found somewhere else as the animation ends.
 */
@Composable
internal fun ResizedAsWindowLands(window: ComposeWindow, content: @Composable () -> Unit) {
    val phase = rememberWindowPhase(window)
    val windowInfo = LocalWindowInfo.current
    val held = remember { HeldWindowSize(windowInfo) }
    if (phase != WindowPhase.ANIMATING) held.follow(windowInfo)
    CompositionLocalProvider(
        LocalWindowPhase provides phase,
        LocalWindowInfo provides if (phase == WindowPhase.ANIMATING) held.windowInfo else windowInfo,
    ) {
        Layout(content) { measurables, constraints ->
            val contentConstraints = if (phase == WindowPhase.ANIMATING) Constraints.fixed(held.size.width, held.size.height) else constraints
            val placeables = measurables.map { it.measure(contentConstraints) }
            layout(constraints.maxWidth, constraints.maxHeight) { placeables.forEach { it.place(0, 0) } }
        }
    }
}

/** The [size] the window last had while nothing animated it. Not state: it is written while composing, which then reads it. */
private class HeldWindowSize(windowInfo: WindowInfo) {

    var size: IntSize = windowInfo.containerSize
        private set
    private var dpSize: DpSize = windowInfo.containerDpSize

    /** What the window says of itself, but for its size. */
    val windowInfo: WindowInfo = object : WindowInfo by windowInfo {
        override val containerSize get() = size
        override val containerDpSize get() = dpSize
    }

    fun follow(windowInfo: WindowInfo) {
        size = windowInfo.containerSize
        dpSize = windowInfo.containerDpSize
    }
}

/**
 * The [WindowPhase] of the [window]: macOS tells when its animation begins and ends, and an X11 window manager only that it
 * has filled the screen or given it back, which is a landing alone.
 */
@Composable
private fun rememberWindowPhase(window: ComposeWindow): WindowPhase {
    var phase by remember(window) { mutableStateOf(WindowPhase.AT_REST) }
    DisposableEffect(window) {
        val stopListening = if (isMacOs) {
            window.listenForMacFullScreen(onChanged = { phase = WindowPhase.ANIMATING }, onSettled = { phase = WindowPhase.LANDING })
        } else {
            window.fullscreen()?.let { fullscreen ->
                var wasFilled = fullscreen.isFilled
                fullscreen.listen { isFilled ->
                    // It answers for every resize, a dragged edge's among them.
                    if (isFilled != wasFilled) phase = WindowPhase.LANDING
                    wasFilled = isFilled
                }
            }
        }
        onDispose { stopListening?.invoke() }
    }
    LaunchedEffect(phase) {
        when (phase) {
            WindowPhase.AT_REST -> return@LaunchedEffect
            // Nothing is told of an animation macOS gives up, which would leave the app at a size its window no longer has.
            WindowPhase.ANIMATING -> delay(MAX_ANIMATION)
            // The frame that lays the content out at its new size, and the next for what that layout hands up.
            WindowPhase.LANDING -> repeat(2) { withFrameNanos { } }
        }
        phase = WindowPhase.AT_REST
    }
    return phase
}

/** Well past the second or so the animation takes. */
private val MAX_ANIMATION = 3.seconds
