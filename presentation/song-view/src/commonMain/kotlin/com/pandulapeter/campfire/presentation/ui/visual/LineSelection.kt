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

import androidx.compose.foundation.focusable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState

/**
 * A line of the Visual pane selected with no caret (a chord row holding marks, whose words are never typed into), for
 * the modifier this returns to be set on it: it takes the focus as the selection starts ([editing]'s session), so the
 * editor hears its keys, and the selection ends as a line's typing does ([rememberLyricLineField]), at a press anywhere
 * outside the line and its actions ([row]), at Escape, and as the focus goes elsewhere. It is kept in view as a line
 * typed into is ([rememberKeptAboveKeyboard]). The keys of its actions do what the actions do at the place pressed
 * ([edits]), and Up or Down selects the line above or below where there is one.
 */
@Composable
internal fun rememberLineSelection(
    editing: PartLineEditing,
    row: TypedLineRow,
    edits: TypedLineEdits,
): Modifier {
    val session = editing.session
    val focusRequester = remember { FocusRequester() }
    val endTyping = rememberTypingEnd()
    val overlayState = LocalOverlayState.current
    val placed = remember { PlacedLine() }
    val currentEdits by rememberUpdatedState(edits)
    val currentOverlayState by rememberUpdatedState(overlayState)
    val keptInView = rememberKeptAboveKeyboard(typed = { "" }, below = row::bottomInWindow)
    LaunchedEffect(session) { focusRequester.requestFocus() }
    DisposableEffect(overlayState, session) {
        overlayState.onValueTypingStarted(
            bounds = {
                val line = placed.coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
                row.boundsInRoot()?.let { Rect(minOf(line.left, it.left), minOf(line.top, it.top), maxOf(line.right, it.right), maxOf(line.bottom, it.bottom)) } ?: line
            },
            isHandedOn = true,
            onEnd = endTyping,
        )
        onDispose { overlayState.onValueTypingEnded() }
    }
    return remember(session, keptInView) {
        var hasBeenFocused = false
        val leavingKeys = LineLeavingKeys(isMenuOpen = { currentOverlayState.isAnyMenuOpen }, onLineLeft = { currentEdits.onArrow(it, 0) }, onEnded = endTyping)
        Modifier
            .then(keptInView)
            .onGloballyPositioned { placed.coordinates = it }
            .focusRequester(focusRequester)
            .onFocusChanged { if (it.isFocused) hasBeenFocused = true else if (hasBeenFocused) editing.end(session) }
            .onPreviewKeyEvent { keyEvent ->
                val shortcut = LINE_SHORTCUTS.firstOrNull { it.matches(keyEvent) }
                when {
                    shortcut != null -> if (keyEvent.type == KeyEventType.KeyDown) currentEdits.onShortcut(shortcut, TextRange(editing.caret))
                    isPlainArrow(keyEvent) -> return@onPreviewKeyEvent keyEvent.type == KeyEventType.KeyDown && currentEdits.onArrow(keyEvent.key == Key.DirectionUp, editing.caret)
                    else -> return@onPreviewKeyEvent leavingKeys.isTaken(keyEvent)
                }
                true
            }
            .focusable()
    }
}

/** Where the selected line was last placed, read only by the press outside it, so a move recomposes nothing. */
private class PlacedLine {
    var coordinates: LayoutCoordinates? = null
}
