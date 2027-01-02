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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/** Where the lines and the runs of a text that strokes are drawn on are in the text it was changed into, and what the strokes are there. */
internal object MarkPlaces {

    /** Where each of [lines], written lines of [text] drawn on, is in [current], what is gone left out; [runs] and [runsNow] are those of the two. */
    fun movedLines(text: String, current: String, lines: Set<Int>, runs: List<WrittenDrawnRun>, runsNow: List<WrittenDrawnRun>): Map<Int, Int> {
        val before = writtenLinesOf(text)
        val after = writtenLinesOf(current)
        val drawnRuns = runs.filter { it.start in lines }
        val runLines = drawnRuns.flatMapTo(HashSet()) { it.lines }
        val runStarts = drawnRuns.mapTo(HashSet()) { it.start }
        val wanted = before.indices.filterTo(HashSet()) { place -> before[place].index.let { it in runLines || it in lines && it !in runStarts } }
        val places = MovedLines.placesOf(before.map { it.value }, after.map { it.value }, wanted).entries.associate { (from, to) -> before[from].index to after[to].index }
        return places.filterKeys { it !in runLines } + movedRuns(drawnRuns, runs, runsNow, places)
    }

    /** What a stroke is on each of [pairs], a run of [text] and the one it is in [current], one whose lines are the same left out. */
    fun moversOf(
        text: String,
        current: String,
        pairs: List<Pair<WrittenDrawnRun, WrittenDrawnRun>>,
    ): List<Triple<WrittenDrawnRun, WrittenDrawnRun, (LyricMark) -> LyricMark>> {
        val changed = pairs.filter { (run, runNow) -> run.words != runNow.words }
        if (changed.isEmpty()) return emptyList()
        val pieces = DrawnRunPlaces.piecesIn(ChordProParser.parse(text).blocks)
        val piecesNow = DrawnRunPlaces.piecesIn(ChordProParser.parse(current).blocks)
        return changed.map { (run, runNow) ->
            val mover = DrawnRunPlaces.movedBetween(pieces[run.run].orEmpty(), piecesNow[runNow.run].orEmpty())
            Triple(run, runNow) { mark -> with(LyricMarkLines) { mark.placed { mover(mark.anchor, it) } } }
        }
    }

    /** The start line in [after] of each of [drawn], some of the runs [before], by its own, one that is gone left out; [places] is where each line they hold is now. */
    private fun movedRuns(drawn: List<WrittenDrawnRun>, before: List<WrittenDrawnRun>, after: List<WrittenDrawnRun>, places: Map<Int, Int>): Map<Int, Int> {
        val byLine = HashMap<Int, WrittenDrawnRun>()
        after.forEach { run -> run.lines.forEach { byLine[it] = run } }
        val moved = HashMap<Int, WrittenDrawnRun>()
        val taken = HashSet<WrittenDrawnRun>()
        fun take(run: WrittenDrawnRun, now: WrittenDrawnRun) {
            moved[run.start] = now
            taken += now
        }
        // Two tunes opening with the same lines, or two grids sharing bars, may have changed places, which most of their lines do not tell.
        val equalBefore = before.groupBy { it.run.kind to it.words }
        val equalAfter = after.groupBy { it.run.kind to it.words }
        drawn.forEach { run ->
            val equal = run.run.kind to run.words
            equalAfter[equal]?.takeIf { it.size == equalBefore.getValue(equal).size }?.let { take(run, it[equalBefore.getValue(equal).indexOf(run)]) }
        }
        drawn.filter { it.start !in moved }.forEach { run ->
            val found = run.lines.mapNotNull { places[it]?.let(byLine::get) }.groupingBy { it }.eachCount().maxByOrNull { it.value } ?: return@forEach
            if (found.value * 2 > run.lines.size && found.key.run.kind == run.run.kind && found.key !in taken) take(run, found.key)
        }
        val countsBefore = before.groupingBy { it.run.kind }.eachCount()
        val countsAfter = after.groupingBy { it.run.kind }.eachCount()
        val byRun = after.associateBy { it.run }
        drawn.filter { it.start !in moved && countsBefore[it.run.kind] == countsAfter[it.run.kind] }.forEach { run ->
            byRun[run.run]?.takeIf { it !in taken }?.let { take(run, it) }
        }
        return moved.mapValues { it.value.start }
    }

    /** The written lines of [text] that are no strokes. */
    private fun writtenLinesOf(text: String): List<IndexedValue<String>> {
        val strokes = ChordProLyricMarks.strokeLinesOf(text)
        return ChordProLines.splitLines(text).withIndex().filter { it.index !in strokes }
    }

    /** Where the strokes going down over several lines of [text] end in [current] ([LyricMark.fall]), by where its lines are. */
    class MovedFalls(text: String, current: String, places: Map<Int, Int>? = null) {
        private val lines = ChordProLyricMarks.lyricLinesBelow(ChordProLyricMarks.lyricLinesOf(text))
        private val linesNow = ChordProLyricMarks.lyricLinesBelow(ChordProLyricMarks.lyricLinesOf(current))
        private val places = places ?: movedLines(text, current, lines.keys, runs = emptyList(), runsNow = emptyList())

        /** The line of the one text the stroke [mark] on the line [from] of it goes down to, null for one staying on its line. */
        fun lastOf(mark: LyricMark, from: Int): Int? = mark.fall?.let { fall -> lines[from]?.getOrNull(fall.lines) }

        /** The stroke [mark] on the line [from] of the one, now the line [to] of the other. */
        fun moved(mark: LyricMark, from: Int, to: Int): LyricMark {
            val covered = lines[from] ?: return mark
            val coveredNow = linesNow[to] ?: return mark
            val last = LyricMarkLines.followedFall(mark.fall?.lines ?: return mark, last = covered.lastIndex, lastNow = coveredNow.lastIndex) { index ->
                places[covered[index]]?.let { coveredNow.binarySearch(it) }?.takeIf { it > 0 }
            }
            return with(LyricMarkLines) { mark.fallingTo(last) }
        }
    }
}
