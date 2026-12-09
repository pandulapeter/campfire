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

/** Which chord over a sung section's lyrics is heard when, as [ChordProSungBars.of] matches them. */
public data class SungBars(val chords: List<SungChord>) {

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
 */
public object ChordProSungBars {

    private const val NO_CHORD = "N.C."

    /**
     * Each chord of [lines] (a section's lines, every piece of it in order; annotations and marks are no chords) with the
     * part of [bars] (a grid's heard bars) it is heard over, or null where the two do not match one to one. A run of one
     * chord written as often as the grid writes it pairs each with its own; otherwise each takes the whole run.
     */
    public fun of(lines: List<ChordProLine>, bars: List<GridPlayedBar>): SungBars? {
        val sung = mergedRuns(lyricChordsOf(lines)) { it.name }
        val heard = mergedRuns(changesOf(bars)) { it.name }
        if (sung.isEmpty() || sung.size != heard.size || sung.indices.any { sung[it].first().name != heard[it].first().name }) return null
        val chords = sung.indices.flatMap { index ->
            val written = sung[index]
            val changes = heard[index]
            written.mapIndexed { position, chord ->
                val pieces = if (written.size == changes.size) listOf(changes[position]) else changes
                SungChord(line = chord.line, chord = chord.chord, from = pieces.first().from, until = pieces.last().until)
            }
        }
        return SungBars(chords)
    }

    /** Whether the chords of [lines] are the chord changes of [bars] ([of]): a grid the section can be sung over. */
    public fun matches(lines: List<ChordProLine>, bars: List<GridPlayedBar>): Boolean = of(lines, bars) != null

    private class WrittenChord(val name: String, val line: Int, val chord: Int)

    private class Change(val name: String, val from: SungBarPosition, val until: SungBarPosition)

    private fun lyricChordsOf(lines: List<ChordProLine>) = lines.flatMapIndexed { lineIndex, line ->
        (line as? ChordProLine.Lyrics)?.chords.orEmpty().mapIndexedNotNull { chordIndex, chord ->
            if (chord.isAnnotation) null else WrittenChord(name = chord.name.trim(), line = lineIndex, chord = chordIndex)
        }
    }

    /** The chord changes of [bars], each until the next, silence before the first chord and after the last left out. */
    private fun changesOf(bars: List<GridPlayedBar>): List<Change> {
        val starts = bars.flatMapIndexed { barIndex, bar ->
            bar.chords.zip(bar.chordSpans).map { (chord, span) -> (chord.name?.trim() ?: NO_CHORD) to SungBarPosition(barIndex, span.start) }
        }
        val end = SungBarPosition(bars.size, 0.0)
        val changes = starts.mapIndexed { index, (name, from) -> Change(name, from, starts.getOrNull(index + 1)?.second ?: end) }
        return changes.dropWhile { it.name == NO_CHORD }.dropLastWhile { it.name == NO_CHORD }
    }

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
