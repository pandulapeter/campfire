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

import com.pandulapeter.campfire.presentation.ui.chordProField.undoShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.toggleFormatting
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.editorFormattingShortcuts
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.pandulapeter.campfire.presentation.ui.components.saveShortcut
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearchMode
import com.pandulapeter.campfire.presentation.ui.chordProSearch.editorSearchShortcuts

/**
 * Every key the whole editor hears, wherever in it the focus is: Save ([saveShortcut]), Find and Find and replace
 * ([editorSearchShortcuts]), the formatting keys and the Image button's ([onPickImage], null in read only mode, which
 * offers no button) while the field is shown ([isFieldShown], see [editorFormattingShortcuts]), and undo and redo
 * ([undoShortcuts]).
 */
internal fun Modifier.editorShortcuts(
    field: EditorField,
    isFieldShown: Boolean,
    onSave: () -> Unit,
    onOpenSearch: (EditorSearchMode) -> Unit,
    onPickImage: (() -> Unit)?,
) = this
    .saveShortcut(onSave)
    .editorSearchShortcuts(
        onFind = { onOpenSearch(EditorSearchMode.FIND) },
        onReplace = { onOpenSearch(EditorSearchMode.REPLACE) },
    )
    .editorFormattingShortcuts(isEnabled = isFieldShown, onToggle = field.textFieldState::toggleFormatting)
    .editorImageShortcut(onPickImage?.takeIf { isFieldShown })
    // Wherever in the editor the focus is: the field answers the keys only while it is focused, and the preview pane, the
    // editor's own focus target, and a toolbar button just pressed would otherwise leave them to nothing. On the web the
    // shell keeps the browser's history from Ctrl / Cmd + Y.
    .undoShortcuts(onUndo = field::undo, onRedo = field::redo)

/** Presses the Image button on [KeyShortcut.INSERT_IMAGE] where [onPickImage] is given, taking the key-up too, as the formatting keys do. */
private fun Modifier.editorImageShortcut(onPickImage: (() -> Unit)?) = onPreviewKeyEvent { keyEvent ->
    val pick = onPickImage?.takeIf { KeyShortcut.INSERT_IMAGE.matches(keyEvent) }
    if (pick != null && keyEvent.type == KeyEventType.KeyDown) pick()
    pick != null
}
