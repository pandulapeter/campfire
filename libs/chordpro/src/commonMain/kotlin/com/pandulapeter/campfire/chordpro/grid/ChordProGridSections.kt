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

import com.pandulapeter.campfire.chordpro.backing.BackingNormalization
import com.pandulapeter.campfire.chordpro.backing.StyleLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.GridShapes
import kotlin.math.abs

/**
 * A text's grids as the named sections of a chart, read and edited: each a standard labelled `{start_of_grid}`, its
 * repeats the grid's own signs, so a chart written here is what every ChordPro app draws, and what the song view draws
 * and plays. Every edit keeps every line it does not touch, and making it again changes nothing where it is a setting
 * (a label, the passes); one naming no such section gives the text back.
 */
public object ChordProGridSections {

    /** The most passes [withPasses] writes, as the playback caps a count far above it. */
    public const val MAX_PASSES: Int = 8

    private const val END_OF_GRID = "{end_of_grid}"
    private const val START_OF_GRID = "start_of_grid"
    private const val BAR_LINE = "|"

    /** Every grid of [text] holding a line, in the order it writes them. */
    public fun sectionsOf(text: String): List<GridSection> = sectionsOf(ChordProTextReading(text))

    /** [sectionsOf] for the text [reading] read. */
    public fun sectionsOf(reading: ChordProTextReading): List<GridSection> = reading.gridSpans.map { span ->
        val edit = GridEdit(reading.text, span.lines)
        GridSection(
            environment = span.environment,
            label = GridShapes.labelOf(span.directiveValue),
            bars = ChordProGridWriter.barsOf(edit),
            passes = GridSectionPasses.passesOf(edit.written),
            styleName = GridSectionStyles.styleOf(span),
            isHidden = GridSectionHiding.isHidden(span),
            selector = ChordProConditionals.selectorOn("{${span.directiveName}}"),
        )
    }

    /** The index of the line of [text] the grid [environment] starts on, its `{start_of_grid}`; null for no such grid. */
    public fun startLineOf(text: String, environment: Int): Int? = spanOf(text, environment)?.start

    /**
     * The style each grid of [text] holding a line names ([GridSection.style]), by its environment, read without its
     * bars: what a player needs to arrange each section in its own.
     */
    public fun stylesOf(text: String): List<String?> = stylesOf(ChordProTextReading(text))

    /** [stylesOf] for the text [reading] read. */
    public fun stylesOf(reading: ChordProTextReading): List<String?> = reading.gridSpans.map(GridSectionStyles::styleOf)

    /**
     * [text] with the grid [environment] named [label], or named nothing where that is null or blank. Every lyric section
     * plays what it played before ([ChordProSungSections.withPlaysKept]): one sung over it, by a directive or by its old
     * label, under the name it is found by now, where it has one.
     */
    public fun withLabel(text: String, environment: Int, label: String?): String {
        val span = spanOf(text, environment) ?: return text
        val lines = ChordProLines.splitLines(text).toMutableList()
        val directive = GridSectionLabels.directiveOf(span.directiveName, span.directiveValue, label)
        lines.subList(span.start, span.start + span.startLineCount).apply { clear() }.add(directive)
        val labelled = ChordProLines.joinLines(lines, text)
        return ChordProSungSections.withPlaysKept(text, labelled)
    }

    /**
     * [text] with the grid [environment] playing [styleName] (a style's name or a built-in's id, written as a style's name is
     * written), a `{x_campfire_style}` line inside it, the first after its start line ([GridSectionStyles]); or naming
     * none where that is null or blank, its style lines taken out, when it plays the song's style. The style goes
     * wherever the section's lines go: a duplicate plays it too, a move takes it along.
     */
    public fun withSectionStyle(text: String, environment: Int, styleName: String?): String {
        val span = spanOf(text, environment) ?: return text
        val wanted = styleName?.let(BackingNormalization::name)?.takeIf { it.isNotEmpty() }
        if (GridSectionStyles.styleOf(span) == wanted && span.directives.count(StyleLines::isStyleLine) <= 1) return text
        return GridSectionStyles.withSectionStyle(text, span, wanted)
    }

    /**
     * [text] with the grid [environment] hidden (an `{x_campfire_hidden}` line inside it, after its start line and its
     * style line, [GridSection.isHidden]), or shown, every such line taken out; the line going wherever the section's
     * lines go, as a style line does.
     */
    public fun withHidden(text: String, environment: Int, isHidden: Boolean): String {
        val span = spanOf(text, environment) ?: return text
        return GridSectionHiding.withHidden(text, span, isHidden)
    }

    /**
     * [text] with the grid [environment] playing [passes] times (1 to [MAX_PASSES]) by repeat signs around it; unchanged
     * where it writes repeats of its own ([GridSection.passes] is null).
     */
    public fun withPasses(text: String, environment: Int, passes: Int): String =
        GridSectionPasses.withPasses(text, environment, passes.coerceIn(1, MAX_PASSES))

    /**
     * [text] with a bar of [cells] ([GridLaneBar.cells]) after the last bar of the grid [environment]: on its last row
     * while that holds fewer bars than a row holds ([ChordProGridRowBreaks]), else on a new row of its own, so that a
     * chart grows as a chart is written. A repeat around the whole section takes the new row in.
     */
    public fun withBarAppended(text: String, environment: Int, cells: List<List<String>>): String {
        val span = spanOf(text, environment) ?: return text
        val edit = GridEdit(text, span.lines)
        val chordLines = edit.written.indices.filter(edit::isChordLine)
        if (chordLines.isEmpty()) return text
        val last = chordLines.last()
        val rowBars = ChordProGridRowBreaks.barsPerRowOf(span.directiveValue)
        val onLastRow = edit.written[last].bars.size
        if (onLastRow < rowBars) return ChordProGridWriter.withBarAdded(text, environment, last, onLastRow, cells)
        val passes = GridSectionPasses.passesOf(edit.written)
        val unrepeated = if (passes != null && passes > 1) GridSectionPasses.withPasses(text, environment, 1) else text
        val lastLine = GridEdit(unrepeated, environment).lines.last()
        val lines = ChordProLines.inserted(ChordProLines.splitLines(unrepeated), lastLine.index + lastLine.writtenLineCount, listOf(rowOf(listOf(cells))))
        val added = ChordProLines.joinLines(lines, unrepeated)
        return if (passes != null && passes > 1) GridSectionPasses.withPasses(added, environment, passes) else added
    }

    /**
     * [text] with a new section named [label] of [bars] (each a bar's cells, at least one), [ChordProGridRowBreaks.ROW_BARS]
     * to a row, after the grid [after], or after the last grid where that is null, or at the end of a text with none; a
     * blank line before it. A grid standing inside a section of the song (`{start_of_chorus}`) is followed by the section's end, so the new one
     * goes after that, never inside the chorus; at the text's end, after an end written for a section never closed.
     */
    public fun withSectionAdded(text: String, after: Int?, label: String?, bars: List<List<List<String>>>): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        val anchor = if (after == null) spans.lastOrNull() else spans.getOrNull(after) ?: return text
        val lines = ChordProLines.splitLines(text)
        val place = anchor?.let { GridSectionPlaces.after(text, it) }
        val block = listOfNotNull(place?.closing) + listOf("") + blockOf(NewGridSection(label, bars))
        return ChordProLines.joinLines(ChordProLines.inserted(lines, place?.line ?: lines.size, block), text)
    }

    /**
     * [text] with a new section as [withSectionAdded] writes one, before the grid [before]: above the `{tempo}` and
     * `{time}` lines that are that grid's own ([ChordProSectionTimings]), never inside a section of the song, a blank line
     * on either side. It writes no tempo or time signature, playing in those in force where it lands (the song's, where it
     * comes to open the body), and every other section keeps playing in its own. Unchanged where there is no such grid.
     */
    public fun withSectionAddedBefore(text: String, before: Int, label: String?, bars: List<List<List<String>>>): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        val span = spans.getOrNull(before) ?: return text
        val start = ChordProSectionTimings.blockStartOf(ChordProLines.splitLines(text), span)
        val added = withChartInserted(text, start, listOf(NewGridSection(label, bars)))
        val origins = spans.indices.flatMap { if (it == before) listOf(null, it) else listOf(it) }
        return ChordProSectionTimings.withTimingsKept(text, added, origins)
    }

    /**
     * The line a chart written for a song goes above ([withChartInserted]): the song's first section, the first line of
     * its body (lyrics, an environment's start, or a directive that makes a block), or past the end of one with none.
     */
    public fun chartLineOf(text: String): Int = ChordProHeaderLayout.bodyStartIndex(ChordProLines.splitLines(text))

    /**
     * [text] with [sections], each a grid as [withSectionAdded] writes one, a blank line between them, inserted before the
     * line [line] (held to the text's lines), or before the start of the section or grid that line stands in, so that a
     * chart never lands inside one; a blank line kept on either side where the text has none there. Unchanged for none.
     */
    public fun withChartInserted(text: String, line: Int, sections: List<NewGridSection>): String {
        if (sections.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val at = GridSectionPlaces.before(text, line.coerceIn(0, lines.size))
        val chart = sections.flatMapIndexed { index, section -> listOfNotNull("".takeIf { index > 0 }) + blockOf(section) }
        val before = listOfNotNull("".takeIf { at > 0 && lines[at - 1].isNotBlank() })
        val after = listOfNotNull("".takeIf { at < lines.size && lines[at].isNotBlank() })
        return ChordProLines.joinLines(ChordProLines.inserted(lines, at, before + chart + after), text)
    }

    /** The lines [section] is written as, as [withSectionAdded] writes it, for a caller that puts them where it decides. */
    public fun linesOf(section: NewGridSection): List<String> = blockOf(section)

    private fun blockOf(section: NewGridSection) = listOfNotNull(
        GridSectionLabels.directiveOf(START_OF_GRID, null, section.label),
        GridSectionHiding.LINE.takeIf { section.isHidden },
    ) + section.bars.ifEmpty { listOf(emptyList()) }.chunked(ChordProGridRowBreaks.ROW_BARS).map(::rowOf) + END_OF_GRID

    /**
     * [text] with a copy of the grid [environment] right after it, a blank line between them, the `{tempo}` and `{time}`
     * standing directly before it copied with it ([ChordProSectionTimings]).
     */
    public fun withSectionDuplicated(text: String, environment: Int): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        val span = spans.getOrNull(environment) ?: return text
        val written = ChordProLines.splitLines(text)
        val copy = written.subList(ChordProSectionTimings.blockStartOf(written, span), span.end + 1)
        val lines = ChordProLines.inserted(written, span.end + 1, listOf("") + copy)
        val origins = spans.indices.flatMap { if (it == environment) listOf(it, it) else listOf(it) }
        return ChordProSectionTimings.withTimingsKept(text, ChordProLines.joinLines(lines, text), origins)
    }

    /**
     * [text] with the grid [environment] moved [offset] places (-1 before the one before it, 2 after the two after it),
     * the grids it passes each moving one place back towards where it stood: a move is one swap with a neighbour at a
     * time, so whatever stands between two grids (a blank line, a verse's lyrics) stays where it is. Each takes the
     * `{tempo}` and `{time}` standing directly before it along, every section playing in the tempo and time signature it
     * did ([ChordProSectionTimings]). Unchanged where there is no grid that far.
     */
    public fun withSectionMoved(text: String, environment: Int, offset: Int): String {
        val count = GridEnvironmentSpan.spansOf(text).size
        if (offset == 0 || environment !in 0 until count || environment + offset !in 0 until count) return text
        val step = if (offset > 0) 1 else -1
        var moved = text
        var at = environment
        repeat(abs(offset)) {
            moved = withNeighbourSwapped(moved, at, step)
            at += step
        }
        val origins = (0 until count).toMutableList().apply { add(environment + offset, removeAt(environment)) }
        return ChordProSectionTimings.withTimingsKept(text, moved, origins)
    }

    private fun withNeighbourSwapped(text: String, environment: Int, step: Int): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        val moved = spans[environment]
        val other = spans[environment + step]
        val (first, second) = if (moved.start < other.start) moved to other else other to moved
        val lines = ChordProContinuations.endedAt(ChordProLines.splitLines(text), second.end)
        val firstStart = ChordProSectionTimings.blockStartOf(lines, first)
        val secondStart = ChordProSectionTimings.blockStartOf(lines, second)
        val swapped = lines.subList(0, firstStart) + blockOf(lines, second, secondStart) +
            lines.subList(first.end + 1, secondStart) + blockOf(lines, first, firstStart) + lines.subList(second.end + 1, lines.size)
        return ChordProLines.joinLines(swapped, text)
    }

    /**
     * The lines of [span] from [start] (its own `{tempo}` and `{time}` lines among them), closed by an `{end_of_grid}`
     * where it was left open: placed before other lines, an open grid would take them in as its own.
     */
    private fun blockOf(lines: List<String>, span: GridEnvironmentSpan, start: Int) =
        lines.subList(start, span.end + 1) + listOfNotNull(END_OF_GRID.takeUnless { span.isClosed })

    /**
     * [text] without the grid [environment], and without the blank line before it where there is one (else the one after
     * it), so that no two blank lines are left nor one where the grid stood; never its last grid, since a
     * chart with no section would be no chart. A lyric section sung over it is no longer sung over anything. The
     * `{tempo}` and `{time}` standing directly before it go with it, every other section playing in the tempo and time
     * signature it did ([ChordProSectionTimings]).
     */
    public fun withSectionRemoved(text: String, environment: Int): String {
        val spans = GridEnvironmentSpan.spansOf(text)
        if (spans.size <= 1 || environment !in spans.indices) return text
        val unsung = ChordProSungSections.withoutDirectivesFollowing(text, environment)
        val removed = withGridRemoved(unsung, if (unsung == text) spans else GridEnvironmentSpan.spansOf(unsung), environment)
        return ChordProSectionTimings.withTimingsKept(unsung, removed, spans.indices.filter { it != environment })
    }

    private fun withGridRemoved(text: String, spans: List<GridEnvironmentSpan>, environment: Int): String {
        val span = spans[environment]
        val lines = ChordProLines.splitLines(text)
        val start = ChordProSectionTimings.blockStartOf(lines, span)
        val blankBefore = start > 0 && lines[start - 1].isBlank()
        val blankAfter = !blankBefore && lines.getOrNull(span.end + 1)?.isBlank() == true
        val from = if (blankBefore) start - 1 else start
        val to = if (blankAfter) span.end + 1 else span.end
        return ChordProLines.joinLines(lines.subList(0, from) + lines.subList(to + 1, lines.size), text)
    }

    private fun spanOf(text: String, environment: Int) = GridEnvironmentSpan.spansOf(text).getOrNull(environment)

    private fun rowOf(bars: List<List<List<String>>>) = bars.joinToString(" $BAR_LINE ", prefix = "$BAR_LINE ", postfix = " $BAR_LINE") { cells ->
        cells.ifEmpty { listOf(emptyList()) }.joinToString(" ", transform = ChordProGridWriter::wordOf)
    }
}
