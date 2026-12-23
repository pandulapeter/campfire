/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Keeps the line typed into above the touch keyboard, for the modifier this returns to be set on its field: as the line
 * starts being typed into, whenever the keyboard's height changes, whenever the field's own does (its words wrapping
 * onto another row as they are typed, which pushes its actions down), and whenever its text ([typed]) does, for as long
 * after it as what the text brings in above the line (a first chord's offer of a backing) takes to push it down, a line
 * the keyboard would cover is brought into view with the keyboard's height added below it. The pane runs on under the
 * keyboard to the window's bottom edge, the room the keyboard takes being the editor's content padding under the song,
 * so a request reaching the window's bottom scrolls the line just above the keyboard; one that only brought the line
 * itself into view would leave it under the keyboard, the pane seeing it within its bounds. What stands under the line
 * and goes with it (its actions), whose bottom in the root [below] answers while it is placed, is kept above the
 * keyboard too, also as it appears under a line already typed into ([isBelowShown]: a pending line's first character
 * writes it, and its actions come with that).
 */
@Composable
internal fun rememberKeptAboveKeyboard(typed: () -> CharSequence, isBelowShown: Boolean, below: () -> Float?): Modifier {
    val requester = remember { BringIntoViewRequester() }
    val placed = remember { PlacedField() }
    // Some platforms hand out a new insets object on every composition: read through the latest.
    val ime by rememberUpdatedState(WindowInsets.ime)
    val density = LocalDensity.current
    val windowHeight = LocalWindowInfo.current.containerSize.height
    val margin = with(density) { KEYBOARD_MARGIN.toPx() }
    val currentBelow by rememberUpdatedState(below)
    val currentTyped by rememberUpdatedState(typed)
    LaunchedEffect(requester, windowHeight, isBelowShown) {
        suspend fun keepAbove(keyboard: Int) {
            // The room the keyboard's height makes under the song is laid out in the next frame, which the scroll would
            // otherwise be clamped short of.
            repeat(2) { withFrameNanos { } }
            val coordinates = placed.value?.takeIf { it.isAttached } ?: return
            val keyboardTop = windowHeight - keyboard
            val top = coordinates.positionInWindow().y
            val height = maxOf(coordinates.size.height.toFloat(), (currentBelow() ?: 0f) - coordinates.boundsInRoot().top)
            if (top + height + margin <= keyboardTop) return
            requester.bringIntoView(Rect(0f, 0f, coordinates.size.width.toFloat(), height + keyboard + margin))
        }
        snapshotFlow { Triple(ime.getBottom(density), placed.height, currentTyped().toString()) }.collectLatest { (keyboard, _, _) ->
            if (keyboard <= 0) return@collectLatest
            keepAbove(keyboard)
            withTimeoutOrNull(PUSHED_DOWN_WINDOW_MILLIS) { snapshotFlow { placed.top }.collectLatest { keepAbove(keyboard) } }
        }
    }
    return remember(requester) {
        Modifier.bringIntoViewRequester(requester).onGloballyPositioned {
            placed.value = it
            placed.height = it.size.height
            placed.top = it.positionInWindow().y
        }
    }
}

/**
 * Where the field was last placed, read only by the effect, so a move recomposes nothing. Its height and its top are
 * states the effect follows, which nothing in the composition reads.
 */
private class PlacedField {
    var value: LayoutCoordinates? = null
    var height by mutableIntStateOf(0)
    var top by mutableFloatStateOf(0f)
}

/** How long after a letter the line is followed down: a card or a chip coming in above it is at its full height by then. */
private const val PUSHED_DOWN_WINDOW_MILLIS = 600L

/** The room kept between the line typed into and the keyboard's top. */
private val KEYBOARD_MARGIN = 16.dp
