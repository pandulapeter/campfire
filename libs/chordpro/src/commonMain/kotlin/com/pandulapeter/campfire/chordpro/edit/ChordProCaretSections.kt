/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.ChordProTime
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProPlays
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.GridFinder
import com.pandulapeter.campfire.chordpro.grid.GridEnvironmentSpan
import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup

/**
 * What the editor's Shortcuts read and write of the section or grid a caret stands in, and of the song's own groove: the
 * song's `{x_campfire_groove}` line, a lyric section's `{x_campfire_over}`, a grid's or a lyric section's groove line, the
 * grid around the caret, and the meter a groove named at the caret plays in.
 */
public object ChordProCaretSections {

    /**
     * The grid a caret stands in, from its start line to its end: where its start line begins ([startOffset]), whether it
     * is hidden, its [environment] (null for one holding no line, which numbers none), and its passes as the chart sets
     * them ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]: null where its repeats are written in its bars).
     */
    public data class CaretGrid(val startOffset: Int, val isHidden: Boolean, val environment: Int?, val passes: Int?)

    /** Whose a groove line is: the song's, a grid's, or a lyric section's, which its groove falls back to its grid's from. */
    public enum class GrooveScope { SONG, GRID, SECTION }

    /**
     * [text] with the value of the song's own groove line (the first, one naming nothing too) selected, else with an empty
     * one added to the header, before any `{x_campfire_over}` there, whose section it would head after it
     * ([ChordProBacking.songGrooveIndexIn]), the caret in its value.
     */
    public fun songGrooveNamed(text: String): Written {
        val offsets = lineOffsetsOf(text)
        val songLines = ChordProParser.readAsWritten(text, recordsGroups = false).songGrooveLines
        songLines.firstNotNullOfOrNull { line -> valueOfLine(text, offsets, line) }?.let { return it }
        return emptyGrooveLineAt(text, offsets, ChordProBacking.songGrooveIndexIn(ChordProLines.splitLines(text)))
    }

    /**
     * [text] with the value of the groove line of the grid or the lyric section [caret] stands in selected (its first),
     * else with an empty one written where its groove line goes (a grid's first line after its start line; a section's
     * directly after its `{x_campfire_over}`, else its first line), the caret in its value; null where [caret] stands in
     * neither.
     */
    public fun grooveNamed(text: String, caret: Int): Written? {
        val offsets = lineOffsetsOf(text)
        val grid = gridAt(text, caret)
        val at = if (grid != null) {
            val span = grid.environment?.let { GridEnvironmentSpan.spansOf(text).getOrNull(it) } ?: return null
            span.directives.firstOrNull { it.directive?.name == ChordProVocabulary.GROOVE }?.let { line -> return valueOfLine(text, offsets, line.index) }
            span.start + span.startLineCount
        } else {
            val group = lyricGroupAt(text, caret) ?: return null
            group.grooveLines.firstOrNull()?.let { line -> return valueOfLine(text, offsets, line) }
            (group.directiveLine ?: group.directiveLines.firstOrNull())?.plus(1) ?: if (group.isParagraph) group.startLine + 1 else group.insertAt
        }
        return emptyGrooveLineAt(text, offsets, at)
    }

    /** [text] with an empty groove line written before its written line [at] (at its end past the last), the caret in its value. */
    private fun emptyGrooveLineAt(text: String, offsets: List<Int>, at: Int): Written {
        val offset = offsets.getOrElse(at) { text.length }
        val opening = if (offset >= text.length && text.isNotEmpty() && !text.endsWith('\n')) "\n" else ""
        val written = "$opening{${ChordProVocabulary.GROOVE}: }" + if (opening.isEmpty()) "\n" else ""
        return Written(text.replaceRange(offset, offset, written), offset + opening.length + ChordProVocabulary.GROOVE.length + 3)
    }

    /** Whose the groove line on the written line [line] of [text] is, or null where it is none of these. */
    public fun grooveScopeOf(text: String, line: Int): GrooveScope? {
        val reading = ChordProParser.readAsWritten(text)
        return when {
            line in reading.songGrooveLines -> GrooveScope.SONG
            GridEnvironmentSpan.spansOf(text).any { span -> span.directives.any { it.index == line } } -> GrooveScope.GRID
            reading.groups.any { line in it.grooveLines } -> GrooveScope.SECTION
            else -> null
        }
    }

    /** The value of the directive on the written line [line] selected, or null where it is no directive of a [Kind]. */
    private fun valueOfLine(text: String, offsets: List<Int>, line: Int): Written? {
        val directive = offsets.getOrNull(line)?.let { ChordProCaretDirectives.onLine(text, it) } ?: return null
        val part = directive.part(null) ?: return null
        return Written(text, part.start, part.end)
    }

    /** The lyric section (no grid line, never a recall) [caret] stands in, from its first line to its last, or null. */
    private fun lyricGroupAt(text: String, caret: Int): SectionGroup? {
        val line = lineOf(text, caret)
        val groups = ChordProParser.readAsWritten(text).groups
        val lyric = ChordProSungSections.sectionsOf(text).filter { !it.isRecall }.map { it.section }.toSet()
        return groups.indices.firstOrNull { it in lyric && line in groups[it].firstLine..groups[it].endLine }?.let(groups::get)
    }

    /**
     * [text] with the name of the `{x_campfire_over}` of the lyric section [caret] stands in selected, else with an empty
     * one written as its first line (after its start line, or heading a paragraph, as `ChordProSungSections` writes one),
     * the caret in its value; null where [caret] stands in no lyric section (one holding a grid line is none).
     */
    public fun sungOverStarted(text: String, caret: Int): Written? {
        val group = lyricGroupAt(text, caret) ?: return null
        val offsets = lineOffsetsOf(text)
        val existing = (group.directiveLine ?: group.directiveLines.firstOrNull())?.let { offsets.getOrNull(it) }
        if (existing != null) {
            val directive = ChordProCaretDirectives.onLine(text, existing)
            val part = directive?.part(ChordProVocabulary.OVER_LABEL) ?: directive?.part(null) ?: return Written(text, existing)
            return Written(text, part.start, part.end)
        }
        val offset = offsets.getOrElse(group.insertAt) { text.length }
        val opening = if (offset >= text.length && text.isNotEmpty() && !text.endsWith('\n')) "\n" else ""
        val written = "$opening{${ChordProVocabulary.OVER}: }" + if (opening.isEmpty()) "\n" else ""
        return Written(text.replaceRange(offset, offset, written), offset + opening.length + ChordProVocabulary.OVER.length + 3)
    }

    /** The grid [caret] stands in, its start and end lines included, or null where it stands in none. */
    public fun gridAt(text: String, caret: Int): CaretGrid? {
        val line = lineOf(text, caret)
        var open: ChordProLineScanner.ScannedLine? = null
        var found: ChordProLineScanner.ScannedLine? = null
        for (scanned in ChordProLineScanner.read(text)) {
            if (scanned.index > line) break
            val directive = scanned.directive?.takeUnless { scanned.isSourceComment || ChordProDirectives.hasSelectorSuffix(it.name) } ?: continue
            val start = ChordProEnvironments.startOfEnvironment(directive.name)
            when {
                start != null -> open = scanned.takeIf { start.lowercase() == ChordProVocabulary.GRID }
                ChordProEnvironments.endOfEnvironment(directive.name) != null -> {
                    if (scanned.index == line) found = open
                    open = null
                }
            }
        }
        val start = found ?: open ?: return null
        val environment = GridEnvironmentSpan.spansOf(text).firstOrNull { it.start == start.index }?.environment
        val passes = environment?.let { ChordProGridSections.sectionsOf(text).firstOrNull { section -> section.environment == it }?.passes }
        val isHidden = GridEnvironmentSpan.spansOf(text).firstOrNull { it.start == start.index }?.let(GridSectionHiding::isHidden) == true
        return CaretGrid(lineOffsetsOf(text)[start.index], isHidden, environment, passes)
    }

    /**
     * The meter (beats and unit) the groove named by the groove line at [caret] plays in: the song's own for the song's,
     * the one in force at a grid's start line for its, and at the start line of the grid a lyric section is sung over
     * (else at the line itself) for a section's; null where none is written or the caret stands on no groove line.
     */
    public fun meterAt(text: String, caret: Int): Pair<Int, Int>? {
        val directive = ChordProCaretDirectives.at(text, caret)?.takeIf { it.kind == Kind.GROOVE } ?: return null
        val spans = GridEnvironmentSpan.spansOf(text)
        val reading = ChordProParser.readAsWritten(text)
        val gridLine = spans.firstOrNull { span -> span.directives.any { it.index == directive.line } }?.start ?: reading.groups
            .firstOrNull { directive.line in it.grooveLines }?.sungOver
            ?.let { sungOver -> GridFinder(reading.song).of(sungOver)?.environment }
            ?.let { spans.getOrNull(it)?.start }
        return when {
            gridLine != null -> meterInForceAt(text, gridLine)
            directive.line in reading.songGrooveLines -> ChordProTime.parse(reading.song.metadata.time)
            else -> meterInForceAt(text, directive.line)
        }
    }

    /** The meter the last readable `{time}` before the written line [line] names (the header's among them). */
    private fun meterInForceAt(text: String, line: Int): Pair<Int, Int>? = ChordProLineScanner.read(text)
        .takeWhile { it.index < line }
        .filter { !it.isSourceComment && it.directive?.name == ChordProVocabulary.TIME }
        .mapNotNull { ChordProTime.parse(it.directive?.value) }
        .lastOrNull()

    private fun lineOf(text: String, offset: Int): Int {
        var line = 0
        for (index in 0 until offset.coerceIn(0, text.length)) if (text[index] == '\n') line++
        return line
    }

    /** Where each written line of [text] starts, split at `\n` as the editor's field writes it. */
    private fun lineOffsetsOf(text: String): List<Int> = listOf(0) + text.indices.filter { text[it] == '\n' }.map { it + 1 }
}
