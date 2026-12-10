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

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.presentation.ui.components.panes.EditorPanes

/**
 * The Visual pane's Edit on Text: the caret put at the start of the written line [line] of [textFieldState], where what
 * the pane cannot edit (a tab, sheet music, a picture, a recall) is written, a selection alone and so no step of the
 * history, and the field typed into once shown. Gives back the panes to show.
 */
internal fun EditorFocus.editOnText(textFieldState: TextFieldState, line: Int): EditorPanes {
    val offset = lineStartOf(textFieldState.text, line)
    textFieldState.edit { selection = TextRange(offset) }
    typesWhenFieldShown = true
    return EditorPanes.EDIT
}

/**
 * The offset the written line [line] of [text] starts at, every line break (`\n`, `\r\n`, a lone `\r`) ending one, as
 * the song's lines are counted; the text's end where it has fewer lines.
 */
internal fun lineStartOf(text: CharSequence, line: Int): Int {
    var offset = 0
    var counted = 0
    while (counted < line) {
        if (offset >= text.length) return text.length
        when (text[offset]) {
            '\n' -> counted++
            '\r' -> if (text.getOrNull(offset + 1) != '\n') counted++
        }
        offset++
    }
    return offset
}

/**
 * The line of the field's [field] text that is the line [line] of the Visual pane's [draft] of it. The draft holds a copy
 * of each built-in groove the song names by its id, written into the song's header (`SongBackingText.openedTextOf`),
 * where the field holds the id alone, and its chords in the file's notation, which moves no line; so every line after
 * the header, every line Edit on Text names, is the same line counted from the end.
 */
internal fun fieldLineOf(draft: CharSequence, field: CharSequence, line: Int) = (line - (lineCountOf(draft) - lineCountOf(field))).coerceAtLeast(0)

/** How many lines [text] has, counted as [lineStartOf] counts them. */
private fun lineCountOf(text: CharSequence) = text.indices.count { text[it] == '\n' || text[it] == '\r' && text.getOrNull(it + 1) != '\n' } + 1
