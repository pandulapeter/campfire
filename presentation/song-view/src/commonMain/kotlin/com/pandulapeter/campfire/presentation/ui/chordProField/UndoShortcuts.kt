/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProField

import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut

/**
 * Ctrl / Cmd + Z answered with [onUndo] and Ctrl / Cmd + Shift + Z or Ctrl / Cmd + Y with [onRedo], for a screen whose
 * history is stepped from outside the field: the song editor's bar, the Backing screen's draft. Heard before the field,
 * so a focused field does not step its own history as well; the key-up is taken too, like `editorSearchShortcuts`'s, so
 * that nothing under this sees half a shortcut.
 */
fun Modifier.undoShortcuts(onUndo: () -> Unit, onRedo: () -> Unit) = onPreviewKeyEvent { keyEvent ->
    val action = when {
        KeyShortcut.UNDO.matches(keyEvent) -> onUndo
        KeyShortcut.REDO.matches(keyEvent) || KeyShortcut.REDO_ALTERNATE.matches(keyEvent) -> onRedo
        else -> null
    }
    if (action != null && keyEvent.type == KeyEventType.KeyDown) action()
    action != null
}
