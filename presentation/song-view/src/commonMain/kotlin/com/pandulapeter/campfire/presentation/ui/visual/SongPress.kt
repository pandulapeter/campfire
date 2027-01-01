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

import androidx.compose.foundation.layout.heightIn
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDownIgnoreConsumed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity

/**
 * The press going on on the Visual pane's song, heard by [modifier] on it, which consumes nothing. A press outside what
 * is typed into ends its typing as it goes down, and what stood there for the typing alone goes with it (the actions
 * under a line, the field of an item typed as written, a line not yet written): what is pressed below would move from
 * under the pointer before its release, which then clicks nothing. So the row typed into keeps its height
 * ([heldWhilePressed]) until the press is over, a cancelled one arriving as one let go of, or until anything is typed into
 * again ([isTyping]): a finger resting on the page while the other hand types holds nothing.
 */
@Stable
internal class SongPress(private val isTyping: () -> Boolean) {

    /** The row typed into now. Read only as a pointer goes down, so no state. */
    private var typed: Pair<Any, PlacedRow>? = null

    /** The row that was typed into as a pointer last went down, and its height then; null while nothing is pressed. */
    private var pressed by mutableStateOf<HeldPlace?>(null)

    /** Whether a pointer that went down while a line was typed into still is. */
    val isDown get() = pressed != null

    /** The row whose height is held, never one while anything is typed into: the hold is room, and takes no field's place. */
    val held get() = pressed.takeUnless { isTyping() }

    val modifier = Modifier.pointerInput(this) {
        awaitPointerEventScope {
            while (true) {
                val isPress = awaitPointerEvent(PointerEventPass.Initial).changes.any { it.changedToDownIgnoreConsumed() }
                if (isPress) typed?.let { (place, row) -> pressed = HeldPlace(place, row.height) }
                if (awaitPointerEvent(PointerEventPass.Final).changes.none { it.pressed }) pressed = null
            }
        }
    }

    /** Names [row] at [place] as the one typed into while this is composed, which lets go of the one held before it. */
    @Composable
    fun Types(place: Any, row: PlacedRow) = DisposableEffect(place, row) {
        val now = place to row
        typed = now
        pressed = null
        onDispose { if (typed === now) typed = null }
    }
}

/** The [height] in pixels kept for the row at [place]: a line of the text by its index, or a [PendingLine]. */
internal data class HeldPlace(val place: Any, val height: Int)

internal val LocalSongPress = staticCompositionLocalOf { SongPress(isTyping = { false }) }

/**
 * Keeps the row at [place] ([HeldPlace.place], null for none) as high as it was while it was typed into ([isTyped]), for as
 * long as the press that ended its typing lasts.
 */
@Composable
internal fun Modifier.heldWhilePressed(place: Any?, isTyped: Boolean): Modifier {
    val press = LocalSongPress.current
    val row = remember { PlacedRow() }
    if (place == null) return this
    if (isTyped) {
        press.Types(place, row)
        return onGloballyPositioned { row.coordinates = it }
    }
    // Derived, so that a press recomposes no row but the one it holds.
    val height by remember(press, place) { derivedStateOf { press.held?.takeIf { it.place == place }?.height ?: 0 } }
    return if (height == 0) this else heightIn(min = with(LocalDensity.current) { height.toDp() })
}

/** Where a row was last placed. Read only as a pointer goes down, so no state. */
internal class PlacedRow {

    var coordinates: LayoutCoordinates? = null

    val height get() = coordinates?.takeIf { it.isAttached }?.size?.height ?: 0
}

/**
 * The line not yet written that the part at [block] shows: the one [editing] types into, the one a chord is being picked for
 * ([LocalPickedChordPlace]), or the one a press going on has just ended the typing of, whose room it keeps ([heldWhilePressed]).
 */
@Composable
internal fun rememberShownPending(block: Int, editing: PartLineEditing): PendingLine? {
    val press = LocalSongPress.current
    // Derived, as a row's height is.
    val held by remember(press, block) { derivedStateOf { (press.held?.place as? PendingLine)?.takeIf { it.block == block } } }
    return editing.pending ?: LocalPickedChordPlace.current?.place?.pending ?: held
}
