/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.visual

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets

/**
 * The lines of an item of the Visual pane typed as written ([VisualSourceField]): the field's [text], its letters as one
 * string ([typed], which the highlighting and the checks read), and what it last matched in the draft.
 *
 * What was typed and is still on its way to the draft ([unread]) is not taken for a change from elsewhere ([follow]),
 * which would put back what was typed since; any other change of the draft's lines (an undo) is followed, and the next
 * letter typed starts an undo step of its own.
 */
@Stable
internal class VisualSourceFieldState(written: String, caret: Int) {

    val text = TextFieldState(written, TextRange(caret.coerceIn(0, written.length)))

    val typed = mutableStateOf(written)

    private var last = written
    private val unread = mutableListOf<String>()
    private var run: TypingRun? = null

    /** How many lines the field holds as typed. */
    val lineCount get() = last.count { it == '\n' } + 1

    /** Follows the draft's lines as they are now, [written]. */
    fun follow(written: String) {
        when {
            written == last -> unread.clear()
            written in unread -> Unit
            else -> {
                last = written
                typed.value = written
                text.edit {
                    // Of the field's own letters, the last typed of which may not have been handed on yet ([typedNow]).
                    val followed = followedSelection(asCharSequence().toString(), written, selection)
                    replace(0, length, written)
                    selection = followed
                }
                unread.clear()
                run = null
            }
        }
    }

    /**
     * The field's letters now [now], the caret at [caret]: handed to [write] as the stretch that changed since the text it
     * was typed over (`previous`), with the run of typing it goes on with, one undo step; nothing where only the caret moved.
     */
    fun typedNow(now: String, caret: Int, write: (previous: String, edit: TypedEdit, run: TypingRun) -> Unit) {
        if (now == last) return
        val previous = last
        val edit = typedEditOf(previous, now, caret.coerceIn(0, now.length))
        last = now
        typed.value = now
        unread += now
        run = TypingRun.of(run, edit).also { write(previous, edit, it) }
    }
}

/**
 * [text] with the item typed as written whose first line is [line] edited by [edit], the stretch typed over its lines as
 * they were ([previous], one `\n` between each, whatever line breaks [text] is written with); [text] as it is where those
 * lines are no longer there, as after a change from elsewhere. A line break typed is written as the text writes its own.
 * Every letter of it taken takes the item out, its lines with it ([ChordProBlockItems.withItemRemoved]), rather than
 * leave a blank line where it stood.
 */
internal fun withSourceEdited(text: String, line: Int, previous: String, edit: TypedEdit): String {
    val lastLine = line + previous.count { it == '\n' }
    val start = ChordProLineOffsets.lineStartOf(text, line)
    val end = ChordProLineOffsets.lineEndOf(text, ChordProLineOffsets.lineStartOf(text, lastLine))
    if (start > end || text.substring(start, end).withPlainLineBreaks() != previous || edit.end > previous.length) return text
    if (edit.start == 0 && edit.end == previous.length && edit.words.isEmpty()) {
        return ChordProBlockItems.withItemRemoved(text, line..lastLine) ?: text
    }
    // Only the stretch typed over is written, so that every line break of the item stays as its file wrote it.
    val from = start + offsetAsWritten(text, start, previous, edit.start)
    val to = start + offsetAsWritten(text, start, previous, edit.end)
    return text.replaceRange(from, to, edit.words.withPlainLineBreaks().replace("\n", lineBreakNear(text, start)))
}

/** Where [offset] of [plain], the lines written from [start] of [text] with one `\n` between each, stands among them as written. */
private fun offsetAsWritten(text: String, start: Int, plain: String, offset: Int): Int {
    var written = 0
    repeat(offset) { written += if (plain[it] == '\n') ChordProLineOffsets.lineBreakLengthAt(text, start + written) else 1 }
    return written
}

/** The line break that ends the line of [text] starting at [start]; for its last line the one ending its first, `\n` for a text of one. */
private fun lineBreakNear(text: String, start: Int): String = listOf(start, 0).firstNotNullOfOrNull { line ->
    val end = ChordProLineOffsets.lineEndOf(text, line)
    text.substring(end, end + ChordProLineOffsets.lineBreakLengthAt(text, end)).ifEmpty { null }
} ?: "\n"

private fun String.withPlainLineBreaks() = replace("\r\n", "\n").replace('\r', '\n')
