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
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.edit.ChordProImages
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace

/** What [imageLinesInsertion] writes: [text] at [offset], the caret then at [caret]. */
internal data class ImageLines(val offset: Int, val text: String, val caret: Int)

/**
 * The `{image}` directive of each of [names], a line each, written where the caret is ([offset]: the end of the selection,
 * which is kept), on lines of their own, since ChordPro reads a directive only alone on its line: at the start of a line
 * they go above it, anywhere else below it, the line itself never split. The caret goes after the last one.
 */
internal fun imageLinesInsertion(text: String, offset: Int, names: List<String>): ImageLines {
    val lines = names.joinToString("\n", transform = ChordProImages::directive)
    val isLineStart = offset == 0 || text[offset - 1] == '\n'
    if (isLineStart && offset < text.length) return ImageLines(offset = offset, text = "$lines\n", caret = offset + lines.length)
    val lineEnd = text.indexOf('\n', offset).takeIf { it >= 0 } ?: text.length
    val inserted = if (isLineStart) lines else "\n$lines"
    return ImageLines(offset = lineEnd, text = inserted, caret = lineEnd + inserted.length)
}

/** [imageLinesInsertion] after the line [line] of [text]: the directives on lines of their own right below it. */
internal fun imageLinesAfter(text: String, line: Int, names: List<String>): ImageLines =
    imageLinesInsertion(text, ChordProLineOffsets.lineEndOf(text, ChordProLineOffsets.lineStartOf(text, line)), names)

/** The line [line] of [text] (from [first] until [last]) drawing the picture [name] instead, its other attributes kept. */
internal data class ImageLineReplacement(val first: Int, val last: Int, val line: String)

/** What [ImageLineReplacement] writes; null where the line names no picture of its own. */
internal fun imageLineReplacement(text: String, line: Int, name: String): ImageLineReplacement? {
    val start = ChordProLineOffsets.lineStartOf(text, line)
    val end = ChordProLineOffsets.lineEndOf(text, start)
    val written = text.substring(start, end)
    val replaced = ChordProImages.withSourceOn(written, 0, name)
    return if (replaced == written) null else ImageLineReplacement(start, end, replaced)
}

/**
 * Writes the directives of [names] at [place] through the field's own editing, so that it is one undo step: at the caret
 * ([imageLinesInsertion], the caret then after them), after a line ([imageLinesAfter]), or as the picture a line draws
 * ([imageLineReplacement], the first of them), the caret staying with its text.
 */
fun TextFieldState.insertImageLines(names: List<String>, place: EditorImagePlace) = edit {
    val text = originalText.toString()
    when (place) {
        EditorImagePlace.Caret -> {
            val insertion = imageLinesInsertion(text, maxOf(selection.start, selection.end), names)
            insert(insertion.offset, insertion.text)
            selection = TextRange(insertion.caret)
        }
        is EditorImagePlace.After -> imageLinesAfter(text, place.line, names).let { insert(it.offset, it.text) }
        is EditorImagePlace.Replacing -> names.firstOrNull()?.let { imageLineReplacement(text, place.line, it) }?.let { replace(it.first, it.last, it.line) }
    }
}
