/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.songView

import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.delete
import androidx.compose.foundation.text.input.insert
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.PADDING
import com.pandulapeter.campfire.presentation.ui.songLayout.roomsAddedTo

/**
 * The words of a field ([LyricLineField]) drawn as [line], the line they are, padded by [padOf] and formatted to read on
 * [background]: the characters before [wordsStart] left out, the rooms of its pictures put in whole, then each character the
 * padding adds put in where it stands, and each space it makes non-breaking replaced, one at a time, so that the field maps
 * a place in the words to its place in the drawing (a place at a piece's end before the padding closing it) and back. The
 * rooms go first since they are spaces too, which a space written after a picture could be taken for.
 *
 * The drawing follows the field's own text and the line its edit wrote, so [line] has to be that line already as the edit
 * is committed. A touch keyboard is shown the drawing and counts in it, but is told of it only at the field's edits: a
 * drawing changed by a later recomposition leaves it counting in the one before, and what it then writes by its offsets
 * (a suggestion picked, the word before the caret taken up again) lands beside the place it was for. What changes the
 * drawing with no edit still does that (the text size, the notation, a chord moved or renamed on the line typed into),
 * and no edit made for it would help, since the field maps its value before and after one through the same new drawing.
 */
internal class PaddedWords(
    private val line: () -> ChordProLine.Lyrics,
    private val padOf: () -> (ChordProLine.Lyrics) -> PaddedLine,
    private val background: () -> Color,
    private val wordsStart: Int,
) : OutputTransformation {

    /** The last line drawn, since the field draws its value before and after each edit. */
    private var last: Drawn? = null

    override fun TextFieldBuffer.transformOutput() {
        val line = line()
        // Read however the words turn out, so that the field draws again as any of them changes.
        val drawn = drawnOf(line, padOf(), background())
        delete(0, wordsStart.coerceAtMost(length))
        // The value before the edit, which the line is no longer of, is drawn unpadded.
        if (asCharSequence().toString() != line.text) return
        drawn.roomed.roomsAddedTo(line).forEach { (start, room) -> insert(start, room) }
        var at = 0
        var written = 0
        drawn.text.text.forEach { character ->
            val original = drawn.roomed.text.getOrNull(written)
            if (original != null && (character == original || character == PADDING && original.isWhitespace())) {
                if (character != original) replace(at, at + 1, character.toString())
                written++
            } else {
                insert(at, character.toString())
            }
            at++
        }
        drawn.text.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
    }

    private fun drawnOf(line: ChordProLine.Lyrics, padOf: (ChordProLine.Lyrics) -> PaddedLine, background: Color): Drawn {
        last?.takeIf { it.line == line && it.padOf === padOf && it.background == background }?.let { return it }
        val padded = padOf(line)
        val text = formattedText(padded.padded.text, padded.padded.formatting, background)
        return Drawn(line, padOf, background, padded.roomed, text).also { last = it }
    }

    private class Drawn(
        val line: ChordProLine.Lyrics,
        val padOf: (ChordProLine.Lyrics) -> PaddedLine,
        val background: Color,
        val roomed: ChordProLine.Lyrics,
        val text: AnnotatedString,
    )
}
