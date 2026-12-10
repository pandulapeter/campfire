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
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretDirectives.Kind
import com.pandulapeter.campfire.chordpro.edit.ChordProCaretWrites.Written
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.GridEnvironmentSpan
import com.pandulapeter.campfire.chordpro.grid.GridSectionHiding
import com.pandulapeter.campfire.chordpro.syntax.ChordProDirectives
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * What the editor's Shortcuts read and write of the section or grid a caret stands in, and of the song's own groove: the
 * `{x_campfire_backing}` line, a lyric section's `{x_campfire_over}`, the grid around the caret, and the meter a groove
 * named at the caret plays in.
 */
public object ChordProCaretSections {

    /**
     * The grid a caret stands in, from its start line to its end: where its start line begins ([startOffset]), whether it
     * is hidden, its [environment] (null for one holding no line, which numbers none), and its passes as the chart sets
     * them ([com.pandulapeter.campfire.chordpro.grid.GridSection.passes]: null where its repeats are written in its bars).
     */
    public data class CaretGrid(val startOffset: Int, val isHidden: Boolean, val environment: Int?, val passes: Int?)

    /**
     * [text] with the value of its `{x_campfire_backing}` line (either spelling, the first, one naming nothing too)
     * selected, else with an empty one added to the header ([ChordProHeader.insert]), the caret in its value.
     */
    public fun backingNamed(text: String): Written {
        val offsets = lineOffsetsOf(text)
        ChordProLineScanner.read(text).forEach { line ->
            if (line.isSourceComment || line.writtenLines.size != 1) return@forEach
            val directive = ChordProCaretDirectives.onLine(text, offsets[line.index])?.takeIf { it.kind == Kind.BACKING } ?: return@forEach
            val part = directive.part(null) ?: return@forEach
            return Written(text, part.start, part.end)
        }
        val insertion = ChordProHeader.insert(text, ChordProVocabulary.BACKING, prefix = "{${ChordProVocabulary.BACKING}: ", suffix = "}")
        return Written(text.replaceRange(insertion.offset, insertion.offset, insertion.text), insertion.caretOffset)
    }

    /**
     * [text] with the name of the `{x_campfire_over}` of the lyric section [caret] stands in selected, else with an empty
     * one written as its first line (after its start line, or heading a paragraph, as `ChordProSungSections` writes one),
     * the caret in its value; null where [caret] stands in no lyric section (one holding a grid line is none).
     */
    public fun sungOverStarted(text: String, caret: Int): Written? {
        val line = lineOf(text, caret)
        val (_, groups) = ChordProParser.readAsWritten(text)
        val lyric = ChordProSungSections.sectionsOf(text).filter { !it.isRecall }.map { it.section }.toSet()
        val index = groups.indices.firstOrNull { it in lyric && line in groups[it].firstLine..groups[it].endLine } ?: return null
        val group = groups[index]
        val offsets = lineOffsetsOf(text)
        val existing = (group.directiveLine ?: group.directiveLines.firstOrNull())?.let { offsets.getOrNull(it) }
        if (existing != null) {
            val directive = ChordProCaretDirectives.onLine(text, existing)
            val part = directive?.part(ChordProVocabulary.OVER_NAME) ?: directive?.part(null) ?: return Written(text, existing)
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
        return CaretGrid(lineOffsetsOf(text)[start.index], GridSectionHiding.isHidden(start.directive?.value), environment, passes)
    }

    /**
     * The meter (beats and unit) a groove named by the directive at [caret] plays in: the song's own for its
     * `{x_campfire_backing}`, the one in force at a grid's start line for its groove, and at the start line of the grid a
     * sung-over line names (else at the line itself) for its `backing`; null where none is written or the caret stands
     * on none of them.
     */
    public fun meterAt(text: String, caret: Int): Pair<Int, Int>? {
        val directive = ChordProCaretDirectives.at(text, caret) ?: return null
        return when (directive.kind) {
            Kind.BACKING -> ChordProTime.parse(ChordProParser.parseMetadata(text).time)
            Kind.GRID_START -> meterInForceAt(text, directive.line)
            Kind.SUNG_OVER -> {
                val named = (directive.part(ChordProVocabulary.OVER_NAME) ?: directive.part(null))?.let { text.substring(it.start, it.end).trim() }
                val environment = ChordProSungSections.gridNamesOf(text).entries.firstOrNull { it.value.equals(named, ignoreCase = true) }?.key
                val gridLine = environment?.let { GridEnvironmentSpan.spansOf(text).getOrNull(it)?.start }
                meterInForceAt(text, gridLine ?: directive.line)
            }
            else -> null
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
