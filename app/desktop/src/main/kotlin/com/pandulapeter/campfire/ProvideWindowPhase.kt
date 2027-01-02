/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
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
import kotlin.time.Duration.Companion.milliseconds

/**
 * Tells the [content] of the [window]'s changes of size that its full screen brings ([LocalWindowPhase]), one [songFullscreen]
 * is about to ask for from the frame its mode changes in.
 */
@Composable
internal fun ProvideWindowPhase(window: ComposeWindow, songFullscreen: SongFullscreenWindow, content: @Composable () -> Unit) =
    ProvideWindowPhase(phase = rememberWindowPhase(window, songFullscreen), content = content)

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
 * of it. Elsewhere all there is to hear is that the screen has been filled or given back, which is a landing alone.
 *
 * None of it is heard before the system has got to it, a few frames after the mode changed, by when the song would be well on its
 * way to a place in the window as it was: so a change [songFullscreen] is about to ask for counts as one begun.
 */
@Composable
private fun rememberWindowPhase(window: ComposeWindow, songFullscreen: SongFullscreenWindow): State<WindowPhase> {
    val state = remember(window) { mutableStateOf(WindowPhase.AT_REST) }
    var phase by state
    var isAnnounced by remember(window) { mutableStateOf(false) }
    // Written before anything of this composition reads it, so that the mode's own first frame knows.
    remember(window, songFullscreen.isWanted) {
        if (phase != WindowPhase.ANIMATING && songFullscreen.isAboutToChange()) {
            isAnnounced = false
            phase = WindowPhase.ANIMATING
        }
    }
    DisposableEffect(window) {
        val stopListening = if (isMacOs) {
            window.listenForMacResize(
                onAnnounced = {
                    isAnnounced = true
                    phase = WindowPhase.ANIMATING
                },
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
    LaunchedEffect(phase, isAnnounced) {
        when (phase) {
            WindowPhase.AT_REST -> return@LaunchedEffect
            // Nothing is told of an animation macOS gives up, nor of a request the system drops, which would leave the song
            // waiting for its new layout.
            WindowPhase.ANIMATING -> delay(if (isAnnounced) MAX_ANIMATION else MAX_ANNOUNCEMENT)
            // The frame that lays the content out at its new size, and the next for what that layout hands up.
            WindowPhase.LANDING -> repeat(2) { withFrameNanos { } }
        }
        phase = WindowPhase.AT_REST
    }
    return state
}

/** Well past the second or so the animation takes. */
private val MAX_ANIMATION = 3.seconds

/** Well past what the system takes to begin what it is asked for, or off macOS to be done with it. */
private val MAX_ANNOUNCEMENT = 700.milliseconds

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
