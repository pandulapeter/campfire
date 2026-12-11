/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor

import com.pandulapeter.campfire.presentation.ui.chordProField.rememberTypingRequest
import com.pandulapeter.campfire.presentation.ui.chordProField.TypingRequest
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import com.pandulapeter.campfire.presentation.ui.components.menu.LocalOverlayState
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes
import com.pandulapeter.campfire.presentation.ui.components.panes.isFieldShown
import kotlinx.coroutines.flow.onStart

/**
 * Where the editor's focus goes: the whole [editor], or its [field], and the [typingRequest] that brings the keyboard
 * up over the field. What scrolls the field's selection into view ([selectionReveals]) is the request's, and once, as the
 * field is first shown, the caret's of an editor opened on the line song details was reading ([EditorField.takeCaretReveal]):
 * shown, but not typed into, so that no keyboard comes up over a song opened to be looked at.
 */
internal class EditorFocus(
    val editor: FocusRequester,
    val field: FocusRequester,
    val typingRequest: TypingRequest,
    editorField: EditorField,
) {
    val selectionReveals = typingRequest.reveals.onStart { if (editorField.takeCaretReveal()) emit(Unit) }

    /**
     * Whether the field holds the focus, kept outside the snapshot system: it is only read at the moment the panes
     * change, and state read there would compose the whole screen again on every focus change of the field.
     */
    var hasFieldFocus = false

    /**
     * Whether the field shown next is to be typed into at its selection (the Visual pane's Edit on Text), read and
     * cleared as the panes change, outside the snapshot system as [hasFieldFocus] is.
     */
    var typesWhenFieldShown = false

    /** Whether the focus is anywhere in the editor, kept outside the snapshot system as [hasFieldFocus] is. */
    private var hasFocusWithin = false

    /** The editor's own: what [editor] focuses, and what tells whether the focus is in it. */
    val editorModifier = Modifier.focusRequester(editor).onFocusChanged { hasFocusWithin = it.hasFocus }

    /** Takes the focus into the editor itself, unless something in it holds it already. */
    fun takeIfNone() {
        if (!hasFocusWithin) editor.requestFocus()
    }
}

/**
 * Key events only travel along the focus path, and nothing in the editor is focused until the text is clicked, nor at
 * all while the preview or the backing is the only pane - or after the panes change places, which composes the field
 * again. So the editor takes the focus itself as it opens and whenever the [panes] change, and the save shortcut sits in
 * its preview pass, where it hears the key wherever inside the editor the focus has gone since: the field once it is
 * clicked, the preview, a button of the bar. A field that was being typed in when the panes changed without the user
 * asking - a rotation - gets the focus back instead, so the caret stays where it was and the keyboard stays up. Whether it had it is read in the composition that changes the panes, before the old
 * field is disposed and reports losing it.
 *
 * An editor opened on a selection (the title a shared song was given, selected to be typed over) is opened to type into
 * it, so it starts with the caret in the field of [editorField] and the keyboard up instead. That is saved with the
 * field's own selection, so an editor recreated over a word the user selected later does not take the focus back.
 */
@Composable
internal fun rememberEditorFocus(panes: EditorPanes, editorField: EditorField): EditorFocus {
    val fieldFocusRequester = remember { FocusRequester() }
    val typingRequest = rememberTypingRequest(fieldFocusRequester)
    val focus = remember(typingRequest, editorField) {
        EditorFocus(editor = FocusRequester(), field = fieldFocusRequester, typingRequest = typingRequest, editorField = editorField)
    }
    val wasFieldFocused = remember(panes) { focus.hasFieldFocus }
    var hasOpened by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(panes) {
        val typesNow = focus.typesWhenFieldShown && panes.isFieldShown
        focus.typesWhenFieldShown = false
        when {
            !panes.isFieldShown -> focus.editor.requestFocus()
            typesNow -> typingRequest.request()
            !hasOpened && !editorField.textFieldState.selection.collapsed -> typingRequest.request()
            wasFieldFocused -> fieldFocusRequester.requestFocus()
            else -> focus.editor.requestFocus()
        }
        hasOpened = true
    }
    // A sheet or a menu over the Visual pane takes the focus as it opens and gives it to nothing as it closes, which
    // would leave the editor's keys (its undo above all) unheard until something in it is clicked. A line of the song the
    // menu's choice started typing into has it already, and keeps it.
    val isCovered = LocalOverlayState.current.isAnyMenuOpen
    LaunchedEffect(panes.isFieldShown, isCovered) {
        if (!panes.isFieldShown && !isCovered) focus.takeIfNone()
    }
    return focus
}
