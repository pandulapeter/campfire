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
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.presentation.ui.state.editor.EditorImagePlace
import kotlin.math.abs

/** What [imageLinesInsertion] writes: [text] at [offset], the caret then at [caret]. */
internal data class ImageLines(val offset: Int, val text: String, val caret: Int)

/**
 * The `{image}` directive of each of [names], a line each, written where the caret is ([caret]: the end of the selection,
 * which is kept), on lines of their own, since ChordPro reads a directive only alone on its line: at the start of a line
 * they go above it and its strokes, anywhere else below it, the line itself never split. The caret goes after the last one.
 */
internal fun imageLinesInsertion(text: String, caret: Int, names: List<String>): ImageLines =
    ownLinesInsertion(text, caret, lines = names.joinToString("\n", transform = ChordProImages::directive))

/** Whole [lines] (directives with nothing to type into them) written where the caret is, as [imageLinesInsertion] writes its own. */
internal fun ownLinesInsertion(text: String, caret: Int, lines: String): ImageLines {
    val offset = ChordProLyricMarks.ownLineOffset(text, caret)
    val isLineStart = offset == 0 || text[offset - 1] == '\n'
    if (isLineStart && offset < text.length) return ImageLines(offset = offset, text = "$lines\n", caret = offset + lines.length)
    // A line going on in the next ends where the last of its halves does.
    val lineEnd = ChordProLyricMarks.ownLineOffset(text, text.indexOf('\n', offset).takeIf { it >= 0 } ?: text.length)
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
 * The line of [text] a place named as [line] is now: the nearest one to it that [matches], itself first, the one above
 * where two are as near (a line deleted above moves it up); null where none does.
 */
internal fun lineOfPlace(text: String, line: Int, matches: (String) -> Boolean): Int? {
    var nearest: Int? = null
    var index = 0
    var start = 0
    while (true) {
        val end = ChordProLineOffsets.lineEndOf(text, start)
        if (matches(text.substring(start, end)) && nearest.let { it == null || abs(index - line) < abs(it - line) }) nearest = index
        if (end >= text.length) return nearest
        start = end + ChordProLineOffsets.lineBreakLengthAt(text, end)
        index++
    }
}

/**
 * Writes the directives of [names] at [place] through the field's own editing, so that it is one undo step: at the caret
 * ([imageLinesInsertion], the caret then after them), after a line ([imageLinesAfter], above the first one where the place's line is -1), or as the picture a line draws
 * ([imageLineReplacement], the first of them), the caret staying with its text. A line is found again by what it held
 * when the picture was asked for ([lineOfPlace]): pictures whose line is gone are written at the text's end, being new to
 * the song, and one whose replaced picture is gone is not written, as the user took that picture out.
 */
fun TextFieldState.insertImageLines(names: List<String>, place: EditorImagePlace) = edit {
    val text = originalText.toString()
    when (place) {
        EditorImagePlace.Caret -> {
            val insertion = imageLinesInsertion(text, maxOf(selection.start, selection.end), names)
            insert(insertion.offset, insertion.text)
            selection = TextRange(insertion.caret)
        }
        is EditorImagePlace.After -> {
            val line = place.anchor?.let { anchor -> lineOfPlace(text, place.line) { it == anchor } ?: Int.MAX_VALUE } ?: place.line
            (if (line < 0) imageLinesInsertion(text, 0, names) else imageLinesAfter(text, line, names)).let { insert(it.offset, it.text) }
        }
        is EditorImagePlace.Replacing -> {
            val line = if (place.src == null) place.line else lineOfPlace(text, place.line) { ChordProImages.attributesOn(it)?.get("src") == place.src }
            val name = names.firstOrNull()
            if (line != null && name != null) imageLineReplacement(text, line, name)?.let { replace(it.first, it.last, it.line) }
        }
    }
}
