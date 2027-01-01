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

import androidx.compose.foundation.text.contextmenu.modifier.filterTextContextMenuComponents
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEvent
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.isAltPressed
import androidx.compose.ui.input.key.isCtrlPressed
import androidx.compose.ui.input.key.isMetaPressed
import androidx.compose.ui.input.key.isShiftPressed
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.chart.typedChordOf
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.songView.LyricLineField

/**
 * The field a line of the Visual pane is typed into while [editing] names it ([state], the draft's line [written]
 * followed, its chords drawn in [notation]): focused with the keyboard up as it opens, the caret where the line was
 * selected, and kept above the keyboard ([rememberKeptAboveKeyboard]). Typing ends as the field loses the focus: at a
 * press anywhere outside the line (`OverlayState`'s value typing, which also keeps the page's own keys from the letters
 * typed), at Escape, and as a touch keyboard is put away ([EndTypingWithKeyboard]), since a field left focused with
 * nothing to type with would keep its caret. The focus goes to the editor's own target ([rememberTypingEnd]), so its
 * keys are heard again. What is typed goes to [typing]. The line's actions under it ([row], null while none stand
 * there) count as the line for both the press and the keyboard; their keys ([shortcuts], for a written line [LINE_SHORTCUTS]: Chord, Move up and down,
 * a new section from here, Bold, Italic, and Underline) go to [onShortcut], press and release both taken, so that the
 * field never also selects by them. Up or Down is offered to [onArrow] first, which takes it where the caret stands on
 * the field's first or last row and typing goes on in the line above or below. Escape and Tab ([onTab]) leave the line
 * as [LineLeavingKeys] says.
 */
@Composable
internal fun rememberLyricLineField(
    state: VisualLineFieldState,
    written: ChordProLine.Lyrics,
    notation: ChordNotation,
    imageSizes: Map<String, SongImageSize>,
    editing: PartLineEditing,
    typing: LineTyping,
    row: TypedLineRow? = null,
    shortcuts: List<KeyShortcut> = LINE_SHORTCUTS,
    onShortcut: ((KeyShortcut) -> Unit)? = null,
    onArrow: ((isUp: Boolean) -> Boolean)? = null,
    onTab: ((isUp: Boolean) -> Boolean)? = null,
): LyricLineField {
    val session = remember(state) { editing.session }
    val focusRequester = remember { FocusRequester() }
    val endTyping = rememberTypingEnd()
    val keyboard = LocalSoftwareKeyboardController.current
    val overlayState = LocalOverlayState.current
    var coordinates by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val currentRow by rememberUpdatedState(row)
    val currentTyping by rememberUpdatedState(typing)
    val currentNotation by rememberUpdatedState(notation)
    val currentImageSizes by rememberUpdatedState(imageSizes)
    val chordOf = remember { { name: String -> typedChordOf(name, currentNotation) } }
    LaunchedEffect(state, written) { state.follow(written) }
    val press = LocalSongPress.current
    // What is typed ahead stays in a field typing has left, as the keyboard wrote it. No letter moves under a pointer.
    LaunchedEffect(state) {
        snapshotFlow { listOf(state.text.text, state.text.selection, state.text.composition, press.isDown) }.collect {
            if (editing.session == session) {
                state.settle()
                if (!press.isDown) state.pairLeft(currentTyping, chordOf)
            }
        }
    }
    LaunchedEffect(state) {
        focusRequester.requestFocus()
        keyboard?.show()
        // Each line break by itself, as two lines at once are a paste, which ends the typing. What follows an Enter is the
        // next line's.
        var ahead = editing.takeTypedAhead().replace("\r\n", "\n").replace('\r', '\n')
        while (ahead.isNotEmpty()) {
            val isLeft = editing.session != session
            val words = if (isLeft) ahead else ahead.substringBefore('\n').ifEmpty { "\n" }
            ahead = ahead.removePrefix(words)
            state.text.edit {
                replace(selection.min, selection.max, words)
                if (isLeft) state.typedAhead(this, editing::typedAhead) else state.change(this, currentTyping, chordOf)
            }
        }
    }
    WriteBeforeLeaving(editing, session) { state.pairLeft(currentTyping, chordOf, isEnding = true) }
    DisposableEffect(overlayState, state) {
        overlayState.onValueTypingStarted(
            bounds = {
                val field = coordinates?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
                currentRow?.boundsInRoot()?.let { Rect(minOf(field.left, it.left), minOf(field.top, it.top), maxOf(field.right, it.right), maxOf(field.bottom, it.bottom)) } ?: field
            },
            isHandedOn = true,
            onEnd = endTyping,
        )
        onDispose { overlayState.onValueTypingEnded() }
    }
    EndTypingWithKeyboard(field = state, onEnd = endTyping)
    val currentShortcuts by rememberUpdatedState(shortcuts)
    val currentOnShortcut by rememberUpdatedState(onShortcut)
    val currentOnArrow by rememberUpdatedState(onArrow)
    val currentOnTab by rememberUpdatedState(onTab)
    val currentOverlayState by rememberUpdatedState(overlayState)
    val keptAboveKeyboard = rememberKeptAboveKeyboard(typed = { state.text.text }, below = { currentRow?.bottomInWindow() })
    val leavingKeys = remember(state) {
        LineLeavingKeys(isMenuOpen = { currentOverlayState.isAnyMenuOpen }, onLineLeft = { currentOnTab?.invoke(it) == true }, onEnded = endTyping)
    }
    val modifier = remember(state) {
        Modifier
            .then(keptAboveKeyboard)
            // Android's text toolbar is a window over every popup of the app, so it is emptied while a menu is open, the ones
            // of the line's row acting on the very selection it stands over. The other platforms' is [CoveredTextToolbar]'s.
            .filterTextContextMenuComponents { !currentOverlayState.isAnyMenuOpen }
            .onGloballyPositioned { coordinates = it }
            .focusRequester(focusRequester)
            .onFocusChanged {
                // Typing gone on in another line already has moved what the brackets left would be written to.
                if (!it.isFocused && state.hasBeenFocused && editing.session == session) state.pairLeft(currentTyping, chordOf, isEnding = true)
                if (it.isFocused) state.hasBeenFocused = true else if (state.hasBeenFocused) editing.end(session)
            }
            .onPreviewKeyEvent { keyEvent ->
                val shortcut = currentShortcuts.firstOrNull { it.matches(keyEvent) }
                val onLineShortcut = currentOnShortcut
                if (shortcut != null && onLineShortcut != null) {
                    // The key-up is taken too, as the editor's other shortcuts take it.
                    if (keyEvent.type == KeyEventType.KeyDown) onLineShortcut(shortcut)
                    return@onPreviewKeyEvent true
                }
                if (keyEvent.type == KeyEventType.KeyDown && isPlainArrow(keyEvent) && currentOnArrow?.invoke(keyEvent.key == Key.DirectionUp) == true) {
                    return@onPreviewKeyEvent true
                }
                // A field with no words draws nothing, the character before them left out, so the field finds nothing to
                // take for a Backspace key: one from a hardware keyboard, or from a touch keyboard, which sends the key
                // rather than a change where it sees no text.
                if (keyEvent.key == Key.Backspace && state.isEmptyAtStart) {
                    if (keyEvent.type == KeyEventType.KeyDown) currentTyping.joined()
                    return@onPreviewKeyEvent true
                }
                leavingKeys.isTaken(keyEvent)
            }
    }
    return remember(state) {
        val line by derivedStateOf { shownIn(state.lyrics, currentNotation, currentImageSizes) }
        LyricLineField(
            state = state.text,
            wordsStart = VisualLineFieldState.WORDS_START,
            line = { line },
            inputTransformation = { if (editing.session == session) state.change(this, currentTyping, chordOf) else state.typedAhead(this, editing::typedAhead) },
            modifier = modifier,
        )
    }
}

/** Has [write] write what the field of [session] still has to before typing goes on in another line ([VisualLineEditing.onLeaving]). */
@Composable
private fun WriteBeforeLeaving(editing: PartLineEditing, session: Int, write: () -> Unit) {
    val currentWrite by rememberUpdatedState(write)
    DisposableEffect(editing, session) {
        editing.onLeaving { if (editing.session == session) currentWrite() }
        // The next line's field may have set its own by now.
        onDispose { if (editing.session == session) editing.onLeaving(null) }
    }
}

/** The keys of the actions under a line typed into ([TypedLineActions]). */
internal val LINE_SHORTCUTS = listOf(
    KeyShortcut.ADD_CHORD,
    KeyShortcut.MOVE_LINE_UP,
    KeyShortcut.MOVE_LINE_DOWN,
    KeyShortcut.NEW_SECTION_HERE,
    KeyShortcut.INSERT_IMAGE,
    KeyShortcut.BOLD,
    KeyShortcut.ITALIC,
    KeyShortcut.UNDERLINE,
)

/** The key of the one action under a line not yet written ([PendingLineActions]). */
internal val PENDING_LINE_SHORTCUTS = listOf(KeyShortcut.ADD_CHORD)

/** Up or Down with no modifier held, which moves the caret rather than selecting or scrolling. */
internal fun isPlainArrow(keyEvent: KeyEvent) = (keyEvent.key == Key.DirectionUp || keyEvent.key == Key.DirectionDown) &&
    !keyEvent.isShiftPressed && !keyEvent.isCtrlPressed && !keyEvent.isAltPressed && !keyEvent.isMetaPressed
