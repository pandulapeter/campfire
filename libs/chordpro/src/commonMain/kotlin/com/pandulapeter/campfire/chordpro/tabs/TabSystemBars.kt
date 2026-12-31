/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.grid.ChordProGridPlayback
import com.pandulapeter.campfire.chordpro.grid.GridPlayedBar
import com.pandulapeter.campfire.chordpro.grid.GridPlayedChord
import com.pandulapeter.campfire.chordpro.syntax.ChordProTokens

/**
 * The bars of one system of a tab as written, for [ChordProTabPlayback]: the spans between the columns every staff line
 * holds a bar line in, each read on its [TabBarLattice], with the chords named over the staff and the repeat signs and
 * count written on it.
 */
internal object TabSystemBars {

    /** A bar as written, and where a `|:` opening it or a `:|` closing it stands, null where none does. */
    class Written(val bar: TabPlayedBar, val repeatOpening: TabPlace?, val repeatClosing: TabPlace?) {
        val opensRepeat get() = repeatOpening != null
    }

    /**
     * A system's bars, the times a trailing count (`x3`) plays it, the chord held after its last bar, and the volta
     * marks written over its staff (`1.`, `[2.`), which are not played.
     */
    class Reading(val bars: List<Written>, val count: Int, val heldChord: String?, val voltas: List<TabPlace>)

    /**
     * The bars of [system], the [index]th of the tab, of [lines] (the tab's lines gathered, a system break between runs an
     * empty one), [tabLines] giving each line's index among the tab's lines (blank ones not counted), [resolutions] the
     * step counts the meter offers, and [heldChord] the chord the band holds as the system starts.
     */
    fun read(
        lines: List<String>,
        system: ChordProTabRetuner.StaffSystem,
        index: Int,
        tabLines: List<Int>,
        resolutions: List<Int>,
        heldChord: String?,
    ): Reading {
        val staff = system.staff.map { lines[it] }
        val start = system.staff.indices.maxOf { system.prefixes[it].bodyStart }
        val (spans, count) = spansOf(staff, start)
        val staffLines = system.staff.map { tabLines[it] }.let { it.first()..it.last() }
        val notes = notesOf(system, staff, start, spans)
        val names = namesOf(lines, system, spans)
        // Found once for the system rather than by trimming each line at every bar: trimming copies the line on Kotlin/Native.
        val lastColumns = staff.map { line -> line.indexOfLast { !it.isWhitespace() } }
        var held = heldChord
        var carried: String? = null
        val written = spans.mapIndexed { bar, span ->
            val frets = notes[bar]
            val together = playedTogether(frets)
            val placed = TabBarLattice.of(span.width, together.map { it.first().columns.first }, resolutions)
            val untimed = if (frets.isEmpty()) null else untimedReasonOf(staff, lastColumns, span, isOnlyBar = spans.size == 1, isPlaced = placed != null)
            val lattice = placed.takeIf { untimed == null }
            val steps = lattice?.steps ?: span.width
            val changes = mutableListOf<Pair<Int, String>>()
            carried?.let { changes += 0 to it }
            carried = null
            names[bar].forEach { (column, name) ->
                val step = lattice?.stepAtOrAfter(column) ?: column.coerceAtLeast(0)
                if (step < steps) changes += step to name else carried = name
            }
            val chords = chordsOf(changes, held, steps)
            held = chords.last().name
            val moments = if (lattice == null) {
                emptyList()
            } else {
                together.map { chord ->
                    TabMoment(
                        step = lattice.stepOf(chord.first().columns.first)!!,
                        columns = chord.map { span.first + it.columns.first }.distinct(),
                        notes = chord.sortedBy { it.string }.mapNotNull { it.note },
                    )
                }
            }
            Written(
                bar = TabPlayedBar(
                    system = index,
                    bar = bar,
                    lines = staffLines,
                    columns = span.first..span.last,
                    steps = steps,
                    moments = moments,
                    chords = GridPlayedBar(chords = chords, cells = steps, strokes = null, line = staffLines.first, bar = bar, isTab = true),
                    tuning = system.tuning,
                    silences = listOfNotNull(system.unknownTuning, untimed),
                ),
                repeatOpening = if (span.opens) TabPlace(staffLines, span.first - 2..span.first - 1) else null,
                repeatClosing = if (span.closes) TabPlace(staffLines, span.last + 1..span.last + 2) else null,
            )
        }
        return Reading(written, count, held, voltasOf(lines, system, tabLines))
    }

    /**
     * Why the notes of the bar at [span] of [staff] (each line written up to its column in [lastColumns]) say no time, or
     * null where they do: a lattice places them ([isPlaced]), no string but those that end there has a bar line inside it
     * (a row out of line with the others, whose notes are then under the wrong ones), and the system's [only bar][isOnlyBar]
     * is closed by a bar line or no wider than a bar is written. A line of tab with no bar lines holds any number of bars,
     * and would be rushed through in one.
     */
    private fun untimedReasonOf(
        staff: List<String>,
        lastColumns: List<Int>,
        span: Span,
        isOnlyBar: Boolean,
        isPlaced: Boolean,
    ): TabSilence? = when {
        staff.indices.any { line -> (span.first..minOf(span.last, lastColumns[line] - 1)).any { staff[line][it] == BAR } } -> TabSilence.UNEVEN_BAR_LINES
        isOnlyBar && span.width > WIDEST_UNBARRED && (!isPlaced || staff.none { it.indexOf(BAR, startIndex = span.last + 1) >= 0 }) -> TabSilence.NO_BAR_LINES
        isPlaced -> null
        else -> TabSilence.SPACING
    }

    /**
     * The bars of a system whose [staff] lines hold music from the column [start] on, as spans between the columns every
     * staff line holds a bar line in (a system with none is one bar), and the times a count after its last bar line (`x3`)
     * plays it: what the playback reads a system's bars by, and the drawing finds them by in the lines it draws.
     */
    fun spansOf(staff: List<String>, start: Int): Pair<List<Span>, Int> {
        val end = staff.maxOf { it.length }
        fun reaching(column: Int) = staff.mapNotNull { it.getOrNull(column) }
        val barColumns = (start until end).filter { column -> reaching(column).let { it.isNotEmpty() && it.all { character -> character == BAR } } }
        val isBarColumn = barColumns.toSet()
        fun isColon(column: Int) = column !in isBarColumn && reaching(column).let { it.any { c -> c == COLON } && it.all { c -> c in REPEAT_DOTS } }
        val spans = mutableListOf<Span>()
        var count = 1
        val boundaries = listOf(start - 1) + barColumns + listOf(end)
        boundaries.zipWithNext().forEachIndexed { position, (before, after) ->
            val isTrailing = after == end && barColumns.isNotEmpty()
            val isLeading = position == 0 && barColumns.isNotEmpty()
            // The bar line opening the staff is its name's, before the music, and may open a repeat all the same.
            val isBarBefore = before in isBarColumn || (before == start - 1 && staff.all { it.getOrNull(before) == BAR })
            val opens = isBarBefore && isColon(before + 1)
            val closes = after in isBarColumn && isColon(after - 1)
            val first = if (opens) before + 2 else before + 1
            val last = if (closes) after - 2 else after - 1
            // What follows the last bar line is a count to the player (`x3`), else music written without a closing bar.
            val trailingCount = if (isTrailing) staff.firstNotNullOfOrNull { line -> ChordProGridPlayback.countOf(line.drop(before + 1)) } else null
            trailingCount?.let { count = it }
            val holdsMusic = (first..last).any { column -> reaching(column).any { it == DASH || it.isAsciiDigit } }
            if (last < first || trailingCount != null || ((isTrailing || isLeading) && !holdsMusic)) return@forEachIndexed
            spans += Span(claimFrom = if (spans.isEmpty()) Int.MIN_VALUE else before, first = first, last = last, opens = opens, closes = closes)
        }
        return spans to count
    }

    /** The volta marks on the lines over the staff of [system], where they stand: a word such as `1.`, `1.2.`, `[2.`, `|1.`. */
    private fun voltasOf(lines: List<String>, system: ChordProTabRetuner.StaffSystem, tabLines: List<Int>) =
        system.range.filter { it < system.staff.first() }.flatMap { index ->
            ChordProTokens.words(lines[index]).filter { isVolta(it.value) }.map { TabPlace(tabLines[index]..tabLines[index], it.range) }
        }

    /** Whether [word] is an ending's number: digits each followed by a dot or comma, the last by a dot, perhaps opened. */
    private fun isVolta(word: String): Boolean {
        val body = word.removePrefix("|").removePrefix("[").removeSuffix("]").trimEnd('_', '-')
        return body.length >= 2 && body.last() == '.' && body.chunked(2).all { it.length == 2 && it[0] in '1'..'9' && (it[1] == '.' || it[1] == ',') }
    }

    /**
     * The columns of one bar: [first] to [last] of the text, a chord name written from [claimFrom] (the bar line before
     * it, so a name standing on a bar line opens the bar after it) counting in it.
     */
    class Span(val claimFrom: Int, val first: Int, val last: Int, val opens: Boolean, val closes: Boolean) {
        val width get() = last - first + 1
    }

    /**
     * The index of the last of these spans whose [column] is at most [at], or -1: the spans stand in the order of their
     * columns, so it is searched for rather than walked to, a wide system holding thousands of bars and frets.
     */
    internal inline fun List<Span>.lastAtMost(at: Int, column: (Span) -> Int): Int {
        var low = 0
        var high = lastIndex
        while (low <= high) {
            val middle = (low + high) ushr 1
            if (column(this[middle]) <= at) low = middle + 1 else high = middle - 1
        }
        return high
    }

    /** A fret number in a bar: its staff line, its columns in the bar, and the note it sounds, null for one that sounds nothing. */
    private class Fret(val string: Int, val columns: IntRange, val note: TabNote?)

    /**
     * [frets] by the moment they are played at, in order: the ones sharing a column, whichever end they are aligned to
     * (`10` over `8-` or `-8`). All of a moment's share one, so that no two of them are ever on the same string.
     */
    private fun playedTogether(frets: List<Fret>): List<List<Fret>> {
        val moments = mutableListOf<MutableList<Fret>>()
        var sharedUntil = -1
        frets.sortedBy { it.columns.first }.forEach { fret ->
            if (fret.columns.first <= sharedUntil) {
                moments.last() += fret
                sharedUntil = minOf(sharedUntil, fret.columns.last)
            } else {
                moments += mutableListOf(fret)
                sharedUntil = fret.columns.last
            }
        }
        return moments
    }

    /** The fret numbers of each of [spans], from every staff line of [system]. */
    private fun notesOf(system: ChordProTabRetuner.StaffSystem, staff: List<String>, start: Int, spans: List<Span>): List<List<Fret>> {
        val openStrings = system.tuning?.strings?.asReversed()
        val frets = spans.map { mutableListOf<Fret>() }
        staff.forEachIndexed { string, line ->
            ChordProTabTransposer.fretRanges(line, start = maxOf(start, system.prefixes[string].bodyStart)).forEach { range ->
                val bar = spans.lastAtMost(range.first) { it.first }.takeIf { it >= 0 && range.first <= spans[it].last } ?: return@forEach
                val fret = line.substring(range).toIntOrNull()?.takeIf { it <= HIGHEST_NUMBER }
                val before = line.getOrNull(range.first - 1)
                val isSilent = before == HARMONIC || before == GHOST
                val isLegato = before?.lowercaseChar() in TECHNIQUES && line.getOrNull(range.first - 2).let { it != null && (it.isAsciiDigit || it == GHOST_END) }
                val open = openStrings?.getOrNull(string)
                val note = if (open == null || fret == null || isSilent) null else TabNote(string = string, fret = fret, pitch = open + fret, isLegato = isLegato)
                frets[bar] += Fret(string = string, columns = range.first - spans[bar].first..range.last - spans[bar].first, note = note)
            }
        }
        return frets
    }

    /**
     * The chord names written over the staff of [system] (the chord rows before its first staff line) in each of [spans],
     * each with its column relative to the bar's first, in order.
     */
    private fun namesOf(lines: List<String>, system: ChordProTabRetuner.StaffSystem, spans: List<Span>): List<List<Pair<Int, String>>> {
        val names = spans.map { mutableListOf<Pair<Int, String>>() }
        system.range.filter { it < system.staff.first() }.forEach { index ->
            ChordProTabTransposer.chordWords(lines[index])?.forEach { word ->
                val bar = spans.lastAtMost(word.range.first) { it.claimFrom }.takeIf { it >= 0 } ?: return@forEach
                if (word.range.first > spans[bar].last + 1) return@forEach
                names[bar] += (word.range.first - spans[bar].first) to word.value
            }
        }
        return names.map { bar -> bar.sortedBy { it.first } }
    }

    /**
     * The chords of a bar of [steps] cells, [changes] being where a name takes effect, [held] the one sounding as it starts:
     * a name repeated is no change.
     */
    private fun chordsOf(changes: List<Pair<Int, String>>, held: String?, steps: Int): List<GridPlayedChord> {
        val chords = mutableListOf<Pair<Int, String?>>(0 to held)
        changes.sortedBy { it.first }.forEach { (step, name) ->
            when {
                chords.last().second == name -> Unit
                chords.last().first == step -> chords[chords.lastIndex] = step to name
                else -> chords += step to name
            }
        }
        // A name taking the place of the held one at the first step may now repeat the chord before it was replaced.
        val merged = chords.filterIndexed { position, chord -> position == 0 || chord.second != chords[position - 1].second }
        return merged.mapIndexed { position, (step, name) ->
            GridPlayedChord(name = name, cells = ((merged.getOrNull(position + 1)?.first ?: steps) - step).toDouble())
        }
    }

    private val Char.isAsciiDigit get() = this in '0'..'9'

    /** The columns of a bar of eighths two columns apart, with room for a pad on either side: one written finer is closed. */
    private const val WIDEST_UNBARRED = 20
    private const val BAR = '|'
    private const val COLON = ':'
    private const val DASH = '-'
    private const val HARMONIC = '<'
    private const val GHOST = '('
    private const val GHOST_END = ')'

    /** Two digits, far past any neck: a longer number (a `-` left out between frets) holds its place in the bar and sounds nothing. */
    private const val HIGHEST_NUMBER = 99
    private val REPEAT_DOTS = setOf(':', '-', '*', ' ')

    /** The letters written between two frets of a string: hammer-on, pull-off, slides, bend, and release. */
    private val TECHNIQUES = setOf('h', 'p', '/', '\\', 's', 'b', 'r')
}
