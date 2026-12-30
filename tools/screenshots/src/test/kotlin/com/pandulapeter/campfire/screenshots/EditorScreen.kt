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

    /** One frame of the screen, [destination] being the editor's as the back stack has it now. */
    fun draw(destination: CampfireDestination.SongEditor) {
        val isAnotherFile = destination.fileName != fileName
        fileName = destination.fileName
        if (isAnotherFile) app.viewModel.songTextStore.loadSongContent(destination.fileName)
        val current = app.viewModel.songTextStore.songTexts.value[destination.fileName]
        val field = field ?: TextFieldState(current ?: return).let { session.fields.retained(editorKey) ?: it }.also { field = it }
        if (requests == null) {
            session.fields.retain(editorKey, field)
            requests = scope.launch { session.requests.collectFor(editorKey) { request -> if (request is EditorTextEdit) type(request.edit(text.orEmpty())) } }
            report()
        }
        if (isAnotherFile) fileText = session.startingFileTextOf(destination.fileName) ?: current
        if (current != null && fileText != null && current != fileText && text == fileText) field.setTextAndPlaceCursorAtEnd(current)
        fileText = current
        report()
    }

    /** Another screen is over it, or it is left: all it holds from here on is its field. */
    fun leaveComposition() {
        requests?.cancel() ?: return
        requests = null
        reported = null
        fileName = null
        session.onEditorClosed()
    }

    private fun report() {
        val text = checkNotNull(text)
        if (text == reported) return
        reported = text
        session.onEditorTextChanged(editorKey, text)
    }
}
