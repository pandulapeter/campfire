/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.workbench

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.ui.chordProField.ChordProTextField
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblems
import com.pandulapeter.campfire.presentation.ui.chordProField.FoldToolbarWithKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberEditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.undoShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearchSheet
import com.pandulapeter.campfire.presentation.ui.chordProSearch.editorSearchShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorToolbar
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.editorFormattingShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.toggleFormatting
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.writeKeepingSelection
import com.pandulapeter.campfire.presentation.ui.components.only

/**
 * The Text side: the whole draft in the song editor's field ([ChordProTextField]) under the editor's Shortcuts rows
 * ([EditorToolbar]), with its highlighting, its arrow keys, its pasting of chord sheets, its Find and Find and replace
 * ([EditorSearchSheet]), and its keys: the search's, the formatting's, and undo and redo. Every change made in the field
 * (typed, written by a Shortcuts button, replaced by the search) goes to [onTyped]; the draft is the one history, so the
 * field's own is emptied after every change, and Ctrl / Cmd + Z, Shift + Z, and Y step the draft's ([onUndo], [onRedo])
 * as the pill's buttons do. A [draft] that moved without the field (an undo, a pill's pick) is put into it with the caret
 * kept next to its text.
 *
 * The rows have no Image and no Attachment button: a draft is no file of the library's, so it has nowhere to keep one.
 *
 * @param editing The field and what the menu above the pane shares with it ([BackingTextEditing]).
 * @param problems What the ChordPro problem reader found in the draft once typing rested (`rememberChordProProblems`), drawn
 *   in the error colour and named where a mouse rests on it; null where nothing is known yet.
 * @param playhead What the loop plays, drawn behind the text while the field holds the settled draft; never scrolled to,
 *   which would pull the field away from the caret.
 * @param userPreferences What the Shortcuts rows read the player's instrument from ([EditorToolbar]).
 * @param sheetMusicHeader The lines the rows' Sheet music button writes (`rememberSheetMusicHeader`).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun BackingTextPane(
    modifier: Modifier = Modifier,
    editing: BackingTextEditing,
    draft: String,
    onTyped: (String) -> Unit,
    onUndo: () -> Unit,
    onRedo: () -> Unit,
    problems: () -> FieldProblems?,
    playhead: TextPlayhead,
    userPreferences: UserPreferences?,
    sheetMusicHeader: List<String>,
    contentPadding: PaddingValues,
) {
    val textFieldState = editing.textFieldState
    val search = editing.search
    val latestDraft = rememberUpdatedState(draft)
    val latestOnTyped = rememberUpdatedState(onTyped)
    LaunchedEffect(draft) {
        if (textFieldState.text.toString() != draft) textFieldState.writeKeepingSelection(draft)
    }
    LaunchedEffect(textFieldState) {
        snapshotFlow { textFieldState.text.toString() }.collect { typed ->
            textFieldState.undoState.clearHistory()
            if (typed != latestDraft.value) latestOnTyped.value(typed)
        }
    }
    val keyboard = rememberEditorKeyboard()
    val isKeyboardVisible by keyboard.isKeyboardVisibleState
    val isTypingInShortWindow by keyboard.isTypingInShortWindowState
    FoldToolbarWithKeyboard(keyboard = keyboard, isKeyboardVisible = isKeyboardVisible, onFold = editing::foldShortcuts)
    // A draft is a file, read from the left in every language, as the step grid and the chart are.
    val textDirection = remember { mutableStateOf(WritingDirection.LEFT_TO_RIGHT) }
    Column(
        // Heard along the focus path, so while the caret is in the field, which the rows' buttons never take it from.
        modifier = modifier
            .editorSearchShortcuts(onFind = editing::find, onReplace = editing::findAndReplace)
            .editorFormattingShortcuts(isEnabled = true, onToggle = textFieldState::toggleFormatting)
            .undoShortcuts(onUndo = onUndo, onRedo = onRedo),
    ) {
        AnimatedVisibility(visible = editing.areShortcutsShown) {
            EditorToolbar(
                modifier = Modifier.padding(top = SHORTCUTS_TOP_GAP),
                textFieldState = textFieldState,
                contentPadding = contentPadding.only(start = true, end = true),
                userPreferences = userPreferences,
                // The draft is a file's text, in the letters a file is written in whatever the reader's notation.
                notation = UserPreferences.Notation.STANDARD,
                sheetMusicHeader = sheetMusicHeader,
                imagePick = null,
                typingRequest = editing.typingRequest,
            )
        }
        ChordProTextField(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            fieldModifier = Modifier.focusRequester(editing.fieldFocus),
            textFieldState = textFieldState,
            text = editing.text,
            textDirection = textDirection,
            isCompactTyping = isTypingInShortWindow,
            scrollState = rememberScrollState(),
            horizontalScrollState = rememberScrollState(),
            contentPadding = contentPadding,
            searchHighlights = remember(search) { { search.highlights } },
            problems = problems,
            heard = remember(playhead, textFieldState) { { playhead.highlightsOver(textFieldState.text) } },
            searchSheetTop = remember(search) { { search.sheetTop } },
            selectionReveals = editing.typingRequest.reveals,
        )
    }
    if (search.mode != null) {
        EditorSearchSheet(
            search = search,
            // The match the search was at is selected in the field by now, and the caret goes back to it, as in the editor.
            onDismiss = {
                search.close()
                editing.fieldFocus.requestFocus()
            },
        )
    }
}

private val SHORTCUTS_TOP_GAP = 8.dp
