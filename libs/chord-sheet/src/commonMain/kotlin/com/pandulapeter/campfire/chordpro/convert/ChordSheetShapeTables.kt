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

/**
 * Chord shapes drawn as a table: a row of chord names, and under it or over it a row for each string of a guitar, the
 * highest first, with one fret a chord (`e  0  2`, `-0-  -2-`, `e|-0-|-2-|`), the strings named, numbered, or neither.
 *
 * A staff strummed once a bar under its chords is written the same way. A table lists a chord once, where a progression
 * comes back to one; and rows a tab could be made of are a table only under no heading and outside the song's chords,
 * and where the strings are named, have bar lines, or play one chord, only if they say of each string whether it is
 * played, which a staff leaves empty. A chord's frets stand in one column, where a riff plays them one after another.
 */
internal object ChordSheetShapeTables {

    /** The [lines] a table takes with its frame, and its [shapes]: a chord's name as it is written, and its frets from the lowest string. */
    class Table(val lines: IntRange, val shapes: List<Pair<String, List<Int?>>>)

    /** A string's row: its [name], if any, a fret a chord, null for one not played, and where each cell has its sign, null for an empty one. */
    private class Row(val name: String, val frets: List<Int?>, val places: List<IntRange?>, hasBars: Boolean) {
        val isStaffLike = null in places && (name.isNotEmpty() || hasBars || frets.size == 1)
    }

    fun of(lines: List<String>, kinds: List<LineKind>, omitted: Set<Int>): List<Table> {
        val texts = lines.mapIndexed { index, line -> line.takeIf { kinds[index] in rowKinds && index !in omitted } }
        val rows = texts.map { it?.let(::row) }
        val chords = kinds.indexOf(LineKind.CHORD)..kinds.lastIndexOf(LineKind.CHORD)
        val tables = mutableListOf<Table>()
        var at = 0
        while (at + STRINGS <= lines.size) {
            val table = shapesAt(at, texts, rows)?.takeUnless { (named, _) ->
                val strings = at until at + STRINGS
                strings.any { kinds[it] == LineKind.TAB } &&
                    (strings.any { rows[it]?.isStaffLike != false } || isPlayed(minOf(named, at)..maxOf(named, strings.last), kinds, chords))
            }
            if (table == null) { at++; continue }
            var start = minOf(table.first, at)
            var end = maxOf(table.first, at + STRINGS - 1)
            fun isFrame(index: Int) = kinds.getOrNull(index) == LineKind.TAB && lines[index].none(Char::isLetterOrDigit)
            while (isFrame(start - 1)) start--
            while (isFrame(end + 1)) end++
            tables += Table(start..end, table.second)
            at = end + 1
        }
        return tables
    }

    /** Whether a staff at [place] is the song's own: headed, or between its first row of chords and its last ([chords]). */
    private fun isPlayed(place: IntRange, kinds: List<LineKind>, chords: IntRange): Boolean {
        val above = (place.first - 1 downTo 0).firstOrNull { kinds[it] != LineKind.BLANK }
        return above != null && kinds[above] == LineKind.SECTION || chords.first in 0 until place.first && chords.last > place.last
    }

    /** The index of the row of names and the shapes of the table whose strings start at [first], or null for no table. */
    private fun shapesAt(first: Int, texts: List<String?>, rows: List<Row?>): Pair<Int, List<Pair<String, List<Int?>>>>? {
        val strings = (first until first + STRINGS).map { rows[it] ?: return null }
        val count = strings.first().frets.size
        val label = strings.joinToString("") { it.name }.uppercase().replace('H', 'B')
        if (strings.any { it.frets.size != count } || label !in labels && !(label.isEmpty() && count > 1)) return null
        val isInColumns = (0 until count).all { column ->
            val places = strings.mapNotNull { it.places[column] }
            places.isEmpty() || places.maxOf { it.first } <= places.minOf { it.last }
        }
        if (!isInColumns) return null
        val named = listOf(first - 1, first + STRINGS).firstOrNull { texts.getOrNull(it)?.let(::names)?.size == count } ?: return null
        val shapes = names(texts[named].orEmpty()).orEmpty().mapIndexed { column, name -> name to strings.asReversed().map { it.frets[column] } }
        return named to shapes.filter { (_, frets) -> frets.any { it != null } }
    }

    /** The chords [line] names, each once, or null where most of its words name none. */
    private fun names(line: String): List<String>? = line.split(' ').filter { it.any(Char::isLetterOrDigit) }.map { it.removeSurrounding("(", ")") }
        .takeIf { names -> names.distinct().size == names.size && names.count { isChordOrLatinName(chordName(it.removeSuffix("*"))) } * 2 > names.size }

    private fun row(line: String): Row? {
        val text = ChordSheetStaves.withBars(line.trim())
        if (text.length !in 2..LONGEST_ROW) return null
        val name = if (text.first() in STRING_NAMES && text[1] in " |") text.take(1) else ""
        val cells = text.drop(name.length).split(' ', '|').filter { it.isNotEmpty() }
        val frets = cells.map { cell ->
            val fret = cell.trim('-')
            if (fret.isEmpty() || fret.equals("x", ignoreCase = true)) null else fret.toIntOrNull()?.takeIf { it in 0..HIGHEST_FRET } ?: return null
        }
        return if (frets.isEmpty()) null else Row(name, frets, cells.map(::place), hasBars = '|' in text)
    }

    /** Where in [cell] its fret or `x` stands, or null for one of dashes alone. */
    private fun place(cell: String) = cell.indexOfFirst { it != '-' }.takeIf { it >= 0 }?.let { it..cell.indexOfLast { sign -> sign != '-' } }

    private const val STRINGS = 6
    private const val HIGHEST_FRET = 24
    private const val LONGEST_ROW = 200
    private const val STRING_NAMES = "eEbBhHgGdDaA123456"

    /** What the names of a guitar's strings spell from the highest, and its strings' numbers. */
    private val labels = setOf("EBGDAE", "123456")
    private val rowKinds = setOf(LineKind.LYRIC, LineKind.CHORD, LineKind.TAB)
}
