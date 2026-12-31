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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession

/**
 * The editor's field, keyed on the editor rather than on its file, which a new song's first Save names under it: opening
 * another song starts a new field with its own undo history. Saved so that a rotation or a trip through process death does
 * not lose what has been typed, see EditorFieldSaver.
 */
@Composable
internal fun rememberEditorField(
    editorSession: EditorSession,
    destination: CampfireDestination.SongEditor,
    initialText: String,
): EditorField {
    val fileText by rememberUpdatedState(initialText)
    return rememberSaveable(
        destination.contentKey,
        saver = remember(editorSession, destination.contentKey) {
            EditorFieldSaver(
                retain = { editorSession.fields.retain(destination.contentKey, it) },
                retained = { editorSession.fields.retained(destination.contentKey) },
                recovered = { savedMark -> editorSession.fields.recovered(destination.contentKey, savedMark) },
                draftMark = editorSession::storedDraftMark,
                isUnsaved = { text -> editorSession.fields.isUnsaved(destination.contentKey, text) },
                isSettled = { text, savedMark, wasUnsaved -> editorSession.isSettled(destination.contentKey, text, savedMark, wasUnsaved) },
                fileText = { fileText },
            )
        },
    ) {
        // A field the view model already holds for this file is taken as it is: the draft a previous run left, reopened
        // on launch, or found under an editor whose place on the stack came back without its field's saved state, where
        // the file's text would be reported as typed and stored over it. Otherwise a new one over the file's text, its
        // caret on the line song details was reading where it was opened from there, which only this first field is: one
        // restored keeps the caret it had.
        val startLine = destination.startLine
        val held = with(editorSession.fields) { retained(destination.contentKey) ?: recovered(destination.contentKey) }
        held?.let { EditorField(it) } ?: EditorField(
            textFieldState = TextFieldState(
                initialText = initialText,
                initialSelection = when {
                    destination.shouldStartInsideFirstSection -> TextRange(initialText.caretInsideFirstSection())
                    startLine != null -> TextRange(ChordProLineOffsets.lineStartOf(initialText, startLine))
                    else -> TextRange.Zero
                },
            ),
            showsCaretOnOpen = startLine != null,
        )
    }
}
