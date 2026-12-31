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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.runtime.saveable.SaverScope
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.EditorField
import com.pandulapeter.campfire.presentation.ui.screens.songEditor.EditorFieldSaver
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorTextEdit
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * What the song editor's screen does for the text in its field while it is on top: reads the song's file into it, reports
 * every change of it, and makes the edits asked of it.
 *
 * @param saved What [saveState] answered for it before the system ended the process it was in.
 */
@OptIn(ExperimentalFoundationApi::class)
internal class EditorScreen(private val app: HeadlessApp, private val scope: CoroutineScope, private val editorKey: String, private val saved: Any? = null) {
    private val session get() = app.viewModel.editorSession
    private var requests: Job? = null
    private var fileName: String? = null
    private var reported: String? = null

    /** Null until the file has been read. */
    var field: TextFieldState? = null
        private set
    val text get() = field?.text?.toString()

    fun type(text: String) {
        checkNotNull(field).setTextAndPlaceCursorAtEnd(text)
        report()
    }

    private var loading: Job? = null

    private val saver = EditorFieldSaver(
        retain = { session.fields.retain(editorKey, it) },
        retained = { session.fields.retained(editorKey) },
        recovered = { savedMark -> session.fields.recovered(editorKey, savedMark) },
        draftMark = session::storedDraftMark,
        isUnsaved = { session.fields.isUnsaved(editorKey, it) },
        isSettled = { text, savedMark, wasUnsaved -> session.isSettled(editorKey, text, savedMark, wasUnsaved) },
        fileText = { fileName?.let { app.viewModel.songTextStore.songTexts.value[it] }.orEmpty() },
    )

    /** What was saved of it as another screen came over it. */
    private var savedAsCovered: Any? = null

    /** What the system keeps of the screen as the app is left, null for one that never had its text. */
    fun saveState(): Any? = savedAsCovered ?: field?.let { field -> with(saver) { SaverScope { true }.save(EditorField(field)) } } ?: saved

    /** The text of the file for a field to start from: none for one that comes back, or has a draft, over a file that is gone. */
    private fun startingText(): String? = app.viewModel.songTextStore.songTexts.value[fileName] ?: "".takeIf {
        session.fields.retained(editorKey) != null || loading?.isCompleted == true && (saved != null || session.fields.recovered(editorKey) != null)
    }

    private fun createField(): TextFieldState? {
        val start = startingText() ?: return null
        return saved?.let { saver.restore(it).textFieldState } ?: session.fields.run { retained(editorKey) ?: recovered(editorKey) } ?: TextFieldState(start)
    }

    /** One frame of the screen, [destination] being the editor's as the back stack has it now. */
    fun draw(destination: CampfireDestination.SongEditor) {
        val isAnotherFile = destination.fileName != fileName
        fileName = destination.fileName
        savedAsCovered = null
        if (isAnotherFile) loading = app.viewModel.songTextStore.loadSongContent(destination.fileName)
        val field = field ?: createField()?.also { field = it } ?: return
        if (requests == null) {
            session.fields.retain(editorKey, field)
            requests = scope.launch { session.requests.collectFor(editorKey) { request -> if (request is EditorTextEdit) type(request.edit(text.orEmpty())) } }
        }
        report()
    }

    /** Another screen is over it, or it is left: all it holds from here on is its field. */
    fun leaveComposition() {
        requests?.cancel() ?: return
        savedAsCovered = saveState()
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
