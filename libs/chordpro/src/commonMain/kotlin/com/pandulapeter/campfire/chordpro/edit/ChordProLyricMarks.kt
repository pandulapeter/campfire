/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.DrawnRun
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineOffsets
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives

/**
 * The strokes drawn on a song's lines of lyrics, tabs, grids, and notation ([LyricMark]), written into its text. Everywhere here
 * a line drawn on is a written line (0-based): that of the lyrics, or the start line of a [DrawnRun].
 */
public object ChordProLyricMarks {

    /**
     * The lines of lyrics of every section of [text], in order, from each of its pieces on, by where that piece stands among
     * the top-level blocks of the song `ChordProParser.parse` reads; under a recall's place, those of the chorus it repeats,
     * so that a stroke drawn on either is the same stroke. A piece with no lyrics from it on, and a recall that repeats
     * nothing, is left out.
     */
    public fun lyricLinesOf(text: String): Map<Int, List<SongBlockLine>> {
        val lines = HashMap<Int, List<SongBlockLine>>()
        val reading = ChordProParser.readAsWritten(text)
        forEachPiece(text, reading.song) { piece, _, fromIt -> if (fromIt.isNotEmpty()) lines[piece] = fromIt }
        reading.recalledFrom.forEach { (recall, chorus) -> lines[chorus]?.let { lines[recall] = it } }
        return lines
    }

    /** The start line of every tab, grid, and block of notation of [text] that is drawn: no hidden grid's. */
    public fun drawnRunsOf(text: String): Map<DrawnRun, Int> = WrittenDrawnRun.allOf(text).filterNot { it.isHidden }.associate { it.run to it.start }

    /** The written lines among [lines] of the strokes standing right above the line [line], the ones drawn on it. */
    public fun strokesAbove(lines: List<String>, line: Int): List<String> = lines.subList(LyricMarkLines.startOf(lines, line), line)

    /** Whether the written line [line] is a stroke, one that cannot be read included. */
    public fun isStroke(line: String): Boolean = LyricMarkLines.isStroke(line)

    /**
     * Where a line of its own put into [text] at [offset] goes: before the strokes of the line starting there, or, on a
     * stroke, before the first of those it stands among, since nothing may part strokes from what they are drawn on. Where a
     * line goes on in the next, nothing may come between the two either: at the end of a half it goes after the last one, and
     * at the start of a later half before the first. [offset] itself anywhere else.
     */
    public fun ownLineOffset(text: String, offset: Int): Int {
        val lines = ChordProLines.splitLines(text)
        val line = ChordProLineOffsets.lineOf(text, offset)
        val read = ChordProLineScanner.read(lines).firstOrNull { it.index + it.writtenLines.size > line }?.takeIf { it.writtenLines.size > 1 }
        if (read != null) {
            val lastHalf = read.index + read.writtenLines.lastIndex
            val start = ChordProLineOffsets.lineStartOf(text, line)
            if (line > read.index && offset == start) return ownLineOffset(text, ChordProLineOffsets.lineStartOf(text, read.index))
            if (line < lastHalf && offset == ChordProLineOffsets.lineEndOf(text, start)) return ChordProLineOffsets.lineEndOf(text, ChordProLineOffsets.lineStartOf(text, lastHalf))
        }
        val isOnStroke = lines.getOrNull(line)?.let(::isStroke) == true
        if (!isOnStroke && offset != ChordProLineOffsets.lineStartOf(text, line)) return offset
        return ChordProLineOffsets.lineStartOf(text, LyricMarkLines.startOf(lines, minOf(line, lines.size)))
    }

    /**
     * [current], which was [text] when strokes were drawn on the written lines [lines] of it (0-based), with the strokes
     * [marksOf] gives each of them, asked with the line in [text], the strokes it has in [current], and what a stroke on it in
     * [text] is in [current], on the same note, or down to the same line of lyrics. A line that moved, or
     * whose chords changed, is found by its words ([MovedLines]), the strokes' own lines not counted, and
     * a run by all of the lines it holds, else by most of them, or, where they changed (a tab moved to another key), as the same one of as many.
     * What was drawn on a line or a run that is gone goes with it.
     */
    public fun withMarksMoved(
        text: String,
        current: String,
        lines: Set<Int>,
        marksOf: (line: Int, marks: List<LyricMark>, moved: (LyricMark) -> LyricMark) -> List<LyricMark>,
    ): String {
        if (lines.isEmpty()) return current
        val there = marksIn(current)
        val runs = WrittenDrawnRun.allOf(text)
        val runsNow = WrittenDrawnRun.allOf(current)
        val moved = movedLines(text, current, lines, runs, runsNow)
        val now = runsNow.associateBy { it.start }
        val movers = moversOf(text, current, runs.mapNotNull { run -> moved[run.start]?.let(now::get)?.let { run to it } }).associate { (run, _, mover) -> run.start to mover }
        val falls by lazy { MovedFalls(text, current) }
        return withMarks(
            text = current,
            marks = moved.entries.associate { (from, to) ->
                to to marksOf(from, there[to].orEmpty(), movers[from] ?: { mark -> if (mark.fall == null) mark else falls.moved(mark, from, to) })
            },
        )
    }

    /** Where the strokes going down over several lines of [text] end in [current] ([LyricMark.fall]). */
    private class MovedFalls(text: String, current: String) {
        private val lines = lyricLinesBelow(lyricLinesOf(text))
        private val linesNow = lyricLinesBelow(lyricLinesOf(current))
        private val places = movedLines(text, current, lines.keys, runs = emptyList(), runsNow = emptyList())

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

    /** Each line of lyrics of [sections] ([lyricLinesOf]) with it and the ones below it in its section, in order: what a stroke's [LyricMark.fall] counts. */
    public fun lyricLinesBelow(sections: Map<Int, List<SongBlockLine>>): Map<Int, List<Int>> {
        val below = HashMap<Int, List<Int>>()
        sections.values.forEach { section ->
            val lines = section.filter { it.lyrics != null }.map { it.line }
            lines.forEachIndexed { index, line -> if (line !in below) below[line] = lines.subList(index, lines.size) }
        }
        return below
    }

    /**
     * [text], what an editing of a song leaves, with every stroke on the letter, the note, the bar, or the
     * line it was on, where some before it were added or taken out since. Asked once, of the whole of an editing: a fret
     * deleted to type another would otherwise leave its strokes on the next one. [before] are the texts of the song whose
     * strokes were right, the last one first: the one in the file, and those written before it, which an undo brings back
     * the strokes of. Each stroke is moved from the first of them it stands in as it is written now; one in none of them was
     * edited itself, and stays as it is, as does one whose line is not told with confidence from the words now below it.
     */
    public fun withMarksKept(before: List<String>, text: String): String {
        if (!ChordProVocabulary.mayHold(text, MARK)) return text
        return KeptLyricMarks.kept(before, withRunMarksKept(before, text))
    }

    /**
     * [text], what an edit of a song's lines made of [before], with every stroke going down over several lines of lyrics still
     * ending on the line it did ([LyricMark.fall]). Asked after every edit of the Visual pane, which writes the strokes of the
     * line it edits anew, so that [withMarksKept] knows them no more once the editing is saved; a text typed into is left to that.
     */
    public fun withFallsFollowed(before: String, text: String): String =
        if (before == text || !ChordProVocabulary.mayHold(text, MARK)) text else KeptLyricMarks.fallsFollowed(before, text)

    private fun withRunMarksKept(before: List<String>, text: String): String {
        val written = ChordProLines.splitLines(text)
        val runsNow = WrittenDrawnRun.allOf(text)
        val left = runsNow.associateWith { run -> (LyricMarkLines.startOf(written, run.start) until run.start).toMutableSet() }.filterValues { it.isNotEmpty() }
        val edited = HashMap<Int, String>()
        before.forEach { textBefore ->
            if (left.values.all { it.isEmpty() } || !ChordProVocabulary.mayHold(textBefore, MARK)) return@forEach
            val writtenBefore = ChordProLines.splitLines(textBefore)
            val runs = WrittenDrawnRun.allOf(textBefore)
            val strokes = runs.associateWith { strokesAbove(writtenBefore, it.start) }.filterValues { it.isNotEmpty() }
            val moved = movedLines(textBefore, text, strokes.keys.mapTo(HashSet()) { it.start }, runs, runsNow)
            val now = left.keys.associateBy { it.start }
            val pairs = strokes.keys.mapNotNull { run -> moved[run.start]?.let(now::get)?.let { run to it } }
            // A part duplicated and then edited is no part there was, but its strokes tell which one it was made from.
            val copies = (left.keys - pairs.mapTo(HashSet()) { it.second }).mapNotNull { run ->
                val own = strokesAbove(written, run.start)
                strokes.entries.firstOrNull { it.key.run.kind == run.run.kind && it.value == own }?.let { it.key to run }
            }
            val movers = moversOf(textBefore, text, pairs + copies).associate { (run, runNow, mover) -> (run to runNow) to mover }
            (pairs + copies).forEach { pair ->
                val known = strokes.getValue(pair.first).toSet()
                left.getValue(pair.second).filter { written[it] in known }.forEach { line ->
                    left.getValue(pair.second) -= line
                    val mark = LyricMarkLines.markOf(written[line])?.takeIf { it.anchor != LyricMark.Anchor.CHARACTER }
                    val markNow = mark?.let { movers[pair]?.invoke(it) }
                    if (markNow != null && markNow != mark) edited[line] = LyricMarkDirectives.withPlaces(written[line], markNow)
                }
            }
        }
        return if (edited.isEmpty()) text else ChordProLines.joinLines(written.mapIndexed { index, line -> edited[index] ?: line }, text)
    }

    /** Where each of [lines], written lines of [text] drawn on, is in [current], what is gone left out; [runs] and [runsNow] are those of the two. */
    private fun movedLines(text: String, current: String, lines: Set<Int>, runs: List<WrittenDrawnRun>, runsNow: List<WrittenDrawnRun>): Map<Int, Int> {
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
    private fun moversOf(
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
        // Two tunes opening with the same lines, or two grids sharing bars, may have changed places, which most of their lines do not tell.
        val equalBefore = before.groupBy { it.run.kind to it.words }
        val equalAfter = after.groupBy { it.run.kind to it.words }
        drawn.forEach { run ->
            val equal = run.run.kind to run.words
            equalAfter[equal]?.takeIf { it.size == equalBefore.getValue(equal).size }?.let { moved[run.start] = it[equalBefore.getValue(equal).indexOf(run)] }
        }
        drawn.filter { it.start !in moved }.forEach { run ->
            val found = run.lines.mapNotNull { places[it]?.let(byLine::get) }.groupingBy { it }.eachCount().maxByOrNull { it.value } ?: return@forEach
            if (found.value * 2 > run.lines.size && found.key.run.kind == run.run.kind && found.key !in moved.values) moved[run.start] = found.key
        }
        val countsBefore = before.groupingBy { it.run.kind }.eachCount()
        val countsAfter = after.groupingBy { it.run.kind }.eachCount()
        drawn.filter { it.start !in moved && countsBefore[it.run.kind] == countsAfter[it.run.kind] }.forEach { run ->
            after.firstOrNull { it.run == run.run }?.takeIf { it !in moved.values }?.let { moved[run.start] = it }
        }
        return moved.mapValues { it.value.start }
    }

    /** The written lines of [text] that are no strokes. */
    private fun writtenLinesOf(text: String): List<IndexedValue<String>> {
        val strokes = strokeLinesOf(text)
        return ChordProLines.splitLines(text).withIndex().filter { it.index !in strokes }
    }

    /** The written lines of [text] (0-based) that are strokes, those on no line of lyrics and those that cannot be read too. */
    private fun strokeLinesOf(text: String): Set<Int> {
        if (!ChordProVocabulary.mayHold(text, MARK)) return emptySet()
        val strokes = HashSet<Int>()
        ChordProLineScanner.read(text).forEach { line -> if (line.directive?.name == MARK) strokes += line.index until line.index + line.writtenLines.size }
        return strokes
    }

    /** Whether [text] holds any stroke, which [withoutMarks] would take out. */
    public fun hasMarks(text: String): Boolean = strokeLinesOf(text).isNotEmpty()

    /**
     * [text] without a line for any stroke, one the page does not draw (left on no line of lyrics, or written by a later
     * version) included, so that nothing drawn on the song is left in it. What a shared link's copy does where its drawings
     * are left out; a text with no stroke returns unchanged.
     */
    public fun withoutMarks(text: String): String {
        val strokes = strokeLinesOf(text)
        return if (strokes.isEmpty()) text else ChordProLines.joinLines(ChordProLines.splitLines(text).filterIndexed { index, _ -> index !in strokes }, text)
    }

    /**
     * Calls [action] with each piece of every section of [text], which reads as [song], by its place among the song's blocks:
     * the lines it reads as lyrics, each with its written line but for a text block's prose, and the written ones from the
     * piece's first on.
     */
    private inline fun forEachPiece(
        text: String,
        song: ChordProSong,
        action: (piece: Int, lyrics: List<Pair<SongBlockLine?, ChordProLine.Lyrics>>, fromIt: List<SongBlockLine>) -> Unit,
    ) = ChordProSongBlocks.blocksOf(text).filter { it.section != null }.forEach { block ->
        val written = block.lines.filter { it.lyricIndex != null }
        val byIndex = written.associateBy { it.lyricIndex }
        var read = 0
        block.pieces.forEach { piece ->
            val lyrics = (song.blocks[piece] as? ChordProBlock.Section)?.lines.orEmpty().filterIsInstance<ChordProLine.Lyrics>()
            val first = read
            action(piece, lyrics.map { byIndex[read++] to it }, written.filter { checkNotNull(it.lyricIndex) >= first })
        }
    }

    /** The strokes on each line of [text] drawn on that has any, as the page draws them. */
    public fun marksIn(text: String): Map<Int, List<LyricMark>> {
        val marks = HashMap<Int, List<LyricMark>>()
        forEachPiece(text, ChordProParser.readAsWritten(text).song) { _, lyrics, _ ->
            lyrics.forEach { (written, line) -> if (written != null && line.marks.isNotEmpty()) marks[written.line] = line.marks }
        }
        val shown = drawnRunsOf(text).values.toSet()
        forEachMarkable(text) { line, isRun, strokes ->
            if (isRun && line.index in shown) strokes.mapNotNull { readOn(it, isRun) }.takeIf { it.isNotEmpty() }?.let { marks[line.index] = it }
        }
        return marks
    }

    /**
     * What the line [stroke] says, null where it cannot be read, or is no stroke of a run or of a line of lyrics as [isRun] has it:
     * one of lyrics is on none inside a tab or a grid.
     */
    private fun readOn(stroke: ChordProLineScanner.ScannedLine, isRun: Boolean) = LyricMarkDirectives.read(stroke.directive?.value)
        ?.takeIf { if (isRun) it.anchor != LyricMark.Anchor.CHARACTER else it.anchor == LyricMark.Anchor.CHARACTER && WrittenDrawnRun.kindOf(stroke.environment) == null }

    /**
     * Calls [action] with every line of [text] that holds more than a directive, and the lines of strokes written since the one
     * before it, whose last ones the parser may hang from it ([marksIn] says how many), and with the start line of every run
     * (isRun), and those right above it.
     */
    private inline fun forEachMarkable(text: String, action: (line: ChordProLineScanner.ScannedLine, isRun: Boolean, strokes: List<ChordProLineScanner.ScannedLine>) -> Unit) {
        var pending = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            when {
                line.isSourceComment -> Unit
                line.directive?.name == MARK -> pending += line
                line.directive?.let { ChordProEnvironments.startOfEnvironment(it.name) } != null -> if (WrittenDrawnRun.kindOf(line.environmentAfter) != null) {
                    var start = line.index
                    action(line, true, pending.takeLastWhile { stroke -> (stroke.index + stroke.writtenLines.size == start).also { start = stroke.index } })
                }
                line.directive != null || line.trimmed.isEmpty() -> Unit
                else -> {
                    action(line, false, pending)
                    pending = mutableListOf()
                }
            }
        }
    }

    /**
     * [text] with the strokes of the lines drawn on that [marks] names replaced by the ones given
     * for each, none taking them out. They are written directly above their line, whatever stood among the old ones kept;
     * every other line is kept as written, and a line whose strokes do not change changes no byte. A stroke that stays is
     * written as it was, and one that cannot be read is never taken out: a later version may say more of either.
     */
    public fun withMarks(text: String, marks: Map<Int, List<LyricMark>>): String {
        if (marks.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val removed = HashSet<Int>()
        val inserted = HashMap<Int, List<String>>()
        val shown = marksIn(text)
        forEachMarkable(text) { line, isRun, pending ->
            val wanted = marks[line.index]
            val old = pending.mapNotNull { stroke -> readOn(stroke, isRun)?.let { it to stroke } }.takeLast(shown[line.index].orEmpty().size)
            if (wanted != null && wanted != old.map { it.first }) {
                old.forEach { (_, stroke) -> removed += stroke.index until stroke.index + stroke.writtenLines.size }
                val written = old.associate { (mark, stroke) -> mark to stroke.writtenLines }
                inserted[line.index] = wanted.flatMap { written[it] ?: listOf(LyricMarkDirectives.lineOf(it)) }
            }
        }
        if (inserted.isEmpty()) return text
        return ChordProLines.joinLines(
            lines = lines.flatMapIndexed { index, line -> inserted[index].orEmpty() + if (index in removed) emptyList() else listOf(line) },
            original = text,
        )
    }
}
