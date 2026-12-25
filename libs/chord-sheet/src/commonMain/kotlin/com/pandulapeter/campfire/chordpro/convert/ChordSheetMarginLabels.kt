/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.convert

import com.pandulapeter.campfire.chordpro.convert.PlacedLine.Companion.text

/**
 * Section labels printed in a column of their own left of the song, the way the ChordPro app prints a section's
 * `label` (`V1`, `Ch1`, `Br`, `A1`) on the first line of the section. A label is short, is no chord, and stands a gap
 * apart from the line it is printed on; it is one only where every line between the page's first and last label starts
 * right of all of them, so that a lyric or a chord row set against the left edge never loses its first word.
 * A proportional label far left of a monospace line arrives as a line of its own on that line's baseline, the PDF reader
 * taking the two apart as it does a page's controls beside a song, and is read as printed on that line.
 */
internal object ChordSheetMarginLabels {
    private const val MAX_LENGTH = 12

    /** A label's [spans] and the [rest] of the line it is printed on, empty where the rest is the next line. */
    private class Label(
        val spans: List<ChordSheet.Span>,
        val rest: List<ChordSheet.Span>,
        val start: Double,
        val end: Double,
        val contentStart: Double,
        val size: Double,
    ) {
        fun withoutRest() = Label(spans, emptyList(), start, end, contentStart, size)
    }

    /**
     * The page's lines with every margin label split off its line into one of its own, flagged true. The label goes
     * above the chord row printed over its line, so that the row still meets the lyric it is set over.
     */
    fun split(placed: List<PlacedLine>): List<PlacedLine> {
        val lines = placed.map { it.line }
        // Each column has a margin of its own, so a label beside the second column is measured against that column's body.
        val labels = MutableList<Label?>(lines.size) { null }
        for (column in lines.indices.groupBy { lines[it].column }.values) {
            columnLabels(column.map { placed[it] })?.forEachIndexed { index, label -> labels[column[index]] = label }
        }
        if (labels.all { it == null }) return placed
        val result = mutableListOf<PlacedLine>()
        placed.forEachIndexed { index, line ->
            val label = labels[index]
            if (label == null) { result += line; return@forEachIndexed }
            val heading = PlacedLine(line.line.copy(spans = label.spans, isHeading = true), line.origin, isMarginLabel = true)
            val previous = result.lastOrNull()
            val above = previous?.line?.spans?.let(::text)
            val isUnderRow = above != null && !previous.isMarginLabel &&
                (ChordSheetConverter.isChordRow(above) || ChordSheetRomanChords.isNumeralLine(above))
            if (isUnderRow) result.add(result.lastIndex, heading) else result += heading
            if (label.rest.isNotEmpty()) result += line.copy(line = line.line.copy(spans = label.rest))
        }
        return result
    }

    /**
     * The ChordPro section a margin [label] opens among the song's [labels]: its heading word's, an abbreviation's, or a
     * verse named by the label; null for one written as a comment, as any heading of no type is (`Intro`). `I` and `O`
     * beside labels of a letter each, numbered or not (`V`, `C`, `A1`, `B2`), are an intro and an outro; beside numerals
     * (`II`, `III`) `I` is the first verse.
     */
    fun type(label: String, labels: List<String>): String? {
        val text = label.trim()
        val others = labels.map { it.trim() }.filter { it !in introAndOutro }
        if (text in introAndOutro && others.isNotEmpty() && others.all(letterLabel::matches)) return null
        val heading = ChordSheetHeadings.parse(text)
        return if (heading != null) heading.type else ChordSheetHeadings.abbreviatedType(text) ?: "verse"
    }

    private val introAndOutro = setOf("I", "O")
    private val letterLabel = Regex("[A-Za-z][0-9]*")

    /**
     * The labels of one column, its [placed] lines first read with each label that is a line of its own joined to the line
     * it is printed on. Such labels are only kept beside one printed on its own line: a page's control left of two
     * monospace chord rows would otherwise be a label too.
     */
    private fun columnLabels(placed: List<PlacedLine>): List<Label?>? {
        val lines = placed.map { it.line }
        val apart = (0 until placed.lastIndex).filterTo(mutableSetOf()) { isLabelApart(placed[it], placed[it + 1]) }
        if (apart.isEmpty()) return labels(lines)
        val rows = lines.indices.filterNot { it - 1 in apart }
        val found = labels(rows.map { if (it in apart) joined(lines[it], lines[it + 1]) else lines[it] })
        if (found == null || rows.indices.none { found[it] != null && rows[it] !in apart }) return labels(lines)
        val labels = MutableList<Label?>(lines.size) { null }
        rows.forEachIndexed { row, index -> labels[index] = found[row]?.let { if (index in apart) it.withoutRest() else it } }
        return labels
    }

    /**
     * Whether [line] is shaped like the label of [next], a monospace line right of it on its baseline. The parts of a
     * header line ([ChordSheetHeaderParts]) share a baseline too, but also the line they were cut from.
     */
    private fun isLabelApart(line: PlacedLine, next: PlacedLine): Boolean {
        if (line.line.baseline == null || line.line.baseline != next.line.baseline || line.origin == next.origin) return false
        val ink = line.line.spans.filter { it.text.isNotBlank() }
        val nextInk = next.line.spans.filter { it.text.isNotBlank() }
        if (ink.isEmpty() || nextInk.isEmpty() || ink.any { it.isMonospace } || nextInk.any { !it.isMonospace }) return false
        if (ink.last().end >= nextInk.first().start) return false
        val label = label(joined(line.line, next.line)) ?: return false
        return label.spans.size <= line.line.spans.size && label.rest.size <= next.line.spans.size
    }

    private fun joined(line: ChordSheet.Line, next: ChordSheet.Line) = line.copy(spans = line.spans + next.spans)

    /** The labels of [lines], which are one column's, or null where they have none. */
    private fun labels(lines: List<ChordSheet.Line>): List<Label?>? {
        val shaped = lines.map(::label)
        // A line of the body may be shaped like a label too (a chord row opening with "(x)"), so only those starting
        // left of the body are taken, and the body's edge is measured again between the ones that are.
        val labels = edge(lines, shaped)?.let { edge -> shaped.map { label -> label?.takeIf { it.start < edge } } } ?: return null
        if (labels.count { it != null } < 2) return null
        val edge = edge(lines, labels) ?: return null
        if (labels.any { it != null && (it.end > edge - it.size * 0.5 || it.contentStart < edge - it.size * 0.5) }) return null
        return labels
    }

    /** Where the body starts: the leftmost text of the lines without a label, between the first label and the last. */
    private fun edge(lines: List<ChordSheet.Line>, labels: List<Label?>): Double? {
        val first = labels.indexOfFirst { it != null }.takeIf { it >= 0 } ?: return null
        return (first..labels.indexOfLast { it != null }).filter { labels[it] == null }
            .mapNotNull { index -> lines[index].spans.firstOrNull { it.text.isNotBlank() }?.start }
            .minOrNull()
    }

    private fun label(line: ChordSheet.Line): Label? {
        val ink = line.spans.withIndex().filter { it.value.text.isNotBlank() }
        val boundary = ink.zipWithNext().indexOfFirst { (before, after) -> after.value.start - before.value.end >= before.value.size * 0.5 }
        if (boundary < 0) return null
        val lastOfLabel = ink[boundary]
        val spans = line.spans.subList(0, lastOfLabel.index + 1)
        val rest = line.spans.subList(ink[boundary + 1].index, line.spans.size)
        val text = text(spans)
        if (text.length > MAX_LENGTH || text.split(' ').size > 2 || text.none { it.isLetterOrDigit() }) return null
        // A label may be a chord's name (C for the chorus), but a chord row whose first chord stands in the margin, over
        // a lyric's pickup, is chords all along the line, in letters or in numerals.
        fun isChords(words: String) = ChordSheetConverter.isChordLine(words) || ChordSheetRomanChords.isNumeralLine(words)
        if (isChords(text) && isChords(text(rest))) return null
        return Label(spans, rest, ink.first().value.start, lastOfLabel.value.end, ink[boundary + 1].value.start, lastOfLabel.value.size)
    }
}
