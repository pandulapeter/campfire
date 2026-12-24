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

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.grid.ChordProTunes
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets

/**
 * Pairs the brackets typed into the editor's field, see [pairedBracketEdit]: a chord's `[` and a directive's `{` get their
 * closer after the caret, in the same edit, so Undo takes both back at once. Like [PastedTextFormatting] it sees only what
 * the user put into the field, never the editor's own rewrites of it.
 */
internal object BracketPairing : InputTransformation {

    @OptIn(ExperimentalFoundationApi::class)
    override fun TextFieldBuffer.transformInput() {
        if (changes.changeCount != 1) return
        val range = changes.getRange(0)
        val originalRange = changes.getOriginalRange(0)
        val edit = pairedBracketEdit(
            text = asCharSequence(),
            start = range.start,
            replaced = originalText.subSequence(originalRange.start, originalRange.end),
            inserted = asCharSequence().subSequence(range.start, range.end),
            caret = selection.end,
            wasSelection = !originalSelection.collapsed,
        ) ?: return
        replace(edit.start, edit.end, edit.replacement)
        selection = edit.selection
    }
}

/** An edit of the field's text that pairs a bracket: [replacement] put over [start] until [end], then [selection]. */
internal data class BracketEdit(val start: Int, val end: Int, val replacement: String, val selection: TextRange)

/**
 * What pairs the bracket one edit typed into [text] (the text as that edit left it), or null where it typed none: the edit
 * put [inserted] over [replaced] at [start], over a selection where [wasSelection], and left the caret at [caret]. Both are
 * first narrowed to what they differ in, since the web reports a typed character as the whole text replaced, and a
 * keyboard may commit the word it was composing together with the character typed after it. What they end with alike is
 * taken off first, and never past the caret: a `]` typed before a `]` differs from the old text at either of the two, and
 * only the caret tells which one was typed.
 *
 * - An opening bracket typed at a caret gets its closer after it, the caret between the two, whatever follows: a chord
 *   put inside a word is then done once its name is typed, the rest of the word being there already.
 *   A `[` inside a tune (`{start_of_abc}`) gets none: there it more often opens what has no closer of its own, an
 *   ending (`[1`) or a bar line (`[|`), and a `]` left behind would be written into the tune.
 * - An opening bracket typed over a selection on one line wraps it, the selection kept inside.
 * - A closer typed right before the same closer steps over it instead, so typing a whole `[Am]` writes it once.
 * - A backspace between an empty pair takes the closer away with the opener. So does deleting the opener selected alone:
 *   iOS selects what a backspace takes before taking it, so the two cannot be told apart there.
 */
internal fun pairedBracketEdit(
    text: CharSequence,
    start: Int,
    replaced: CharSequence,
    inserted: CharSequence,
    caret: Int,
    wasSelection: Boolean,
): BracketEdit? {
    val shorter = minOf(replaced.length, inserted.length)
    val suffixLimit = minOf(shorter, start + inserted.length - caret).coerceAtLeast(0)
    var suffix = 0
    while (suffix < suffixLimit && replaced[replaced.length - 1 - suffix] == inserted[inserted.length - 1 - suffix]) suffix++
    var prefix = 0
    while (prefix < shorter - suffix && replaced[prefix] == inserted[prefix]) prefix++
    val at = start + prefix
    val typed = inserted.subSequence(prefix, inserted.length - suffix)
    val removed = replaced.subSequence(prefix, replaced.length - suffix)
    val next = text.getOrNull(at + typed.length)
    if (typed.length == 1) {
        val character = typed[0]
        val closer = CLOSERS[character]
        when {
            character == '[' && removed.isEmpty() && !wasSelection && isInTune(text, at) -> return null
            closer != null && removed.isEmpty() && !wasSelection ->
                return BracketEdit(start = at + 1, end = at + 1, replacement = closer.toString(), selection = TextRange(at + 1))
            closer != null && removed.isNotEmpty() && wasSelection && removed.none { it == '\n' || it == '\r' } ->
                return BracketEdit(
                    start = at + 1,
                    end = at + 1,
                    replacement = "$removed$closer",
                    selection = TextRange(at + 1, at + 1 + removed.length),
                )
            character in CLOSERS.values && removed.isEmpty() && next == character ->
                return BracketEdit(start = at + 1, end = at + 2, replacement = "", selection = TextRange(at + 1))
        }
    }
    val opener = removed.singleOrNull()
    if (typed.isEmpty() && opener != null && CLOSERS[opener] == next) {
        return BracketEdit(start = at, end = at + 1, replacement = "", selection = TextRange(at))
    }
    return null
}

/** Whether the offset [at] of [text] is on a line of a tune's block. */
private fun isInTune(text: CharSequence, at: Int) = ChordProTunes.environmentAt(text.toString(), ChordProLineOffsets.lineOf(text, at)) != null

private val CLOSERS = mapOf('[' to ']', '{' to '}')
