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

import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange

/**
 * Names the problem the caret is moved into in [hover] (its `atCaret`), so that a finger, which never hovers, reaches
 * the reason a mouse resting on it shows: a tap on a stretch in the error colour places the caret in it, and so does an
 * arrow key. Only a move of the caret counts, never an edit, so typing in a stretch that is still being written does not
 * keep naming it, and the reason goes as the text changes, the caret leaves the stretch, the field loses the focus, or
 * the text is dragged to scroll it (a wheel moves the tooltip with the text instead).
 */
@Composable
internal fun FollowCaretProblem(
    hover: ProblemHover,
    textFieldState: TextFieldState,
    text: State<String>,
    fieldInteractions: InteractionSource,
    scrollState: ScrollState,
    horizontalScrollState: ScrollState,
    problems: () -> List<FieldProblem>,
    layout: () -> TextLayoutResult?,
) {
    val isFocused = fieldInteractions.collectIsFocusedAsState()
    val isDragged = scrollState.interactionSource.collectIsDraggedAsState()
    val isDraggedSideways = horizontalScrollState.interactionSource.collectIsDraggedAsState()
    LaunchedEffect(hover, textFieldState) {
        var shownText: String? = null
        var shownSelection: TextRange? = null
        snapshotFlow { Triple(text.value, textFieldState.selection, isFocused.value && !isDragged.value && !isDraggedSideways.value) }.collect { (text, selection, isShown) ->
            hover.atCaret = when {
                !isShown || text != shownText -> null
                selection == shownSelection -> hover.atCaret
                else -> layout()?.let { layout -> caretProblemShown(selection, problems(), layout) }
            }
            shownText = text
            shownSelection = selection
        }
    }
}

private fun caretProblemShown(selection: TextRange, problems: List<FieldProblem>, layout: TextLayoutResult): HoveredProblem? {
    if (!selection.collapsed) return null
    val (problem, character) = problemAtCaret(selection.start, problems) ?: return null
    return if (character < layout.layoutInput.text.length) problemShownAt(problem, character, layout) else null
}

/**
 * The problem a caret at [caret] is in, with the character of it the caret stands by: the one after it, or the one before
 * it where the caret has just passed a stretch's last character, as a tap on that character's far half places it.
 */
internal fun problemAtCaret(caret: Int, problems: List<FieldProblem>): Pair<FieldProblem, Int>? =
    problems.firstOrNull { caret in it.range }?.let { it to caret }
        ?: problems.firstOrNull { caret - 1 in it.range }?.let { it to caret - 1 }
