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
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites

/**
 * The one stretch [after] differs from [before] in, between their shared ends: [before]'s [start] to [beforeEnd] is
 * [after]'s [start] to [afterEnd]. A write from the toolbar is applied as that stretch alone, so that it is one undo step
 * that records only what changed, as every other write of the editor's is, however long the song.
 */
internal data class ChangedStretch(val start: Int, val beforeEnd: Int, val afterEnd: Int) {

    /** Where [offset] of the text before stands after the change: moved with what follows it, kept before it. */
    fun moved(offset: Int) = when {
        offset <= start -> offset
        offset >= beforeEnd -> offset + afterEnd - beforeEnd
        else -> start
    }

    companion object {

        fun of(before: String, after: String): ChangedStretch {
            var start = 0
            while (start < before.length && start < after.length && before[start] == after[start]) start++
            var beforeEnd = before.length
            var afterEnd = after.length
            while (beforeEnd > start && afterEnd > start && before[beforeEnd - 1] == after[afterEnd - 1]) {
                beforeEnd--
                afterEnd--
            }
            return ChangedStretch(start, beforeEnd, afterEnd)
        }
    }
}

/** Writes [after] in place of the field's text as the stretch that changed ([ChangedStretch]), then [selection]. */
internal fun TextFieldState.writeChanged(after: String, selection: TextRange) {
    val stretch = ChangedStretch.of(text.toString(), after)
    edit {
        if (stretch.beforeEnd > stretch.start || stretch.afterEnd > stretch.start) {
            replace(stretch.start, stretch.beforeEnd, after.substring(stretch.start, stretch.afterEnd))
        }
        this.selection = selection
    }
}

/** Writes what a toolbar write of the field's text made of it ([ChordProCaretWrites.Written]), and its selection. */
internal fun TextFieldState.writeChanged(written: ChordProCaretWrites.Written) =
    writeChanged(written.text, TextRange(written.selectionStart, written.selectionEnd))

/** Writes [after] in place of the field's text, the selection kept beside the text around it. */
internal fun TextFieldState.writeKeepingSelection(after: String) {
    val stretch = ChangedStretch.of(text.toString(), after)
    writeChanged(after, TextRange(stretch.moved(selection.start), stretch.moved(selection.end)))
}
