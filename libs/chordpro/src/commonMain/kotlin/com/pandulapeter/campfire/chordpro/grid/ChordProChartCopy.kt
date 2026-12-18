/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.grid

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.chords.ChordNotation
import com.pandulapeter.campfire.chordpro.chords.ChordProNotation
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/** A song's chart copied out of it: its grids, with what they are played at and in, and nothing else of the song. */
public object ChordProChartCopy {

    /**
     * Whether [text] may hold a grid, found by a case-blind search for the directives opening one, so that a caller walking
     * many files reads [chartOf] only for those that may.
     */
    public fun mayHoldGrid(text: String): Boolean = ChordProVocabulary.mayHold(text, "start_of_grid") || ChordProVocabulary.mayHold(text, "{sog")

    /**
     * The chart [text] holds as a text of its own, or null where it holds no grid with a line: the song's [key] (its
     * `{key}`, as the summary the caller has already read gives it, so that the text is not read for it again), the `{tempo}` and `{time}` in force at its first grid, then every grid holding a line in the order
     * the text writes them, each as written (its label, and whatever stands among its lines, kept), after the `{tempo}`
     * and `{time}` lines standing between it and the grid before it, so that it plays at the tempo and in the meter it
     * did. Each is shown and plays the copy's own style (its `{x_campfire_hidden}` and style lines taken out);
     * a grid left open is closed. Nothing else is copied: no lyric, no `{x_campfire_over}`, no style of the song's own.
     * Its chords are never moved, and are named in the standard notation, as [key] is: what tells that a grid's `B` is a
     * German B flat may stand in the lyrics left behind.
     */
    public fun chartOf(text: String, key: String?): String? =
        if (GridEnvironmentSpan.spansOf(text).isEmpty()) null else standardChartOf(ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.STANDARD), key)

    private fun standardChartOf(text: String, key: String?): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        val lines = ChordProLines.splitLines(text)
        // Only the first grid's timing is copied, so only its bars are read, not every grid's.
        val first = ChordProGrids.gridOf(ChordProParser.parse(text), spans.first().environment)
        val timingLines = ChordProLineScanner.read(text)
            .filter { it.environment == null && (it.directive?.name == ChordProVocabulary.TEMPO || it.directive?.name == ChordProVocabulary.TIME) }
            .toList()
        val written = mutableListOf<String>()
        key?.trim()?.takeIf { it.isNotEmpty() }?.let { written += "{${ChordProVocabulary.KEY}: $it}" }
        first?.tempo?.let { written += "{${ChordProVocabulary.TEMPO}: $it}" }
        first?.time?.let { written += "{${ChordProVocabulary.TIME}: $it}" }
        var previousEnd = Int.MAX_VALUE
        spans.forEach { span ->
            if (written.isNotEmpty()) written += ""
            timingLines.filter { it.index > previousEnd && it.index < span.start }.forEach { written += it.writtenLines }
            val dropped = span.directives.filter { StyleLines.isStyleLine(it) || GridSectionHiding.isHidingLine(it) }
                .flatMap { it.index until it.index + it.writtenLines.size }
                .toSet()
            written += (span.start..span.end).filter { it !in dropped }.map(lines::get)
            if (!span.isClosed) written += "{end_of_grid}"
            previousEnd = span.end
        }
        return written.joinToString(separator = "\n", postfix = "\n")
    }
}
