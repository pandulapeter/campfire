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

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.FocusState
import androidx.compose.ui.focus.focusProperties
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.ic_delete
import com.pandulapeter.campfire.presentation.resources.song_file_remove
import com.pandulapeter.campfire.presentation.ui.chart.SectionAction
import com.pandulapeter.campfire.presentation.ui.chordProField.ChordProLinesField
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberFieldProblems
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState

/**
 * An item of the Visual pane typed as written while [editing] names it (`VisualLineEditing.source`, its first line
 * [line]): its lines ([written], the draft's, followed) in the editor's field over them alone ([ChordProLinesField]),
 * highlighted, its problems in the error colour as the Text pane draws them, the tabs read for [drawing]'s reader. It
 * opens focused with the keyboard up, kept above the keyboard, and its typing ends as a line's does
 * ([rememberLyricLineField]): a press outside it, Escape, the touch keyboard put away, the focus going to the editor's own
 * target. What is typed goes to [onEdited] as the stretch that changed, a run of typing one undo step. Under the field
 * the item's Move up and Move down ([onMoved], walking it past the line or item beside it, across parts, typing going on
 * in it) and Remove ([onRemoved], typing ending), which take no focus and count as the field for a press.
 */
@Composable
internal fun VisualSourceField(
    modifier: Modifier = Modifier,
    line: Int,
    written: String,
    isRightToLeft: Boolean,
    drawing: VisualContentDrawing?,
    editing: PartLineEditing,
    onEdited: (line: Int, previous: String, edit: TypedEdit, run: TypingRun) -> Unit,
    onMoved: (isUp: Boolean) -> Unit,
    onRemoved: () -> Unit,
) {
    val session = remember { editing.session }
    val state = remember { VisualSourceFieldState(written, caret = startCaretOf(written)) }
    val focusRequester = remember { FocusRequester() }
    val endTyping = rememberTypingEnd()
    val keyboard = LocalSoftwareKeyboardController.current
    val overlayState = LocalOverlayState.current
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var hasBeenFocused by remember { mutableStateOf(false) }
    val currentOnEdited by rememberUpdatedState(onEdited)
    val currentLine by rememberUpdatedState(line)
    LaunchedEffect(written) { state.follow(written) }
    LaunchedEffect(state) {
        focusRequester.requestFocus()
        keyboard?.show()
    }
    LaunchedEffect(state) {
        var isEdited = false
        snapshotFlow { state.text.text.toString() to state.text.selection.end }.collect { (now, caret) ->
            state.typedNow(now, caret) { previous, edit, run ->
                if (!isEdited) {
                    isEdited = true
                    println("Visual item edited as written")
                }
                editing.sourceTyped(state.lineCount)
                currentOnEdited(currentLine, previous, edit, run)
                // The item is gone with its last letter, and the item after it now starts on the same line: typing on would
                // go into that one's first line.
                if (now.isEmpty()) endTyping()
            }
        }
    }
    DisposableEffect(overlayState, state) {
        overlayState.onValueTypingStarted(bounds = { coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero }, isHandedOn = true, onEnd = endTyping)
        onDispose { overlayState.onValueTypingEnded() }
    }
    val ime = WindowInsets.ime
    val density = LocalDensity.current
    val isImeVisible by remember(ime, density) { derivedStateOf { ime.getBottom(density) > 0 } }
    var hasImeBeenVisible by remember { mutableStateOf(false) }
    LaunchedEffect(isImeVisible) {
        if (isImeVisible) hasImeBeenVisible = true else if (hasImeBeenVisible) endTyping()
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .then(rememberKeptAboveKeyboard(typed = { state.text.text }, isBelowShown = false, below = { null }))
            .onGloballyPositioned { coordinates = it },
    ) {
        SourceField(modifier = modifier, state = state, focusRequester = focusRequester, isRightToLeft = isRightToLeft, drawing = drawing) {
            if (it.isFocused) hasBeenFocused = true else if (hasBeenFocused) editing.end(session)
        }
        ItemActions(
            onMoved = onMoved,
            onRemoved = {
                endTyping()
                onRemoved()
            },
        )
    }
}

/** The field over the item's lines, ending typing at Escape and telling [onFocusChanged] of its focus. */
@Composable
private fun SourceField(
    modifier: Modifier,
    state: VisualSourceFieldState,
    focusRequester: FocusRequester,
    isRightToLeft: Boolean,
    drawing: VisualContentDrawing?,
    onFocusChanged: (FocusState) -> Unit,
) {
    val endTyping = rememberTypingEnd()
    ChordProLinesField(
        modifier = modifier.fillMaxWidth(),
        fieldModifier = Modifier
            .focusRequester(focusRequester)
            .onFocusChanged(onFocusChanged)
            // On its release, and the press swallowed too: Compose turns an Escape nobody consumed into a back, which would
            // leave the editor rather than the item.
            .onPreviewKeyEvent { keyEvent ->
                if (keyEvent.key != Key.Escape) return@onPreviewKeyEvent false
                if (keyEvent.type == KeyEventType.KeyUp) endTyping()
                true
            },
        textFieldState = state.text,
        text = state.typed,
        isRightToLeft = isRightToLeft,
        problems = rememberFieldProblems(state.typed, drawing?.tabs?.player),
    )
}

/** The item's Move up, Move down, and Remove, on one line under its field. */
@Composable
private fun ItemActions(onMoved: (isUp: Boolean) -> Unit, onRemoved: () -> Unit) = Row(
    modifier = Modifier.padding(vertical = 4.dp),
    horizontalArrangement = Arrangement.spacedBy(8.dp),
    verticalAlignment = Alignment.CenterVertically,
) {
    // None takes the focus, which would end the typing they go on with.
    val unfocused = Modifier.focusProperties { canFocus = false }
    LineMoveButton(modifier = unfocused, isUp = true, isEnabled = true, shortcut = null, onClick = { onMoved(true) })
    LineMoveButton(modifier = unfocused, isUp = false, isEnabled = true, shortcut = null, onClick = { onMoved(false) })
    SectionAction(modifier = unfocused, icon = Res.drawable.ic_delete, label = Res.string.song_file_remove, onClick = onRemoved)
}

/**
 * Where the caret starts in an item's lines [written]: at the start of its second line where it has more than two (the
 * first is its start line, `{start_of_tab}`, which is seldom what is changed), else at the end of its first.
 */
internal fun startCaretOf(written: String): Int {
    val firstEnd = written.indexOf('\n').takeIf { it >= 0 } ?: return written.length
    return if (written.count { it == '\n' } >= 2) firstEnd + 1 else firstEnd
}
