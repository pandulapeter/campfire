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
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.presentation.ui.songLayout.roomsAddedTo

/**
 * What stands for each chord in the words of a field drawing them inline: a character of its own, so that the caret can
 * stand on either side of the chord and says by it where a letter typed goes. An invisible separator, which nobody
 * types, though a page's text may hold one.
 */
internal const val CHORD_STAND_IN = '\u2063'

/** The words of the line with [CHORD_STAND_IN] where each of its chords is. */
internal fun ChordProLine.Lyrics.withChordStandIns() = if (chords.isEmpty()) {
    text
} else {
    buildString {
        var start = 0
        chords.map { it.position.coerceIn(0, text.length) }.sorted().forEach { position ->
            append(text, start, position)
            append(CHORD_STAND_IN)
            start = position
        }
        append(text, start, text.length)
    }
}

/**
 * The words of a field ([LyricLineField]) with the chords of [line], the line they are, drawn among them as [drawnOf]
 * writes it: the characters before [wordsStart] left out, and each [CHORD_STAND_IN] replaced by its chord. It follows
 * the field's own edits alone, for the reason [PaddedWords] gives.
 */
internal class InlineWords(
    private val line: () -> ChordProLine.Lyrics,
    private val drawnOf: () -> (ChordProLine.Lyrics) -> InlineChordText,
    private val wordsStart: Int,
) : OutputTransformation {

    override fun TextFieldBuffer.transformOutput() {
        val line = line()
        // Read however the words turn out, so that the field draws again as any of them changes.
        val drawn = drawnOf()(line)
        delete(0, wordsStart.coerceAtMost(length))
        // The value before the edit, which the line is no longer of, is drawn without its chords.
        if (asCharSequence().toString() != line.withChordStandIns()) return
        // The line is drawn with the room of its pictures in it, which the pieces are counted with.
        drawn.line.roomsAddedTo(line).forEach { (start, room) -> insert(start + drawn.line.chords.count { it.position <= start }, room) }
        drawn.pieces.windowed(2).forEach { (before, after) -> replace(before.end, before.end + 1, drawn.text.text.substring(before.end, after.start)) }
        drawn.text.spanStyles.forEach { addStyle(it.item, it.start, it.end) }
    }
}
