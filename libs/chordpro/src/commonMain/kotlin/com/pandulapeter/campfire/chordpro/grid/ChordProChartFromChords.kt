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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary

/**
 * Chart from chords: a song's chords over its lyrics made into a chart of labelled grids, a section of the chart for each
 * section sung, a row for each line sung. The chords are taken as written, in order, a chord written again on the next
 * line kept as a bar of its own, never merged with the one before, since the line it starts is where a player looks for
 * it; annotations and a chord row's marks (`x2`, `|`) are no chords. Lyrics lines only: a grid or a tab already says its
 * bars.
 */
public object ChordProChartFromChords {

    /**
     * The sections of [song] in the order they are sung, each with the chords of its lines that have any: a recalled
     * chorus as the chorus it repeats, under the recall's label where it has one, and the rest of a section something cut
     * in two as part of it. A section with no chord is left out, having nothing to chart.
     */
    public fun sungSectionsOf(song: ChordProSong): List<SungSection> {
        val sections = mutableListOf<SungSection>()
        song.blocks.forEach { block ->
            when (block) {
                is ChordProBlock.Section -> {
                    val last = sections.lastOrNull()
                    if (block.isContinuation && last != null && !last.isRecall) {
                        sections[sections.lastIndex] = last.copy(lines = last.lines + chordLinesOf(block))
                    } else {
                        sections += SungSection(type = block.type, label = block.label, isRecall = false, lines = chordLinesOf(block))
                    }
                }
                is ChordProBlock.ChorusRecall -> {
                    val recalled = block.blocks.filterIsInstance<ChordProBlock.Section>()
                    if (recalled.isNotEmpty()) {
                        sections += SungSection(
                            type = SectionType.Chorus,
                            label = block.label ?: recalled.first().label,
                            isRecall = true,
                            lines = recalled.flatMap(::chordLinesOf),
                        )
                    }
                }
                else -> Unit
            }
        }
        return sections.filter { it.lines.isNotEmpty() }
    }

    /** The chords of each line of [section], every chord [barsPerChord] bars long (at least one). */
    public fun chordsOf(section: SungSection, barsPerChord: Int): List<List<ChartChord>> =
        section.lines.map { line -> line.map { ChartChord(name = it, bars = barsPerChord.coerceAtLeast(1)) } }

    /**
     * The section of a chart named [label] whose rows are [lines], each chord its bars (the chord written in each, so that
     * every bar reads alone); a line of no bar takes no row.
     */
    public fun sectionOf(label: String?, lines: List<List<ChartChord>>): NewGridSection {
        val rows = lines.map { line -> line.flatMap { chord -> List(chord.bars.coerceAtLeast(0)) { listOf(listOf(chord.name)) } } }
            .filter { it.isNotEmpty() }
        return NewGridSection(label = label, bars = rows.flatten(), rows = rows.map { it.size })
    }

    /**
     * The section of [text] the caret at [offset] stands in, read as [sungSectionsOf] reads one, and the line its chart
     * goes before (the one after it), or null where it stands in none or one with no chord: an environment that is a
     * section of the song (a grid, a tab, or notation inside it being part of it, one never closed running to the
     * text's end), else the paragraph of lines it stands in, blank lines and environments ending it.
     */
    public fun sectionAt(text: String, offset: Int): SectionAt? {
        val lines = ChordProLines.splitLines(text)
        if (lines.isEmpty()) return null
        val starts = ChordProLines.lineStartOffsets(text)
        val caretLine = (starts.indexOfLast { it <= offset.coerceIn(0, text.length) }).coerceIn(0, lines.lastIndex)
        val span = spanAt(lines, caretLine) ?: return null
        val sung = sungSectionsOf(ChordProParser.parse(lines.subList(span.first, span.last + 1).joinToString("\n")))
        val first = sung.firstOrNull() ?: return null
        return SectionAt(section = first.copy(lines = sung.flatMap { it.lines }), line = span.last + 1)
    }

    private fun chordLinesOf(section: ChordProBlock.Section) = chordLinesOf(section.lines)

    /** The chords of each of [lines] that has any, as written, annotations and a chord row's marks left out. */
    internal fun chordLinesOf(lines: List<ChordProLine>) = lines.mapNotNull { line ->
        (line as? ChordProLine.Lyrics)?.chords?.filterNot { it.isAnnotation }?.map { it.name }?.takeIf { it.isNotEmpty() }
    }

    /** The lines of the section [caretLine] stands in, see [sectionAt]. */
    private fun spanAt(lines: List<String>, caretLine: Int): IntRange? {
        var sectionStart: Int? = null
        val isInSection = BooleanArray(lines.size)
        for (line in ChordProLineScanner.scan(lines)) {
            val name = line.directive?.name?.takeUnless { line.isSourceComment }
            val started = name?.let(ChordProEnvironments::startOfEnvironment)?.lowercase()?.takeIf(::isSection)
            val ended = name?.let(ChordProEnvironments::endOfEnvironment)?.lowercase()?.takeIf(::isSection)
            when {
                started != null -> sectionStart = line.index
                ended != null && sectionStart != null -> {
                    val start = sectionStart
                    if (caretLine in start..line.index) return start..line.index
                    for (index in start..line.index) isInSection[index] = true
                    sectionStart = null
                }
            }
        }
        sectionStart?.let { start -> if (caretLine >= start) return start..lines.lastIndex }
        if (lines[caretLine].isBlank() || isInSection[caretLine]) return null
        fun isParagraph(index: Int) = lines[index].isNotBlank() && !isInSection[index]
        var first = caretLine
        while (first > 0 && isParagraph(first - 1)) first--
        var last = caretLine
        while (last < lines.lastIndex && isParagraph(last + 1)) last++
        return first..last
    }

    private fun isSection(environment: String) =
        environment != ChordProVocabulary.GRID && environment != ChordProVocabulary.TAB && environment !in ChordProEnvironments.delegateEnvironments

    /** The section [sectionAt] found, and the line its chart goes before. */
    public data class SectionAt(val section: SungSection, val line: Int)
}
