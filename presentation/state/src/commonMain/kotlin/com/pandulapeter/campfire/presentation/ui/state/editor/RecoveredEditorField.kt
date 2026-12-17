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
 * The draft a previous run left, as the [field] of the editor an Android process was restored on.
 *
 * @param mark The draft's [EditorDraftStore.markOf].
 */
internal class RecoveredEditorField(private val editorKey: String, private val field: TextFieldState, private val mark: Int) {

    /**
     * The field where it is the editor [editorKey]'s, unless the draft is the one [savedMark] names
     * ([EditorSession.storedDraftMark]): that one was there before the screen's state was saved, whose own text is the newer
     * then. Any other was written since, as it is while typing goes on in front, where Android saves no state.
     */
    fun fieldFor(editorKey: String, savedMark: Int?) = field.takeIf { editorKey == this.editorKey && mark != savedMark }
}
