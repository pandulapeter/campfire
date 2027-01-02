/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2027.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.LyricMark

/**
 * Where what was put on the lines of [text] stands in [current], the text it was changed into since: for what is kept beside a
 * song and placed anew at every reading. A line is a written line (0-based) as [ChordProLyricMarks] has them, of lyrics or the start
 * line of a tab, a grid, or notation, a hidden grid's too; the strokes in either text count as lines and are otherwise passed over.
 *
 * Lines are found as [ChordProLyricMarks.withMarksMoved] finds them, and a line of lyrics that was reworded too, by what is left
 * of its words, which may be wrong: a place from here is for showing, never for writing into the song. Where a line is never
 * depends on what else was put on the song. Made once for a pair of texts, off the main thread.
 */
public class ChordProMovedPlaces(text: String, current: String) {

    private val runs: Map<Int, Int>
    private val lyrics: Map<Int, Int>
    private val changes: Map<Int, LineRewording>
    private val movers: Map<Int, (LyricMark) -> LyricMark>
    private val falls: MarkPlaces.MovedFalls

    init {
        val runsBefore = WrittenDrawnRun.allOf(text)
        val runsNow = WrittenDrawnRun.allOf(current)
        runs = MarkPlaces.movedLines(text, current, runsBefore.mapTo(HashSet()) { it.start }, runsBefore, runsNow)
        val now = runsNow.associateBy { it.start }
        movers = MarkPlaces.moversOf(text, current, runsBefore.mapNotNull { run -> runs[run.start]?.let(now::get)?.let { run to it } })
            .associate { (run, _, mover) -> run.start to mover }

        val lyricsBefore = lyricsOf(text)
        val lyricsNow = lyricsOf(current)
        val linesBefore = lyricsBefore.keys.sorted()
        val linesNow = lyricsNow.keys.sorted()
        val moved = MarkPlaces.movedLines(text, current, lyricsBefore.keys, runs = emptyList(), runsNow = emptyList())
        val places = IntArray(linesBefore.size) { line -> moved[linesBefore[line]]?.let(linesNow::binarySearch)?.coerceAtLeast(-1) ?: -1 }
        val reworded = RewordedLines.of(before = linesBefore.map { lyricsBefore.getValue(it).text }, after = linesNow.map { lyricsNow.getValue(it).text }, places = places)
        changes = reworded.entries.associate { (line, found) -> linesBefore[line] to found.change }
        lyrics = linesBefore.indices.mapNotNull { line -> (reworded[line]?.place ?: places[line]).takeIf { it >= 0 }?.let { linesBefore[line] to linesNow[it] } }.toMap()
        falls = MarkPlaces.MovedFalls(text, current, reworded = lyrics.filterKeys(changes::containsKey))
    }

    /** The written line the line [line] of the text before is now, null where it is gone, or was nothing anything can be put on. */
    public fun lineOf(line: Int): Int? = lyrics[line] ?: runs[line]

    /** What the stroke [mark] on the line [line] of the text before is where that line is now: on the same letters or note, and down to the same line. */
    public fun markOf(line: Int, mark: LyricMark): LyricMark {
        movers[line]?.let { return it(mark) }
        val lineNow = lyrics[line] ?: return mark
        return falls.moved(changes[line]?.let { change -> with(LyricMarkLines) { mark.placed(change::moved) } } ?: mark, from = line, to = lineNow)
    }

    private fun lyricsOf(text: String): Map<Int, ChordProLine.Lyrics> = buildMap {
        ChordProLyricMarks.lyricLinesOf(text).values.forEach { section -> section.forEach { line -> line.lyrics?.let { put(line.line, it) } } }
    }
}
