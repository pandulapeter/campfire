/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.chordProToolbar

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
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.withContext

/**
 * What the caret stands in ([editorCaretContextOf]), worked out away from the main thread, since it reads the song down to
 * the caret, and only once typing rests ([caretContextsOf]): with the caret in a chord it parses the whole song, which
 * per key typed would block the web's one thread for frames in a long song. A caret moved, the text unchanged, is worked
 * out at once, and so is the first place.
 */
@Composable
internal fun rememberCaretContext(textFieldState: TextFieldState, isBackingShown: Boolean, notation: ChordNotation): State<EditorCaretContext> =
    produceState<EditorCaretContext>(initialValue = EditorCaretContext.Content, textFieldState, isBackingShown, notation) {
        caretContextsOf(
            places = snapshotFlow { textFieldState.text to textFieldState.selection.max },
            restMillis = CARET_CONTEXT_TYPING_REST_MILLIS,
            contextOf = { text, caret -> withContext(Dispatchers.Default) { editorCaretContextOf(text, caret, isBackingShown, notation) } },
        ).collect { value = it }
    }

/**
 * The caret context of each (text, caret) of [places], worked out by [contextOf]: at once where only the caret moved (the
 * first place included, nothing being worked out before it), and only once the text has held still for [restMillis]
 * where it changed, so that a run of keys typed into a long song is worked out once, for the last of them.
 */
internal fun caretContextsOf(
    places: Flow<Pair<CharSequence, Int>>,
    restMillis: Long,
    contextOf: suspend (String, Int) -> EditorCaretContext,
): Flow<EditorCaretContext> = channelFlow {
    var workedOut: String? = null
    places.collectLatest { (text, caret) ->
        val current = text.toString()
        if (workedOut != null && current != workedOut) delay(restMillis)
        send(contextOf(current, caret))
        workedOut = current
    }
}

/** Under the editor's own typing rest, so that the row has caught up by the time a player looks up from a word. */
private const val CARET_CONTEXT_TYPING_REST_MILLIS = 120L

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
