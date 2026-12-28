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

import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.chordName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetChordWords.isChordOrLatinName
import com.pandulapeter.campfire.chordpro.convert.ChordSheetText.headerValue
import com.pandulapeter.campfire.chordpro.model.ChordInstrument
import com.pandulapeter.campfire.chordpro.model.ChordVoicing
import com.pandulapeter.campfire.chordpro.voicings.ChordProDefinitions

/**
 * The chord shapes a sheet lists for its less common chords, a chord's name and its frets from the lowest string, one
 * a line, the first of the ways a line gives (`Bb(#11)/A = x03330`, `C: x32010`, `D7 (x-x-0-2-1-2)`, `C 0 0 0 3`), written
 * as the `{define}` lines that draw them. Six frets are a guitar's and four a ukulele's; a shape written as one word is
 * read only with six, since four digits after a word are as likely a year.
 *
 * A star marks a second shape of a chord the sheet also lists plain (`G/B` and `G/B*`). The converter writes the chord
 * without its star wherever it is played, and the app keeps it only on a tab's row of chord names, where it names no
 * chord it reads, so the starred shape has no name to be defined under: one under the plain name would mislabel the
 * plain chord, and one under the starred name would keep that name through a transposition that moves its frets. The
 * plain line is its chord's definition; the starred one is left out where every other line of its list became a
 * definition, and so is the label right above such a list (`Chords used:`), which would otherwise stand alone as a lyric.
 * Elsewhere it stays the line of text it was. A starred shape listed alone is its chord's, and a chord listed twice
 * plain is defined by neither line.
 *
 * A line may list several, each behind its name (`G 320033  Am x02210`), and nothing else. One of them no name can define (a
 * name of the sheet's own, a chord's second shape) is kept as a comment under the definitions, as its line is gone.
 */
internal object ChordSheetDefinitions {
    /** The `{define}` lines and comments the shapes a song lists are written as ([entries]), and the lines that go for them. */
    class Listed(val entries: List<String>, val dropped: Set<Int>)

    /** The shapes [lines] list, one a line, several a line, or in a table ([ChordSheetShapeTables]), but for the lines [omitted] already. */
    fun definitions(lines: List<String>, kinds: List<LineKind>, omitted: Set<Int>): Listed {
        val tables = ChordSheetShapeTables.of(lines, kinds, omitted)
        val inTables = tables.flatMapTo(mutableSetOf()) { it.lines }
        // A shape in parentheses after its chord reads as a chord row with a note, `D7 (x-x-0-2-1-2)`.
        val candidates = lines.indices.filter { (kinds[it] == LineKind.LYRIC || kinds[it] == LineKind.CHORD) && it !in omitted && it !in inTables }
        val several = candidates.mapNotNull { index -> shapesInRow(lines[index])?.let { index to it } }.toMap()
        val shapes = candidates.filter { it !in several }.mapNotNull { index -> shape(lines[index])?.let { index to it } }.toMap()
        val listed = shapes.values.groupBy { it.name }
        val defines = shapes.filterValues { shape ->
            val named = listed.getValue(shape.name)
            shape === (named.filter { !it.isStarred }.singleOrNull() ?: named.singleOrNull())
        }
        val variants = shapes.filter { (index, shape) -> index !in defines && shape.isStarred && listed.getValue(shape.name).any { it in defines.values } }.keys
        val dropped = (defines.keys + several.keys + inTables).toMutableSet()
        for (run in runs((shapes.keys + several.keys + inTables).sorted())) {
            if (run.all { it in dropped || it in variants }) {
                dropped += run
                // A line of the list left behind keeps its label.
                val isWhole = lines.getOrNull(run.last() + 1)?.let(sixFrets::containsMatchIn) != true
                (run.first() - 1).takeIf { isWhole && it >= 0 && ChordSheetChordList.isLabel(lines[it]) }?.let { dropped += it }
            }
        }
        val drawn = tables.flatMap { it.shapes }.map { (name, frets) -> Shape(name, frets) }
        return Listed(entries = entries(defines.values, several.values.flatten() + drawn), dropped = dropped)
    }

    /**
     * The lines [defines] and the shapes [others] listed several together or in a table are written as: a definition a name, a plain shape
     * before a starred one, and a comment for each of the others left.
     */
    private fun entries(defines: Collection<Shape>, others: List<Shape>): List<String> {
        val defined = defines.associateTo(mutableMapOf()) { it.name to it.frets }
        val plain = defined.keys + others.filter { !it.isStarred }.map { it.name }
        val more = others.filter { it.isChord && !(it.isStarred && it.name in plain) && defined.getOrPut(it.name) { it.frets } === it.frets }
        val left = others.filter { !it.isChord || defined[it.name] != it.frets }
        return (defines + more).map { ChordProDefinitions.line(it.name, ChordVoicing.Fretted(it.frets), it.instrument) } +
            left.map { shape -> "{comment: ${headerValue(shape.written)}: ${shape.frets.joinToString(" ") { it?.toString() ?: "x" }}}" }
    }

    /** Whether [line] lists the shape of a chord. */
    fun isShape(line: String) = shape(line) != null || shapesInRow(line) != null

    /** The [indices] (in order) cut into runs of consecutive lines: one list each. */
    private fun runs(indices: Collection<Int>): List<List<Int>> = indices.fold(mutableListOf<MutableList<Int>>()) { runs, index ->
        runs.apply { if (lastOrNull()?.last() == index - 1) last() += index else this += mutableListOf(index) }
    }

    /** The shape of the chord the sheet names as [written], [isChord] where that is one's name. */
    private class Shape(val written: String, val frets: List<Int?>) {
        val name = chordName(written.removeSuffix("*"))
        val isStarred = written.endsWith("*")
        val isChord = isChordOrLatinName(name)
        val instrument = if (frets.size == GUITAR_STRINGS) ChordInstrument.GUITAR else ChordInstrument.UKULELE
    }

    /** The shapes of a [line] that lists several, or null where it holds anything else or mostly names no chord. */
    private fun shapesInRow(line: String): List<Shape>? {
        val shapes = mutableListOf<Shape>()
        var at = 0
        while (true) {
            while (at < line.length && !line[at].isLetterOrDigit()) at++
            if (at == line.length) break
            val match = named.matchAt(line, at) ?: return null
            val (written, bracketed, bare) = match.destructured
            shapes += Shape(written, frets(bracketed.ifEmpty { bare }) ?: return null)
            at = match.range.last + 1
        }
        return shapes.takeIf { it.size > 1 && it.count(Shape::isChord) * 2 > it.size }
    }

    private fun shape(line: String): Shape? {
        if (line.none { it in '0'..'9' }) return null
        val match = pattern.matchEntire(line.trim()) ?: return null
        val (written, value) = match.destructured
        return frets(value)?.let { Shape(written, it) }?.takeIf { it.isChord }
    }

    /** The frets [value] gives, null for a string that is not played; null where they are no shape. */
    private fun frets(value: String): List<Int?>? {
        val signs = if (sixFrets.matches(value)) value.map { it.toString() } else value.split(separator)
        if (signs.size != GUITAR_STRINGS && signs.size != UKULELE_STRINGS) return null
        return signs.map { sign -> if (sign.equals("x", ignoreCase = true)) null else sign.toInt().takeIf { it <= HIGHEST_FRET } ?: return null }
            .takeIf { frets -> frets.any { it != null } }
    }

    private const val GUITAR_STRINGS = 6
    private const val UKULELE_STRINGS = 4
    private const val HIGHEST_FRET = 24
    private const val FRETS = "[0-9xX]{6}|(?:(?:[0-9]{1,2}|[xX])[\\s.-]+){3,5}(?:[0-9]{1,2}|[xX])"
    private val separator = Regex("[\\s.-]+")
    private val sixFrets = Regex("[0-9xX]{6}")
    private val named = Regex("(\\S+?)(?:\\s*[=:])?\\s*(?:[(\\[]($FRETS)[)\\]]|([0-9xX]{6}))(?![\\p{L}\\p{N}])")

    /** The word before another way to play the chord, in the languages of the app. */
    private const val OR = "or|oder|ou|o|of|vagy|lub|albo|nebo|alebo|sau|\u0430\u0431\u043e|\u03ae"

    /** A run of dashes is read from its first one only, and one of spaces once, before a sign or without one: a long run would take the square of its length. */
    private val pattern = Regex(
        "^(\\S+?)(?:\\s*(?:[=:]|(?<!-)-+>?|\u2192))?\\s*\\(?($FRETS)\\)?(?:\\s+(?:$OR)\\s.*)?$",
    )
}
