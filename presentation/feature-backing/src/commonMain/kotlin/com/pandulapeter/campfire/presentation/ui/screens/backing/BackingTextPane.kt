/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.backing

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblems
import com.pandulapeter.campfire.presentation.ui.chordProField.ChordProTextField
import com.pandulapeter.campfire.presentation.ui.components.shortcuts.KeyShortcut
import kotlinx.coroutines.flow.emptyFlow

/**
 * The Text side: the whole draft in the song editor's field ([ChordProTextField]), with its highlighting, its arrow keys,
 * and its pasting of chord sheets. Every change typed goes to [onTyped]; the draft is the one history, so the field's
 * own is emptied after every change, and Ctrl / Cmd + Z, Shift + Z, and Y step the draft's ([onUndo], [onRedo]) as the
 * pill's buttons do. A [draft] that moved without the field (an undo, a pill's pick) is put into it with the caret kept
 * next to its text.
 *
 * @param problems What the ChordPro problem reader found in the draft once typing rested (`rememberChordProProblems`), drawn
 *   in the error colour and named where a mouse rests on it; null where nothing is known yet.
 * @param playhead What the loop plays, drawn behind the text while the field holds the settled draft; never scrolled to,
 *   which would pull the field away from the caret.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BackingTextPane(
    modifier: Modifier = Modifier,
    draft: String,
    onTyped: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    problems: () -> FieldProblems?,
    playhead: TextPlayhead,
    contentPadding: PaddingValues,
) {
    val textFieldState = rememberTextFieldState(draft)
    val latestDraft = rememberUpdatedState(draft)
    val latestOnTyped = rememberUpdatedState(onTyped)
    LaunchedEffect(draft) {
        if (textFieldState.text.toString() != draft) textFieldState.replaceKeepingCaret(draft)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            textFieldState.undoState.clearHistory()
            if (typed != latestDraft.value) latestOnTyped.value(typed)
        }
    }
    val text = remember(textFieldState) { derivedStateOf { textFieldState.text.toString() } }
    // A draft is a file, read from the left in every language, as the step grid and the chart are.
    val textDirection = remember { mutableStateOf(WritingDirection.LEFT_TO_RIGHT) }
    ChordProTextField(
        modifier = modifier,
        fieldModifier = Modifier.draftUndoShortcuts(onUndo = onUndo, onRedo = onRedo),
        textFieldState = textFieldState,
        text = text,
        textDirection = textDirection,
        isCompactTyping = false,
        scrollState = rememberScrollState(),
        horizontalScrollState = rememberScrollState(),
        contentPadding = contentPadding,
        searchHighlights = { null },
        problems = problems,
        heard = remember(playhead, textFieldState) { { playhead.highlightsOver(textFieldState.text) } },
        searchSheetTop = { null },
        selectionReveals = remember { emptyFlow() },
    )
}

/** The draft's undo and redo keys, heard before the field, whose own history is always empty; the key-up is taken too. */
private fun Modifier.draftUndoShortcuts(onUndo: () -> Unit, onRedo: () -> Unit) = onPreviewKeyEvent { keyEvent ->
    val action = when {
        KeyShortcut.UNDO.matches(keyEvent) -> onUndo
        KeyShortcut.REDO.matches(keyEvent) || KeyShortcut.REDO_ALTERNATE.matches(keyEvent) -> onRedo
        else -> null
    }
    if (action != null && keyEvent.type == KeyEventType.KeyDown) action()
    action != null
}

/** Puts [text] in place of the field's, replacing only what differs, so that the caret stays next to its text. */
private fun TextFieldState.replaceKeepingCaret(text: String) = edit {
    val changed = changedRangeOf(originalText.toString(), text)
    replace(changed.start, changed.oldEnd, text.substring(changed.start, changed.newEnd))
}

/** What differs between two texts: from [start] to [oldEnd] of the old one, from [start] to [newEnd] of the new one. */
internal data class ChangedRange(
    val start: Int,
    val oldEnd: Int,
    val newEnd: Int,
)

/** The stretch where [old] and [new] differ, the text they share at either end left out (the end never overlapping the start). */
internal fun changedRangeOf(old: String, new: String): ChangedRange {
    val prefix = old.commonPrefixWith(new).length
    val suffix = old.commonSuffixWith(new).length.coerceAtMost(minOf(old.length, new.length) - prefix)
    return ChangedRange(start = prefix, oldEnd = old.length - suffix, newEnd = new.length - suffix)
}
