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

import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.pandulapeter.campfire.presentation.ui.components.bounceHorizontalScroll

/**
 * [ChordProTextField] over a few lines of a song standing among other content (an item of the Visual pane typed as
 * written): its letters, highlighting, problems, and typing, but as tall as its lines, with no scroll of its own
 * downwards and no room after its last line, the page around it scrolling. It never wraps, so a line wider than the page
 * is scrolled to sideways. It has no margins, so its text stands where the lines stood before they were typed into.
 *
 * @param fieldModifier Applied innermost, right over the field's own focus target, as [ChordProTextField]'s.
 * @param text The text of [textFieldState] as one string, which the highlighting reads.
 * @param problems What the checks found in [text], drawn in the error colour.
 */
@Composable
internal fun ChordProLinesField(
    modifier: Modifier = Modifier,
    fieldModifier: Modifier = Modifier,
    textFieldState: TextFieldState,
    text: State<String>,
    isRightToLeft: Boolean,
    problems: () -> FieldProblems?,
) {
    val horizontalScrollState = rememberScrollState()
    ChordProFieldText(
        modifier = modifier.bounceHorizontalScroll(horizontalScrollState).then(fieldModifier),
        textFieldState = textFieldState,
        text = text,
        isRightToLeft = isRightToLeft,
        isCompactTyping = false,
        // Nothing scrolls the field downwards: the page around it does, whose drag is no drag of the field's. Never
        // measured, it leaves every line drawn.
        scrollState = rememberScrollState(),
        horizontalScrollState = horizontalScrollState,
        highlighting = rememberFieldHighlighting(text, searchHighlights = NO_SEARCH, problems = problems),
        heard = NOTHING_HEARD,
        textLayout = remember { TextLayoutHolder() },
        leftMargin = 0.dp,
        rightMargin = 0.dp,
        bottomMargin = 0.dp,
    )
}

private val NO_SEARCH: () -> SearchHighlights? = { null }
private val NOTHING_HEARD: () -> HeardHighlights? = { null }
