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

import com.pandulapeter.campfire.chordpro.model.ChordProLine

/**
 * A place in a play's heard bars: the bar ([PlayableGrid.bars]' index) and how far into it, as a fraction of the bar.
 * Ordered by bar, then by the fraction.
 */
public data class SungBarPosition(val bar: Int, val fraction: Double) : Comparable<SungBarPosition> {

    override fun compareTo(other: SungBarPosition): Int = compareValuesBy(this, other, { it.bar }, { it.fraction })
}

/**
 * One chord over a sung section's lyrics and when its grid sounds it: the section's line [line] (its index among the
 * section's lines, every piece of it in order, as drawn), its chord [chord] (the index in that line's
 * [ChordProLine.Lyrics.chords], annotations counted), heard from [from] until [until] (not included).
 */
public data class SungChord(
    val line: Int,
    val chord: Int,
    val from: SungBarPosition,
    val until: SungBarPosition,
)

/**
 * A chord over a sung section's lyrics that its play does not open with ([SungBars.pickups]): the section's line [line]
 * and its chord [chord] as [SungChord] counts them, named [name].
 */
public data class SungPickup(val line: Int, val chord: Int, val name: String)

/**
 * Which chord over a sung section's lyrics is heard when, as [ChordProSungBars.of] matches them, and the [pickups]
 * written before the first chord its play opens with, which only the play before it can sound
 * ([ChordProSungBars.pickupsHeard]).
 */
public data class SungBars(val chords: List<SungChord>, val pickups: List<SungPickup> = emptyList()) {

    /** The chord heard at [fraction] of the play's heard bar [bar], or null where none of the lyrics' is. */
    public fun chordAt(bar: Int, fraction: Double = 0.0): SungChord? {
        val position = SungBarPosition(bar, fraction)
        return chords.firstOrNull { position >= it.from && position < it.until }
    }

    /** The section's line heard at [fraction] of the heard bar [bar] ([chordAt]), or null. */
    public fun lineAt(bar: Int, fraction: Double = 0.0): Int? = chordAt(bar, fraction)?.line
}

/**
 * The chords over a sung section's lyrics matched to the chord changes of the grid it is sung over, for display alone:
 * what plays is the grid. Both sequences are read in order, neighbours of one name merged on each side, so a chord written
 * again on the next line, or a bar holding the chord before, changes nothing; they match only where they are then the
 * same names one to one. Silence inside the grid is a change of its own, which a lyric chord named N.C. matches; before
 * the first chord and after the last it is no change.
 *
 * A run the grid states more often than the lyrics write it is cut where a lyric line starts again on its chord: a verse
 * line restarting on `[D]` while the bars before it are still on D takes the D that opens a pass or a grid row, and the
 * chord before sounds up to there. Where the run has as many rows as lines, each line takes its own; else lines that
 * all start in the run share its bars evenly, so four lines over two rows of D are two bars each; where they cannot,
 * the grid does not say which line is where, and each sounds for the whole run.
 *
 * A grid's last change, struck after the downbeat of its last bar, may be left unwritten over the lyrics: a turnaround
 * into what follows, which songs write over the next section's first word. It is lit nowhere, the chord before ending
 * where it starts. A whole bar is never one, so `| C | G |` is no grid for a line sung over C alone.
 *
 * That first word's chords are the section's pickups: where its chords do not match as written, those before its first
 * chord of the name its play opens with, on that chord's line, may be left unmatched, the rest then matching as above.
 * A line of its own before it is a part of the song, never a pickup. They are sung over the end of the play before
 * ([pickupsHeard]), or lit nowhere.
 */
public object ChordProSungBars {

    private const val NO_CHORD = "N.C."

    /**
     * Each chord of [lines] (a section's lines, every piece of it in order; annotations and marks are no chords) with the
     * part of [bars] (a play's heard bars, every pass of it) it is heard over, or null where the two do not match one to
     * one, a turnaround ending the grid aside. A run of one chord written as often as the grid writes it pairs each with its
     * own; one the grid states more often is first cut where a lyric line starts again on it; otherwise each chord takes
     * the whole run (or piece). Where they do not, the chords before the first of the name the play opens with are
     * tried as pickups ([SungBars.pickups]).
     */
    public fun of(lines: List<ChordProLine>, bars: List<GridPlayedBar>): SungBars? = of(Written(lines), Heard(bars))

    /** [of] for a section's chords and a play's bars each read once, however many of the other they are tried against. */
    internal fun of(written: Written, heard: Heard): SungBars? {
        val chords = written.chords
        matched(chords, written.runs, heard)?.let { return SungBars(it) }
        val opening = heard.changes.firstOrNull()?.name ?: return null
        val pickupCount = chords.indexOfFirst { it.name == opening }.takeIf { it > 0 && chords.first().line == chords[it].line } ?: return null
        val matched = matched(chords.subList(pickupCount, chords.size), written.runsAfter(pickupCount), heard) ?: return null
        return SungBars(matched, pickups = chords.subList(0, pickupCount).map { SungPickup(line = it.line, chord = it.chord, name = it.name) })
    }

    /**
     * Where each of [pickups] ([SungBars.pickups]) is heard over [bars], the play before its section's: over that play's
     * last changes, where they are the pickups' names in order (neighbours of one name merged on both sides), each struck
     * in its last bar, and each pickup until the next or the play's end. Null where they are not, the pickups then lit
     * nowhere.
     */
    public fun pickupsHeard(pickups: List<SungPickup>, bars: List<GridPlayedBar>): List<SungChord>? {
        val sung = mergedRuns(pickups) { it.name }
        val heard = mergedRuns(changesOf(bars)) { it.name }.takeLast(sung.size)
        if (sung.isEmpty() || heard.size != sung.size) return null
        if (sung.indices.any { sung[it].first().name != heard[it].first().name } || heard.first().first().from.bar != bars.lastIndex) return null
        return sung.indices.flatMap { index ->
            val from = heard[index].first().from
            val until = heard[index].last().until
            sung[index].map { SungChord(line = it.line, chord = it.chord, from = from, until = until) }
        }
    }

    /**
     * Each chord of [sung], [written]'s runs, with the part of [played]'s changes it is heard over, or null where they do
     * not match ([of]).
     */
    private fun matched(written: List<WrittenChord>, sung: List<List<WrittenChord>>, played: Heard): List<SungChord>? {
        val heard = played.runs.let { runs -> if (runs.size == sung.size + 1 && played.endsInTurnaround) runs.dropLast(1) else runs }
        if (sung.isEmpty() || sung.size != heard.size || sung.indices.any { sung[it].first().name != heard[it].first().name }) return null
        return sung.indices.flatMap { index ->
            val writtenRun = sung[index]
            val changeRun = heard[index]
            if (writtenRun.size == changeRun.size) {
                writtenRun.zip(changeRun) { chord, change -> chord.heardOver(listOf(change)) }
            } else {
                piecesOf(writtenRun, changeRun, linesEnd = linesEndOf(sung, heard, index)).flatMap { (chords, pieceChanges) ->
                    chords.mapIndexed { position, chord ->
                        chord.heardOver(if (chords.size == pieceChanges.size) listOf(pieceChanges[position]) else pieceChanges)
                    }
                }
            }
        }
    }

    /** Whether the chords of [lines] are the chord changes of [bars] ([of]): a grid the section can be sung over. */
    public fun matches(lines: List<ChordProLine>, bars: List<GridPlayedBar>): Boolean = of(lines, bars) != null

    /** [matches] for a section's chords and a play's bars each read once. */
    internal fun matches(written: Written, heard: Heard): Boolean = of(written, heard) != null

    /** Whether [heard], which [written] matches, plays every chord of it and no other: no pickup and no turnaround left out ([of]). */
    internal fun isWhole(written: Written, heard: Heard): Boolean = written.runs.map { it.first().name } == heard.runs.map { it.first().name }

    /**
     * The chords over a section's lyrics ([lyricChordsOf]) and their runs of one name, read once for every play they are
     * tried against, the runs left after each count of pickups kept as they are first asked for.
     */
    internal class Written(lines: List<ChordProLine>) {
        val chords = lyricChordsOf(lines)
        val runs = mergedRuns(chords) { it.name }
        private val runsAfterPickups = mutableMapOf<Int, List<List<WrittenChord>>>()

        /** The runs of the chords after the first [pickupCount]. */
        fun runsAfter(pickupCount: Int) = runsAfterPickups.getOrPut(pickupCount) { mergedRuns(chords.subList(pickupCount, chords.size)) { it.name } }
    }

    /** The chord changes of a play's heard [bars] ([changesOf]) and their runs of one name, read once for every section tried against them. */
    internal class Heard(bars: List<GridPlayedBar>) {
        val changes = changesOf(bars)
        val runs = mergedRuns(changes) { it.name }

        /** Whether the last run is a turnaround ([isTurnaroundOf]), which the lyrics may leave unwritten. */
        val endsInTurnaround = runs.lastOrNull()?.isTurnaroundOf(bars) == true
    }

    /** A chord over the lyrics, [isLineStart] where it is the first of its line's. */
    internal class WrittenChord(val name: String, val line: Int, val chord: Int, val isLineStart: Boolean) {

        fun heardOver(changes: List<Change>) = SungChord(line = line, chord = chord, from = changes.first().from, until = changes.last().until)
    }

    /** A chord change of the grid, [isRowStart] where it opens a written row (a pass opens with one) on its bar's downbeat. */
    internal class Change(val name: String, val from: SungBarPosition, val until: SungBarPosition, val isRowStart: Boolean)

    private fun lyricChordsOf(lines: List<ChordProLine>) = lines.flatMapIndexed { lineIndex, line ->
        var isFirst = true
        (line as? ChordProLine.Lyrics)?.chords.orEmpty().mapIndexedNotNull { chordIndex, chord ->
            if (chord.isAnnotation) return@mapIndexedNotNull null
            WrittenChord(name = chord.name.trim(), line = lineIndex, chord = chordIndex, isLineStart = isFirst).also { isFirst = false }
        }
    }

    /**
     * One run of a chord, [written] over the lyrics and stated as [changes] in the grid, more often in one than the other,
     * cut into pieces where a chord of [written] starts a lyric line, after the run's first: each at a row of its own
     * ([rowCutsOf]), else at an even share of the bars up to [linesEnd] ([evenCutsOf]). Uncut where neither
     * can, never cut for some of its lines alone.
     */
    private fun piecesOf(written: List<WrittenChord>, changes: List<Change>, linesEnd: SungBarPosition?): List<Pair<List<WrittenChord>, List<Change>>> {
        if (changes.size < written.size) return listOf(written to changes)
        val lineStarts = written.indices.filter { it > 0 && written[it].isLineStart }
        val lineCuts = rowCutsOf(written, changes, lineStarts) ?: evenCutsOf(written, changes, lineStarts, linesEnd) ?: emptyList()
        val cuts = listOf(0 to 0) + lineCuts
        return cuts.mapIndexed { index, (chord, change) ->
            val next = cuts.getOrNull(index + 1)
            written.subList(chord, next?.first ?: written.size) to changes.subList(change, next?.second ?: changes.size)
        }
    }

    /** Each of [lineStarts] with the row of [changes] it opens, null where there are not as many or one leaves too few changes for its chords. */
    private fun rowCutsOf(written: List<WrittenChord>, changes: List<Change>, lineStarts: List<Int>): List<Pair<Int, Int>>? {
        val rowStarts = changes.indices.filter { it > 0 && changes[it].isRowStart }
        return if (rowStarts.size == lineStarts.size) lineStarts.zip(rowStarts).takeIf { it.leavesAChangeForEach(written, changes) } else null
    }

    /**
     * Each of [lineStarts] with the change opening its even share of the whole bars from the run's start to [linesEnd], null
     * where the run starts within a line or a bar, its last line ends at no known place, or the bars do not divide so.
     */
    private fun evenCutsOf(written: List<WrittenChord>, changes: List<Change>, lineStarts: List<Int>, linesEnd: SungBarPosition?): List<Pair<Int, Int>>? {
        val start = changes.first().from
        if (linesEnd == null || !written.first().isLineStart || start.fraction > 0.0) return null
        val bars = linesEnd.bar + (if (linesEnd.fraction > 0.0) 1 else 0) - start.bar
        val lines = lineStarts.size + 1
        if (bars % lines != 0) return null
        val changeAt = changes.withIndex().associate { (index, change) -> change.from to index }
        return lineStarts.mapIndexed { index, chord ->
            chord to (changeAt[SungBarPosition(start.bar + (index + 1) * (bars / lines), 0.0)] ?: return null)
        }.takeIf { it.leavesAChangeForEach(written, changes) }
    }

    /** Whether every piece these cuts make of [written] and [changes] has a change for each of its chords. */
    private fun List<Pair<Int, Int>>.leavesAChangeForEach(written: List<WrittenChord>, changes: List<Change>) =
        (listOf(0 to 0) + this + (written.size to changes.size)).zipWithNext().all { (cut, next) -> next.second - cut.second >= next.first - cut.first }

    /**
     * Where the last lyric line reaching into the run [index] of [sung] ends in [heard]: the end of the run holding its last
     * chord, or null where the next line goes on with that chord, so that the grid does not say.
     */
    private fun linesEndOf(sung: List<List<WrittenChord>>, heard: List<List<Change>>, index: Int): SungBarPosition? {
        val line = sung[index].last().line
        val last = (index..sung.lastIndex).last { sung[it].first().line == line || it == index }
        return if (sung[last].last().line == line) heard[last].last().until else null
    }

    /** The chord changes of [bars], each until the next, silence before the first chord and after the last left out. */
    private fun changesOf(bars: List<GridPlayedBar>): List<Change> {
        val starts = bars.flatMapIndexed { barIndex, bar ->
            bar.chords.zip(bar.chordSpans).map { (chord, span) ->
                Triple(chord.name?.trim() ?: NO_CHORD, SungBarPosition(barIndex, span.start), bar.bar == 0 && span.start == 0.0)
            }
        }
        val end = SungBarPosition(bars.size, 0.0)
        val changes = starts.mapIndexed { index, (name, from, isRowStart) ->
            Change(name = name, from = from, until = starts.getOrNull(index + 1)?.second ?: end, isRowStart = isRowStart)
        }
        return changes.dropWhile { it.name == NO_CHORD }.dropLastWhile { it.name == NO_CHORD }
    }

    /** Whether this run is one change struck after the downbeat of [bars]' last bar, so its turnaround. */
    private fun List<Change>.isTurnaroundOf(bars: List<GridPlayedBar>) = size == 1 && first().from.bar == bars.lastIndex && first().from.fraction > 0.0

    /** [items] in runs of one name, in order. */
    private fun <T> mergedRuns(items: List<T>, nameOf: (T) -> String): List<List<T>> {
        val runs = mutableListOf<MutableList<T>>()
        items.forEach { item ->
            val last = runs.lastOrNull()
            if (last != null && nameOf(last.first()) == nameOf(item)) last += item else runs += mutableListOf(item)
        }
        return runs
    }
}
