/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songEditor.toolbar

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import androidx.compose.runtime.snapshotFlow
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.presentation.ui.backing.BuiltInBackingStyles
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * What the caret stands in ([editorCaretContextOf]), worked out away from the main thread, since it reads the song down to
 * the caret, which moves with every key typed.
 */
@Composable
internal fun rememberCaretContext(textFieldState: TextFieldState, isBackingShown: Boolean, notation: ChordNotation): State<EditorCaretContext> =
    produceState<EditorCaretContext>(initialValue = EditorCaretContext.Content, textFieldState, isBackingShown, notation) {
        snapshotFlow { textFieldState.text to textFieldState.selection.max }.collectLatest { (text, caret) ->
            value = withContext(Dispatchers.Default) { editorCaretContextOf(text.toString(), caret, isBackingShown, notation) }
        }
    }

/**
 * Every built-in groove by its id, in the picker's order ([BuiltInBackingStyles.ids]), read once for the groove name's
 * Built-in menu; one that does not read is left out, and none is offered until they are read.
 */
@Composable
internal fun rememberBuiltInGrooves(): State<List<Pair<String, BackingStyle>>> = produceState(initialValue = emptyList()) {
    value = BuiltInBackingStyles.ids.mapNotNull { id ->
        try {
            BuiltInBackingStyles.read(id)?.let { id to it }
        } catch (exception: CancellationException) {
            throw exception
        } catch (_: Exception) {
            null
        }
    }
}
