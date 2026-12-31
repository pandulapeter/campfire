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

import androidx.compose.foundation.text.input.TextFieldState

/**
 * The open editor's field, kept for its screen by the editor's `CampfireDestination.contentKey`, until no editor [isOpen].
 *
 * @param isUnsaved Whether a text of the editor would be lost with it: not one nothing was typed in, while its file is there.
 */
class EditorFields internal constructor(private val isOpen: (editorKey: String) -> Boolean, val isUnsaved: (editorKey: String, text: String) -> Boolean) {

    /**
     * The field as the screen last saved it. The screen's saved state only holds the text, and not even that for a long
     * document (see the editor's saver); this holds the field itself, for the restorations this object lives through (a
     * rotation, a new theme or language), where the undo history and a draft of any length can simply be handed back.
     */
    private var retainedByKey: Pair<String, TextFieldState>? = null
    internal val retained get() = retainedByKey?.second

    /** The draft a previous run left, for the editor an Android process was restored on. */
    internal var recovered: RecoveredEditorField? = null

    /**
     * Called by the editor whenever its state is saved, one last time as the screen leaves for good included, by which time the
     * stack has let go of it, and there is nothing to keep the field for.
     */
    fun retain(editorKey: String, field: TextFieldState) {
        if (isOpen(editorKey)) retainedByKey = editorKey to field
    }

    fun retained(editorKey: String) = retainedByKey?.takeIf { it.first == editorKey }?.second

    /** See [RecoveredEditorField.fieldFor]. */
    fun recovered(editorKey: String, savedMark: Int? = null) = recovered?.fieldFor(editorKey, savedMark)

    internal fun clear() {
        retainedByKey = null
        recovered = null
    }
}
