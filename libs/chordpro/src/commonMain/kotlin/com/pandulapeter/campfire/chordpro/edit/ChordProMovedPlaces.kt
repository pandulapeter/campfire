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
 * A run is found as [ChordProLyricMarks.withMarksMoved] finds it, and a line of lyrics by its words, whatever its chords, else by
 * what is left of them where it stood. That may be wrong: a place from here is for showing, never for writing into the song. Where
 * a line is never depends on what else was put on the song. Made once for a pair of texts, off the main thread.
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
        val written = linesBefore.map(lyricsBefore::getValue)
        val writtenNow = linesNow.map(lyricsNow::getValue)
        val places = placesOf(written, writtenNow)
        lyrics = linesBefore.indices.filter { places[it] >= 0 }.associate { linesBefore[it] to linesNow[places[it]] }
        changes = linesBefore.indices.filter { places[it] >= 0 && written[it].text != writtenNow[places[it]].text }
            .mapNotNull { line -> LineRewording.of(written[line].text, writtenNow[places[line]].text)?.let { linesBefore[line] to it } }.toMap()
        falls = MarkPlaces.MovedFalls(text, current, places = lyrics)
    }

    /** The written line the line [line] of the text before is now, null where it is gone, or was nothing anything can be put on. */
    public fun lineOf(line: Int): Int? = lyrics[line] ?: runs[line]

    /** What the stroke [mark] on the line [line] of the text before is where that line is now: on the same letters or note, and down to the same line. */
    public fun markOf(line: Int, mark: LyricMark): LyricMark {
        movers[line]?.let { return it(mark) }
        val lineNow = lyrics[line] ?: return mark
        val placed = with(LyricMarkLines) { mark.placed { placeIn(line, it) } }
        val last = falls.lastOf(mark, line)?.takeIf(lyrics::containsKey)
        val ending = if (last == null) placed else placed.copy(fall = placed.fall?.let { fall -> fall.copy(position = fall.position?.let { placeIn(last, it) }) })
        return falls.moved(ending, from = line, to = lineNow)
    }

    private fun placeIn(line: Int, position: Int) = changes[line]?.moved(position) ?: position

    /**
     * Where each line of [before] is in [after], -1 for one that is gone. Lines with the letters they had are found first, and
     * the others between them, so that one of several alike is mostly told from the rest by the words around it. A row of chords
     * alone that is not there went elsewhere with its part, and is known by its chords.
     */
    private fun placesOf(before: List<ChordProLine.Lyrics>, after: List<ChordProLine.Lyrics>): IntArray {
        val places = IntArray(before.size) { -1 }
        fun find(nameOf: (ChordProLine.Lyrics) -> String?) {
            val taken = places.toSet()
            val missing = before.indices.filter { places[it] < 0 && nameOf(before[it]) != null }
            val free = after.indices.filter { it !in taken && nameOf(after[it]) != null }
            MovedLines.placesOf(missing.map { nameOf(before[it]).orEmpty() }, free.map { nameOf(after[it]).orEmpty() }, missing.indices.toSet(), wordsOf = { it })
                .forEach { (line, place) -> places[missing[line]] = free[place] }
        }
        with(RewordedLines) {
            find { line -> if (line.isOfChordsAlone) null else LineRewording.lettersOf(line.text).ifEmpty { line.text } }
            of(before, after, places).forEach { (line, place) -> places[line] = place }
            find { line -> if (line.isOfChordsAlone) line.chords.joinToString(" ") { it.name } else null }
        }
        return places
    }

    /** Every line of lyrics of [text], a continued one whole, by where it is written. */
    private fun lyricsOf(text: String): Map<Int, ChordProLine.Lyrics> = buildMap {
        ChordProLyricMarks.lyricLinesOf(text).values.forEach { section -> section.forEach { line -> line.lyrics?.let { put(line.line, it) } } }
    }
}
