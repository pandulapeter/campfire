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
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.chordpro.language.WritingDirection
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.localization.stringResource
import com.pandulapeter.campfire.presentation.resources.Res
import com.pandulapeter.campfire.presentation.resources.backing_chart
import com.pandulapeter.campfire.presentation.resources.backing_style
import com.pandulapeter.campfire.presentation.ui.backing.BackingDraftAreas
import com.pandulapeter.campfire.presentation.ui.chordProField.ChordProTextField
import com.pandulapeter.campfire.presentation.ui.chordProField.FieldProblems
import com.pandulapeter.campfire.presentation.ui.chordProField.FoldToolbarWithKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.rememberEditorKeyboard
import com.pandulapeter.campfire.presentation.ui.chordProField.undoShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProSearch.EditorSearchSheet
import com.pandulapeter.campfire.presentation.ui.chordProSearch.editorSearchShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorShortcuts
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.EditorToolbar
import com.pandulapeter.campfire.presentation.ui.components.only

/**
 * The Text side: the draft in two of the song editor's fields ([ChordProTextField]), its style and its chart
 * (`BackingDraftAreas`, kept in step by [SyncAreasWithDraft]), each under its heading ([BackingPart]) and scrolling by
 * itself, sharing the height, under the editor's Shortcuts rows ([EditorToolbar]), with its highlighting, its arrow
 * keys, its pasting of chord sheets, its Find and Find and replace ([EditorSearchSheet]), and its keys: the search's and
 * undo and redo. The rows are the backing's set ([EditorShortcuts.BACKING]: no title, tags, tabs, lyrics' formatting, or
 * sections of words, which a draft never uses) and act on the whole draft ([BackingWholeDraft]), every write split back
 * into the field it belongs to, the caret following it, and so does the search, each field drawing the matches it holds.
 * The style stands on a tinted band, edge to edge, the chart on the page under it, so that where one field ends and the
 * other begins shows whatever they hold. While the keyboard is up only the field that last held the caret is shown, the other folded to its
 * heading, which brings the caret back into it: the smallest phone has no room for two fields over the keyboard. The
 * draft is the one history, so Ctrl / Cmd + Z, Shift + Z, and Y step the draft's ([onUndo], [onRedo]) from either field,
 * as the pill's buttons do.
 *
 * The rows have no Image and no Attachment button: a draft is no file of the library's, so it has nowhere to keep one.
 *
 * @param editing The fields and what the menu above the pane shares with them ([BackingTextEditing]).
 * @param problems What the ChordPro problem reader found in the settled draft (`rememberChordProProblems`), drawn in
 *   the error colour in the field holding each and named where a mouse rests on it; null where nothing is known yet.
 * @param playhead What the loop plays, drawn behind the text of a field while it holds its part of the settled draft;
 *   never scrolled to, which would pull the field away from the caret.
 * @param userPreferences What the Shortcuts rows read the player's instrument from ([EditorToolbar]).
 * @param sheetMusicHeader The lines the rows' Sheet music button writes (`rememberSheetMusicHeader`).
 * @param onChartReplace Opens Replace… ([ChartReplaceButton], at the end of the Chart heading).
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
    onChartReplace: (() -> Unit)?,
    contentPadding: PaddingValues,
) {
    SyncAreasWithDraft(editing = editing, draft = draft, onTyped = onTyped)
    val keyboard = rememberEditorKeyboard()
    val isKeyboardVisible by keyboard.isKeyboardVisibleState
    val isTypingInShortWindow by keyboard.isTypingInShortWindowState
    FoldToolbarWithKeyboard(keyboard = keyboard, isKeyboardVisible = isKeyboardVisible, onFold = editing::foldShortcuts)
    // A draft is a file, read from the left in every language, as the step grid and the chart are.
    val textDirection = remember { mutableStateOf(WritingDirection.LEFT_TO_RIGHT) }
    val folded = editing.activeArea.takeIf { isKeyboardVisible }?.let { if (it == BackingDraftAreas.Area.STYLE) BackingDraftAreas.Area.CHART else BackingDraftAreas.Area.STYLE }
    Column(
        // Heard along the focus path, so while the caret is in a field, which the rows' buttons never take it from.
        modifier = modifier
            .editorSearchShortcuts(onFind = editing::find, onReplace = editing::findAndReplace)
            .undoShortcuts(onUndo = onUndo, onRedo = onRedo)
            // The chart's heading, folded under the style's field, stands over the keyboard rather than behind it.
            .then(if (folded == BackingDraftAreas.Area.CHART) Modifier.padding(contentPadding.only(bottom = true)) else Modifier),
    ) {
        AnimatedVisibility(visible = editing.areShortcutsShown) {
            EditorToolbar(
                modifier = Modifier.padding(top = SHORTCUTS_TOP_GAP),
                textFieldState = editing.whole.state,
                shortcuts = EditorShortcuts.BACKING,
                contentPadding = contentPadding.only(start = true, end = true),
                userPreferences = userPreferences,
                // The draft is a file's text, in the letters a file is written in whatever the reader's notation.
                notation = UserPreferences.Notation.STANDARD,
                sheetMusicHeader = sheetMusicHeader,
                imagePick = null,
                typingRequest = editing.whole.typingRequest,
                writingFor = null,
            )
        }
        listOf(editing.style, editing.chart).forEach { area ->
            val isFolded = area.area == folded
            BackingTextAreaPart(
                modifier = if (isFolded) Modifier else Modifier.weight(1f),
                area = area,
                isFolded = isFolded,
                onFocused = { editing.activeArea = area.area },
                textDirection = textDirection,
                isCompactTyping = isTypingInShortWindow,
                problems = problems,
                playhead = playhead,
                whole = editing.whole,
                action = onChartReplace?.takeIf { area.area == BackingDraftAreas.Area.CHART }?.let { { ChartReplaceButton(onClick = it) } },
                // Only the field at the bottom runs under the navigation bar and ends at the keyboard.
                contentPadding = if (area.area == BackingDraftAreas.Area.CHART) contentPadding else contentPadding.only(start = true, end = true),
            )
        }
    }
    val whole = editing.whole
    if (whole.search.mode != null) {
        EditorSearchSheet(
            search = whole.search,
            // The match the search was at is selected in the field holding it by now, and the caret goes back to it, as in
            // the editor.
            onDismiss = {
                whole.search.close()
                editing.areaOf(whole.selectionArea(fallback = editing.activeArea)).fieldFocus.requestFocus()
            },
        )
    }
}

/**
 * One of the two fields under its heading, the style's or the chart's. Folded ([isFolded]) it is its heading alone, the
 * field kept but given no height, so that it keeps its caret, its scroll, and its focus target, and a press on the heading
 * puts the caret back into it.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun BackingTextAreaPart(
    modifier: Modifier,
    area: BackingTextArea,
    isFolded: Boolean,
    onFocused: () -> Unit,
    textDirection: State<WritingDirection>,
    isCompactTyping: Boolean,
    problems: () -> FieldProblems?,
    playhead: TextPlayhead,
    whole: BackingWholeDraft,
    action: (@Composable () -> Unit)?,
    contentPadding: PaddingValues,
) = BackingPart(
    modifier = modifier
        .then(if (area.area == BackingDraftAreas.Area.STYLE) Modifier.background(MaterialTheme.colorScheme.surfaceContainerLow) else Modifier)
        .then(if (isFolded) Modifier.clickable(onClick = area.typingRequest::request) else Modifier),
    title = stringResource(if (area.area == BackingDraftAreas.Area.STYLE) Res.string.backing_style else Res.string.backing_chart),
    contentPadding = contentPadding,
    action = action,
) {
    val areaProblems = remember(problems, area) { derivedStateOf { problems()?.let { areaProblemsOf(it, area.area) } } }
    ChordProTextField(
        modifier = if (isFolded) Modifier.height(0.dp) else Modifier.weight(1f).fillMaxWidth(),
        fieldModifier = Modifier.focusRequester(area.fieldFocus).onFocusChanged { if (it.isFocused) onFocused() },
        textFieldState = area.textFieldState,
        text = area.text,
        textDirection = textDirection,
        isCompactTyping = isCompactTyping,
        scrollState = area.scrollState,
        horizontalScrollState = area.horizontalScrollState,
        contentPadding = contentPadding,
        edgeFadeColor = if (area.area == BackingDraftAreas.Area.STYLE) MaterialTheme.colorScheme.surfaceContainerLow else MaterialTheme.colorScheme.background,
        searchHighlights = remember(whole, area) { { whole.highlightsIn(area.area) } },
        problems = remember(areaProblems) { { areaProblems.value } },
        heard = remember(playhead, area) { { playhead.highlightsIn(area.area, area.textFieldState.text) } },
        searchSheetTop = remember(whole) { { whole.search.sheetTop } },
        selectionReveals = area.typingRequest.reveals,
    )
}

private val SHORTCUTS_TOP_GAP = 8.dp
