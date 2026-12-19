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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProMetadata
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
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
     * The chart [text] holds as a text of its own, or null where it holds no grid with a line: the song's key (its
     * `{key}`, as [metadata], which the caller has already read of [text] in a summary or a parse, gives it, so that the
     * text is not read for it again), the `{tempo}` and `{time}` in force at its first grid, then every grid holding a line in the order
     * the text writes them, each as written (its label, and whatever stands among its lines, kept), after the `{tempo}`
     * and `{time}` lines standing between it and the grid before it, so that it plays at the tempo and in the meter it
     * did. Each is shown and plays the copy's own style (its `{x_campfire_hidden}` and style lines taken out);
     * a grid left open is closed. Nothing else is copied: no lyric, no `{x_campfire_over}`, no style of the song's own.
     * Its chords are never moved, and are named in the standard notation, as the key is: what tells that a grid's `B` is a
     * German B flat may stand in the lyrics left behind.
     */
    public fun chartOf(text: String, metadata: ChordProMetadata): String? {
        val lines = ChordProLines.splitLines(text)
        val scanned = ChordProLineScanner.read(lines).toList()
        val spans = GridEnvironmentSpan.spansOf(scanned)
        if (spans.isEmpty()) return null
        // Converting parses the whole text, several times the walk telling from its lines that nearly every file is
        // in the standard notation already and comes back as it is.
        if (ChordProNotation.isWrittenInStandard(text, scanned)) return standardChartOf(text, lines, scanned, spans, metadata)
        val standard = ChordProNotation.convertText(text, ChordNotation.STANDARD, ChordNotation.STANDARD)
        val standardLines = ChordProLines.splitLines(standard)
        val standardScanned = ChordProLineScanner.read(standardLines).toList()
        return standardChartOf(standard, standardLines, standardScanned, GridEnvironmentSpan.spansOf(standardScanned), metadata)
    }

    private fun standardChartOf(
        text: String,
        lines: List<String>,
        scanned: List<ChordProLineScanner.ScannedLine>,
        spans: List<GridEnvironmentSpan>,
        metadata: ChordProMetadata,
    ): String {
        val first = openingTimingOf(text, scanned, spans.first().environment, metadata)
        val timingLines = scanned.filter { it.environment == null && (it.directive?.name == ChordProVocabulary.TEMPO || it.directive?.name == ChordProVocabulary.TIME) }
        val written = mutableListOf<String>()
        metadata.key?.trim()?.takeIf { it.isNotEmpty() }?.let { written += "{${ChordProVocabulary.KEY}: $it}" }
        first.tempo?.let { written += "{${ChordProVocabulary.TEMPO}: $it}" }
        first.time?.let { written += "{${ChordProVocabulary.TIME}: $it}" }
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

    /**
     * The tempo and the time signature in force where the grid [environment] of [text] starts. A text writing each at
     * most once changes neither on the way, wherever the line stands (the parser takes a field's only line for the
     * song's own), so there they are the song's, as [metadata] gives them, and the text is not parsed: a caller walking
     * a whole library parses only the songs that change their tempo or their time signature.
     */
    private fun openingTimingOf(text: String, scanned: List<ChordProLineScanner.ScannedLine>, environment: Int, metadata: ChordProMetadata): ChordProBlock.Timing {
        val kinds = scanned.mapNotNull { line -> line.directive?.let(ChordProHeaderLayout::metadataKind) }
        val isWrittenOnce = kinds.count { it == ChordProVocabulary.TEMPO } <= 1 && kinds.count { it == ChordProVocabulary.TIME } <= 1
        val song = ChordProBlock.Timing(tempo = metadata.tempo, time = metadata.time)
        return if (isWrittenOnce) song else ChordProGrids.timingAt(ChordProParser.parse(text), environment) ?: song
    }
}
