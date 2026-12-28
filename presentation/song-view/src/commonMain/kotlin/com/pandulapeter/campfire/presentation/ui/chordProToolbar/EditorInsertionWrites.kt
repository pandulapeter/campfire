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
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.TextRange
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.edit.ChordProHeader
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricMarks
import com.pandulapeter.campfire.chordpro.edit.ChordProSectionEnds
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.data.model.preferences.UserPreferences
import com.pandulapeter.campfire.presentation.mapper.toChordNotation
import com.pandulapeter.campfire.presentation.ui.chords.chordShapeInsertion
import com.pandulapeter.campfire.presentation.ui.tabs.emptyTabStaffFor
import com.pandulapeter.campfire.presentation.ui.chordProToolbar.toggleFormatting

/**
 * Writes [insertion] where it belongs: into the song's header when it describes the song, around the selection as markup
 * that is toggled when it formats it, at the caret otherwise.
 */
internal fun TextFieldState.insert(insertion: EditorInsertion) {
    val metadataName = insertion.metadataName
    val formatting = insertion.formatting
    val sectionEnd = if (insertion.isSongSection && selection.collapsed) ChordProSectionEnds.endAfter(text.toString(), selection.start) else null
    when {
        sectionEnd != null -> insertAfterSection(insertion, sectionEnd)
        formatting != null -> toggleFormatting(formatting)
        insertion.isWholeLine -> insertWholeLine(insertion.prefix)
        metadataName == null -> insertAtSelection(insertion)
        else -> insertIntoHeader(insertion, metadataName)
    }
}

/**
 * Writes [line], a directive that says all it has to (`{chorus}`), below the line the selection ends in, which is kept, or
 * on that line where it is empty: it has no second half to put after what is selected, and read only alone on its line, it
 * would be words beside any other.
 */
private fun TextFieldState.insertWholeLine(line: String) = edit {
    val text = originalText.toString()
    val caret = maxOf(selection.start, selection.end)
    val isOnEmptyLine = text.getOrNull(caret) == '\n' && (caret == 0 || text[caret - 1] == '\n')
    val insertion = if (isOnEmptyLine) ImageLines(offset = caret, text = line, caret = caret + line.length) else ownLinesInsertion(text, caret, line)
    insert(insertion.offset, insertion.text)
    selection = TextRange(insertion.caret)
}

private fun TextFieldState.insertAfterSection(insertion: EditorInsertion, sectionEnd: Int) = edit {
    val opening = "\n\n${insertion.emptyPrefix}"
    insert(sectionEnd, opening + insertion.emptySuffix)
    selection = TextRange(sectionEnd + opening.length)
}

/**
 * Writes a directive that describes the song into its header, wherever the caret happens to be at the time.
 *
 * ChordPro reads a `{title}` as the title of the song from anywhere in the file, so the one thing the caret cannot
 * decide here is where the directive goes: a title written into the middle of a verse is valid, invisible in the
 * rendered song, and nowhere near the rest of what the file says about itself. `:libs:chordpro` picks the line, keeping
 * the header in the order it lists metadata in and leaving one the user has arranged otherwise alone; the caret
 * follows it there, since a directive inserted from the toolbar is one the value is about to be typed into. A song
 * that already says what the button writes has that line's value selected instead, so the button is never out of
 * reach and the next keystroke rewrites it. What is selected is copied into the directive as its value, and left
 * where it is: it is the text that names the song (a pasted heading, a first line), which stays part of the song. A
 * tempo or a time signature the header already names is the one exception, see [ChordProHeader.insertChangeable].
 */
private fun TextFieldState.insertIntoHeader(insertion: EditorInsertion, metadataName: String) = edit {
    val start = minOf(selection.start, selection.end)
    val header = ChordProHeader.write(
        text = originalText.toString(),
        name = metadataName,
        caretOffset = start,
        prefix = insertion.prefix,
        suffix = insertion.suffix,
        value = originalText.substring(start, maxOf(selection.start, selection.end)),
    )
    replace(header.offset, header.offset + header.replacedLength, header.text)
    selection = TextRange(header.caretOffset, header.selectionEnd)
}

/**
 * What the Chord shape button needs besides the text and the instrument picked from its menu: the notation the field is
 * written in, and the player's own choices of shape (`UserPreferences.chordVoicings`), whose entry under the picked
 * instrument's id is the standard tuning's that the line is filled in from (see [chordShapeInsertion]).
 */
internal class EditorChordShapes(
    val notation: ChordNotation,
    val storedShapes: Map<String, Map<String, String>>,
)

/** The [EditorChordShapes] of a field written in [notation], with the player's choices of shape in [userPreferences]. */
@Composable
internal fun rememberEditorChordShapes(userPreferences: UserPreferences?, notation: UserPreferences.Notation) = remember(userPreferences, notation) {
    EditorChordShapes(notation = notation.toChordNotation(), storedShapes = userPreferences?.chordVoicings.orEmpty())
}

/**
 * The empty staff the Tab button writes for the instrument the editor writes for (see `EditorToolbar`'s `tabStaff`), in
 * standard tuning, the player's own instrument's (from [userPreferences]) for none, its strings named in [notation].
 */
@Composable
internal fun rememberTabStaff(userPreferences: UserPreferences?, notation: UserPreferences.Notation) = remember(userPreferences, notation) {
    val instrument = userPreferences?.instrument ?: UserPreferences.Instrument.GUITAR
    { tabInstrument: UserPreferences.Instrument? -> emptyTabStaffFor(tabInstrument, instrument, notation.toChordNotation()) }
}

internal fun TextFieldState.insertChordShape(chordShapes: EditorChordShapes, instrument: ChordInstrument) = edit {
    val insertion = chordShapeInsertion(
        text = originalText.toString(),
        caret = minOf(selection.start, selection.end),
        notation = chordShapes.notation,
        instrument = instrument,
        storedShapes = chordShapes.storedShapes[instrument.id].orEmpty(),
    )
    if (insertion.text.isNotEmpty()) insert(insertion.offset, insertion.text)
    selection = TextRange(insertion.selectionStart, insertion.selectionEnd)
}

/**
 * What the brackets around [caret] hold, without an annotation's star, or null where it stands in none. Brackets inside
 * brackets are no chord, so a Chord or Annotation button pressed there, or with a selection reaching into one, selects
 * what is written to be typed over instead.
 */
private fun bracketContentAt(text: String, caret: Int): TextRange? {
    val lineStart = text.lastIndexOf('\n', caret - 1) + 1
    val line = text.substring(lineStart, text.indexOf('\n', caret).takeIf { it >= 0 } ?: text.length)
    val bracket = ChordProDirectives.brackets(line).firstOrNull { caret - lineStart in it.range.first + 1..it.range.last } ?: return null
    val contentStart = lineStart + bracket.range.first + if (bracket.content.startsWith('*')) 2 else 1
    return TextRange(contentStart, lineStart + bracket.range.last)
}

/**
 * The selection from [start] to [end] as lines of their own are written around it: from the strokes of its first line on,
 * without those whose line is not selected with them, so that neither half comes between a line and its strokes.
 */
private fun wholeDrawnLinesOf(text: String, start: Int, end: Int): TextRange {
    val from = ChordProLyricMarks.ownLineOffset(text, start)
    if (start == end) return TextRange(from)
    val lastLineEnd = if (text[end - 1] == '\n') end - 1 else end
    val to = ChordProLyricMarks.ownLineOffset(text, lastLineEnd)
    return TextRange(from, if (to == lastLineEnd) end else maxOf(from, to))
}

/**
 * Puts the two halves of [insertion] around the selection, or around the caret when there is none.
 *
 * A directive only counts as one when nothing shares its line, so the halves grow a line break of their own where
 * the text on either side would otherwise run into them. Selected whole lines usually end in their last line break
 * (and a selection dragged up from below starts with the one before them), which a half that brings a line break of
 * its own would turn into a blank line inside the section, so such a break is moved out to the other side of it. An
 * insertion that [EditorInsertion.wrapsEachLine] writes its halves around each selected line instead.
 */
private fun TextFieldState.insertAtSelection(insertion: EditorInsertion) = edit {
    // A chord or an annotation is read within its line and never inside another bracket, so it goes around the first
    // line of a selection of several, and a press with either end of the selection inside a bracket selects what that
    // bracket holds instead, as with the caret there. A selection dragged up from below starts with the line break
    // before its first word, which is not the line it means.
    if (insertion.isOwnLine) {
        selection = wholeDrawnLinesOf(originalText.toString(), start = minOf(selection.start, selection.end), end = maxOf(selection.start, selection.end))
    } else {
        val text = originalText.toString()
        val selectionEnd = maxOf(selection.start, selection.end)
        val start = minOf(selection.start, selection.end).let { min -> (min until selectionEnd).firstOrNull { text[it] != '\n' } ?: min }
        val end = text.indexOf('\n', start).takeIf { it in start until selectionEnd } ?: selectionEnd
        (bracketContentAt(text, start) ?: bracketContentAt(text, end).takeIf { end > start })?.let { content ->
            selection = content
            return@edit
        }
        selection = TextRange(start, end)
    }
    val start = minOf(selection.start, selection.end)
    val end = maxOf(selection.start, selection.end)
    val text = originalText.substring(start, end)
    val prefix = if (text.isEmpty()) insertion.emptyPrefix else insertion.prefix
    val suffix = if (text.isEmpty()) insertion.emptySuffix else insertion.suffix
    val hasTrailingBreak = insertion.isOwnLine && suffix.startsWith('\n') && text.endsWith('\n')
    val withoutTrailingBreak = if (hasTrailingBreak) text.dropLast(1) else text
    val hasLeadingBreak = insertion.isOwnLine && prefix.endsWith('\n') && withoutTrailingBreak.startsWith('\n')
    val selectedLines = (if (hasLeadingBreak) withoutTrailingBreak.drop(1) else withoutTrailingBreak).let { lines ->
        // Words written into a directive are no line to be drawn on any more, and their strokes would fall to the next one.
        if (prefix.endsWith('\n')) lines else lines.split('\n').filterNot(ChordProLyricMarks::isStroke).joinToString("\n")
    }
    // A comment ends at its line's end, so several lines become one comment each; blank ones would only be empty ones.
    val selected = if (insertion.wrapsEachLine && '\n' in selectedLines) {
        selectedLines.split('\n').map(String::trim).filter(String::isNotEmpty).joinToString("$suffix\n$prefix")
    } else {
        selectedLines
    }
    val opening = when {
        hasLeadingBreak -> "\n$prefix"
        insertion.isOwnLine && start > 0 && originalText[start - 1] != '\n' -> "\n$prefix"
        else -> prefix
    }
    // What is left of a line only selected in part keeps the strokes, which stood above the whole of it.
    val strokesOfRest = if (prefix.endsWith('\n')) emptyList() else text.split('\n').dropLast(1).takeLastWhile(ChordProLyricMarks::isStroke)
    val closing = when {
        hasTrailingBreak -> "$suffix\n"
        insertion.isOwnLine && end < originalText.length && originalText[end] != '\n' -> "$suffix\n" + strokesOfRest.joinToString("") { "$it\n" }
        else -> suffix
    }
    delete(start, end)
    insert(start, opening + selected + closing)
    // With nothing selected the caret lands between the two halves, which is where the next thing typed belongs.
    selection = if (selected.isEmpty()) {
        TextRange(start + opening.length)
    } else {
        TextRange(start + opening.length, start + opening.length + selected.length)
    }
}
