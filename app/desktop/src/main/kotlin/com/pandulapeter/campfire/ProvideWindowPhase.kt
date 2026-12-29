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
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.awt.ComposeWindow
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.unit.Constraints
import com.pandulapeter.campfire.presentation.ui.platform.LocalWindowPhase
import com.pandulapeter.campfire.presentation.ui.platform.WindowPhase
import java.awt.event.ComponentAdapter
import java.awt.event.ComponentEvent
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/** Tells the [content] of the [window]'s changes of size that its full screen brings ([LocalWindowPhase]). */
@Composable
internal fun ProvideWindowPhase(window: ComposeWindow, content: @Composable () -> Unit) =
    ProvideWindowPhase(phase = rememberWindowPhase(window), content = content)

/**
 * Gives the [content] a new size only once it is composed with the [phase] that came with it. A frame composes before it lays
 * out, but Compose lays out for a mouse event too, without composing: one between the window's resize and the next frame would
 * have the song set off for its place among the bars as they were. Until that frame the content keeps the size it is drawn at.
 */
@Composable
internal fun ProvideWindowPhase(phase: State<WindowPhase>, content: @Composable () -> Unit) {
    val composedPhase = phase.value
    val given = remember { GivenConstraints() }
    CompositionLocalProvider(LocalWindowPhase provides composedPhase) {
        Layout(content = content) { measurables, constraints ->
            val current = given.constraints?.takeIf { phase.value != composedPhase } ?: constraints
            given.constraints = current
            val placeables = measurables.map { it.measure(current) }
            layout(width = placeables.maxOfOrNull { it.width } ?: 0, height = placeables.maxOfOrNull { it.height } ?: 0) {
                placeables.forEach { it.place(0, 0) }
            }
        }
    }
}

/** What the content was last measured with. */
private class GivenConstraints(var constraints: Constraints? = null)

/**
 * The [WindowPhase] of the [window]: macOS tells that its animation begins, and resizes the window once, right after, for all
 * of it. An X11 window manager tells only that it has filled the screen or given it back, which is a landing alone.
 */
@Composable
private fun rememberWindowPhase(window: ComposeWindow): State<WindowPhase> {
    val state = remember(window) { mutableStateOf(WindowPhase.AT_REST) }
    var phase by state
    DisposableEffect(window) {
        val stopListening = if (isMacOs) {
            window.listenForMacResize(
                onAnnounced = { phase = WindowPhase.ANIMATING },
                onResized = { if (phase == WindowPhase.ANIMATING) phase = WindowPhase.LANDING },
            )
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
            // Nothing is told of an animation macOS gives up, which would leave the song waiting for its new layout.
            WindowPhase.ANIMATING -> delay(MAX_ANIMATION)
            // The frame that lays the content out at its new size, and the next for what that layout hands up.
            WindowPhase.LANDING -> repeat(2) { withFrameNanos { } }
        }
        phase = WindowPhase.AT_REST
    }
    return state
}

/** Well past the second or so the animation takes. */
private val MAX_ANIMATION = 3.seconds

/**
 * Tells of macOS's full screen being entered or left ([onAnnounced]), and of the window's resizes ([onResized]): its end counts
 * as one, for a window that had the size of the screen already.
 *
 * @return What stops it.
 */
private fun ComposeWindow.listenForMacResize(onAnnounced: () -> Unit, onResized: () -> Unit): () -> Unit {
    val resizeListener = object : ComponentAdapter() {
        override fun componentResized(event: ComponentEvent) = onResized()
    }
    addComponentListener(resizeListener)
    val stopListening = listenForMacFullScreen(onChanged = { onAnnounced() }, onSettled = { onResized() })
    return {
        removeComponentListener(resizeListener)
        stopListening?.invoke()
    }
}
