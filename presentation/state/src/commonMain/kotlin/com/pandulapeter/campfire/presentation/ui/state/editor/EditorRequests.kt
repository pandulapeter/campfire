/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.state.editor

import com.pandulapeter.campfire.chordpro.model.ChordProAttachment
import com.pandulapeter.campfire.presentation.ui.navigation.CampfireDestination
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

/**
 * What an open editor is asked to change in its text by anything but its own controls. Answered by the screen, since the
 * field is the screen's, and a change made through its own editing is one more step of its undo history.
 *
 * @property editorKey The [CampfireDestination.contentKey] of the editor asked, which it keeps while its file's name changes:
 *   a new song's first Save names its file, and a picture may still be downloading or a details sheet still open then.
 */
sealed interface EditorRequest {
    val editorKey: String
}

/**
 * [edit] applied to the text the editor holds when it arrives.
 *
 * @param isSelectionMapped Whether the selection stays on what it was on, rather than where it was.
 */
class EditorTextEdit(override val editorKey: String, val isSelectionMapped: Boolean = true, val edit: (String) -> String) : EditorRequest

/** Draft pictures [names], in order, to be written at [place]. */
class EditorImageInsertion(override val editorKey: String, val names: List<String>, val place: EditorImagePlace) : EditorRequest

/** A file kept on the draft shelf, to be attached to the text. */
class EditorAttachmentInsertion(override val editorKey: String, val attachment: ChordProAttachment) : EditorRequest

/**
 * The requests no editor has answered yet, oldest first. Each is kept until its editor takes it, so that one asked while
 * the editor is being composed again (a picker answering across a rotation) waits for it, and dropped once that editor
 * is gone.
 */
class EditorRequests {

    private val pending = MutableStateFlow(emptyList<EditorRequest>())

    fun ask(request: EditorRequest) = pending.update { it + request }

    /**
     * Has [answer] take every request made of the editor [editorKey], each once, for as long as this is collected. A
     * request is taken and answered in one go, with no suspension between that a cancellation could lose it in.
     */
    suspend fun collectFor(editorKey: String, answer: (EditorRequest) -> Unit): Nothing = pending.collect {
        while (true) {
            val request = pending.value.firstOrNull { it.editorKey == editorKey } ?: break
            pending.update { it - request }
            answer(request)
        }
    }

    /** Drops what was asked of any editor but the [openEditorKeys]. */
    internal fun onEditorsChanged(openEditorKeys: Set<String>) = pending.update { requests -> requests.filter { it.editorKey in openEditorKeys } }
}
