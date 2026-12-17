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
 * section sung, its bars written as every grid's are ([ChordProGridRowBreaks]). The chords are taken as written, in order, a chord written again on the next
 * line kept as a bar of its own, never merged with the one before, since the line it starts is where a player looks for
 * it; annotations and a chord row's marks (`x2`, `|`) are no chords. Lyrics lines only: a grid or a tab already says its
 * bars.
 *
 * How long each chord lasts is one rule, Campfire's only default ([beatsOf]): a bar a chord, a line of more than
 * [MAX_WHOLE_BAR_CHORDS] half a bar each (a beat where the bar has no half), each line's bars then made up to 2, 4, or 8
 * by lengthening its last chord, so that a line reads as the phrase it is sung as. A beat is the caller's (in 6/8 a dotted
 * quarter, two to the bar), as this module knows no meter.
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

    /**
     * The section of a chart named [label] of [lines], each a lyric line's chords as written, every chord lasting what
     * [beatsOf] gives it in bars of [beatsPerBar] beats, each line starting a bar; a line of no chord takes no bar.
     */
    public fun sectionOf(label: String?, lines: List<List<String>>, beatsPerBar: Int): NewGridSection {
        val perBar = beatsPerBar.coerceAtLeast(1)
        return sectionOfChords(label, lines.map { line -> line.zip(beatsOf(line.size, perBar)) { name, beats -> ChartChord(name, beats) } }, perBar)
    }

    /**
     * The beats each of a line's [chords] chords lasts in bars of [beatsPerBar] beats: a bar each, or half a bar each
     * (a beat where the bar has no half) past [MAX_WHOLE_BAR_CHORDS], the last one lengthened until the line fills 2, 4,
     * or 8 bars, or a multiple of 8 where it is longer still. A line is rarely sung over a single bar, so even a line of
     * one chord is two.
     */
    internal fun beatsOf(chords: Int, beatsPerBar: Int): List<Int> {
        if (chords <= 0) return emptyList()
        val each = when {
            chords <= MAX_WHOLE_BAR_CHORDS -> beatsPerBar
            beatsPerBar % 2 == 0 -> beatsPerBar / 2
            else -> 1
        }
        val total = each * chords
        val bars = LINE_BARS.firstOrNull { it * beatsPerBar >= total }
            ?: ((total + beatsPerBar * LINE_BARS.last() - 1) / (beatsPerBar * LINE_BARS.last()) * LINE_BARS.last())
        return List(chords) { index -> if (index == chords - 1) each + bars * beatsPerBar - total else each }
    }

    /**
     * The section of a chart named [label] of [lines], their chords packed into bars of [beatsPerBar] beats ([barsOf]),
     * each line starting a bar; a line of no beat takes no bar.
     */
    internal fun sectionOfChords(label: String?, lines: List<List<ChartChord>>, beatsPerBar: Int): NewGridSection =
        NewGridSection(label = label, bars = lines.flatMap { barsOf(it, beatsPerBar.coerceAtLeast(1)) })

    /**
     * The bars of a line of [chords], each [beatsPerBar] beats long, its last chord lasting to the end of its bar. A chord
     * is written in every bar it sounds in, so that every bar reads alone. A bar whose chords last alike is a cell of each
     * (`| C |`, `| C G |`); any other is a cell of each beat, a chord held over the beats after its own (`| C . . G |`), so
     * that no bar holds fewer cells than beats with a chord held over several of them, which the backing would read as a
     * bar cut short.
     */
    internal fun barsOf(chords: List<ChartChord>, beatsPerBar: Int): List<List<List<String>>> {
        val sounding = chords.filter { it.beats > 0 }
        val total = sounding.sumOf { it.beats }
        if (total == 0) return emptyList()
        val filled = (total + beatsPerBar - 1) / beatsPerBar * beatsPerBar
        // Each beat of the line, the chord sounding on it and whether it is struck there.
        val beats = sounding.flatMapIndexed { index, chord ->
            val beats = if (index == sounding.lastIndex) chord.beats + filled - total else chord.beats
            List(beats) { beat -> chord.name to (beat == 0) }
        }
        return beats.chunked(beatsPerBar).map { bar ->
            val starts = bar.indices.filter { it == 0 || bar[it].second }
            val lengths = (starts + bar.size).zipWithNext { start, end -> end - start }
            if (lengths.distinct().size == 1) {
                starts.map { listOf(bar[it].first) }
            } else {
                bar.indices.map { if (it in starts) listOf(bar[it].first) else emptyList() }
            }
        }
    }

    /**
     * The section of [text] the caret at [offset] stands in, read as [sungSectionsOf] reads one, and the line its chart
     * goes before (the one after it), or null where it stands in none or one with no chord: an environment that is a
     * section of the song (a grid, a tab, or notation inside it being part of it, one never closed running to the
     * text's end), else the paragraph of lines it stands in, blank lines and environments ending it. Its chords are named as
     * the text names them, since they are written back into it: a German `H` renamed `B` would be read as a B flat there.
     */
    public fun sectionAt(text: String, offset: Int): SectionAt? {
        val lines = ChordProLines.splitLines(text)
        if (lines.isEmpty()) return null
        val starts = ChordProLines.lineStartOffsets(text)
        val caretLine = (starts.indexOfLast { it <= offset.coerceIn(0, text.length) }).coerceIn(0, lines.lastIndex)
        val span = spanAt(lines, caretLine) ?: return null
        val sung = sungSectionsOf(ChordProParser.parseAsWritten(lines.subList(span.first, span.last + 1).joinToString("\n")))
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

    /** The most chords a line holds at a bar each; a line of more is half a bar a chord. */
    private const val MAX_WHOLE_BAR_CHORDS = 4

    /** The bars a line fills, its last chord lengthened up to the first that holds it. */
    private val LINE_BARS = listOf(2, 4, 8)
}
