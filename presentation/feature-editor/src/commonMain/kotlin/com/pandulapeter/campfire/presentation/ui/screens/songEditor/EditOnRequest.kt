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

import com.pandulapeter.campfire.presentation.ui.chordProField.replaceAll
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProSummaryCache
import com.pandulapeter.campfire.chordpro.edit.ChordProAttachments
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.insertImageLines
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorAttachmentInsertion
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImageInsertion
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorRequest
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorSession
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorTextEdit

/**
 * Applies what the open editor is asked for ([EditorRequest]: what the metadata dialogs opened from its menu change, a
 * revert, the file's new text where nothing was typed, the pictures its Image button kept and the files its Attach button
 * kept, an attachment line in the header, where Link writes its own) to the text being typed rather than to the file. It goes through the field's own editing rather than
 * through a new [TextFieldState], so that the change is one more step of the undo history and is written by Save together
 * with everything else typed.
 */
@Composable
internal fun EditOnRequest(
    editorSession: EditorSession,
    editorKey: String,
    textFieldState: TextFieldState,
    summaryCache: ChordProSummaryCache,
) {
    LaunchedEffect(textFieldState, editorKey) {
        val replaceText = { isSelectionMapped: Boolean, edit: (String) -> String ->
            val text = textFieldState.text.toString()
            val edited = edit(text)
            if (edited != text) {
                summaryCache.clear()
                textFieldState.replaceAll(edited, isSelectionMapped = isSelectionMapped)
            }
        }
        editorSession.requests.collectFor(editorKey) { request ->
            when (request) {
                is EditorTextEdit -> replaceText(request.isSelectionMapped, request.edit)
                is EditorAttachmentInsertion -> replaceText(true) { text ->
                    ChordProAttachments.setAttachments(text = text, attachments = ChordProParser.parseMetadata(text).attachments + request.attachment)
                }
                is EditorImageInsertion -> {
                    summaryCache.clear()
                    textFieldState.insertImageLines(request.names, request.place)
                }
            }
        }
    }
}
