/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.screenshots

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorTextEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What the song editor's screen does for the text in its field while it is on top: reads the song's file into it, reports
 * every change of it, makes the edits asked of it, and follows the file for as long as nothing of its own is in it.
 */
internal class EditorScreen(private val app: HeadlessApp, private val scope: CoroutineScope, private val editorKey: String) {
    private val session get() = app.viewModel.editorSession
    private var requests: Job? = null
    private var fileName: String? = null
    private var fileText: String? = null
    private var reported: String? = null

    /** Null until the file has been read. */
    var field: TextFieldState? = null
        private set
    val text get() = field?.text?.toString()

    fun type(text: String) {
        checkNotNull(field).setTextAndPlaceCursorAtEnd(text)
        report()
    }

    /** One frame of the screen, [destination] being the editor's as the back stack has it now and [isGone] whether its file was taken. */
    fun draw(destination: CampfireDestination.SongEditor, isGone: Boolean) {
        if (destination.fileName != fileName) {
            fileName = destination.fileName
            fileText = app.viewModel.songTextStore.songTexts.value[destination.fileName]
            app.viewModel.songTextStore.loadSongContent(destination.fileName)
        }
        val current = app.viewModel.songTextStore.songTexts.value[destination.fileName]
        val opened = field
        if (opened == null && current == null) return
        if (requests == null) {
            field = (opened ?: session.fields.retained(editorKey) ?: TextFieldState(current.orEmpty())).also { session.fields.retain(editorKey, it) }
            requests = scope.launch { session.requests.collectFor(editorKey) { request -> if (request is EditorTextEdit) type(request.edit(text.orEmpty())) } }
        }
        if (opened != null && current != null && fileText != null && current != fileText && text == fileText) {
            opened.setTextAndPlaceCursorAtEnd(current)
        }
        // A text only on its way in again, after an import has replaced it, is still followed.
        fileText = current ?: fileText.takeUnless { isGone }
        report()
    }

    /**
     * Another screen is over it, or it is left. The real one also forgets what the file held, so that one changed meanwhile
     * reads as an unsaved change to it on the way back; here the field follows it then too, for the rest to be compared.
     */
    fun leaveComposition() {
        requests?.cancel() ?: return
        requests = null
        reported = null
        if (!session.hasUnsavedEditorText()) fileText = text
        session.onEditorClosed()
    }

    private fun report() {
        val text = checkNotNull(text)
        if (text == reported) return
        reported = text
        session.onEditorTextChanged(editorKey, text)
    }
}
