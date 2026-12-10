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
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession

/**
 * The editor's field, keyed on the file name so that opening another song starts a new field with its own undo history,
 * and saved so that a rotation or a trip through process death does not lose what has been typed, see EditorFieldSaver.
 */
@Composable
internal fun rememberEditorField(
    editorSession: EditorSession,
    destination: CampfireDestination.SongEditor,
    initialText: String,
): EditorField {
    val fileText by rememberUpdatedState(initialText)
    return rememberSaveable(
        destination.fileName,
        saver = remember(editorSession, destination.fileName) {
            EditorFieldSaver(
                retain = { editorSession.retainEditorField(destination.fileName, it) },
                retained = { editorSession.retainedEditorField(destination.fileName) },
                recovered = { editorSession.recoveredEditorField(destination.fileName) },
                fileText = { fileText },
            )
        },
    ) {
        // A field the view model already holds for this file is taken as it is: the draft a previous run left, reopened
        // on launch. Otherwise a new one over the file's text.
        EditorField(
            editorSession.retainedEditorField(destination.fileName) ?: TextFieldState(
                initialText = initialText,
                initialSelection = if (destination.shouldStartInsideFirstSection) {
                    TextRange(initialText.caretInsideFirstSection())
                } else {
                    TextRange.Zero
                },
            )
        )
    }
}
