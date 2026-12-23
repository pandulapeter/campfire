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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives

/** The strokes drawn on a song's lines of lyrics ([LyricMark]), written into its text. */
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

    /**
     * [current], which was [text] when strokes were drawn on the written lines [lines] of it (0-based), with the strokes
     * [marksOf] gives each of them, asked with the line in [text] and the strokes it has in [current]. A line that moved, or
     * whose chords changed, is found by its words ([MovedLines]), the strokes' own lines not counted. What was drawn on a line that
     * is gone goes with it.
     */
    public fun withMarksMoved(text: String, current: String, lines: Set<Int>, marksOf: (line: Int, marks: List<LyricMark>) -> List<LyricMark>): String {
        if (lines.isEmpty()) return current
        val before = writtenLinesOf(text)
        val after = writtenLinesOf(current)
        val there = marksIn(current)
        val drawn = before.indices.filterTo(HashSet()) { before[it].index in lines }
        val moved = MovedLines.placesOf(before.map { it.value }, after.map { it.value }, drawn).entries.associate { (from, to) ->
            after[to].index to marksOf(before[from].index, there[after[to].index].orEmpty())
        }
        return withMarks(current, moved)
    }

    /** The written lines of [text] that are no strokes. */
    private fun writtenLinesOf(text: String): List<IndexedValue<String>> {
        val strokes = strokeLinesOf(text)
        return ChordProLines.splitLines(text).withIndex().filter { it.index !in strokes }
    }

    /** The written lines of [text] (0-based) that are strokes, those on no line of lyrics and those that cannot be read too. */
    private fun strokeLinesOf(text: String): Set<Int> {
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

    /** The strokes on each written line of lyrics of [text] (0-based) that has any, as the page draws them. */
    public fun marksIn(text: String): Map<Int, List<LyricMark>> {
        val marks = HashMap<Int, List<LyricMark>>()
        forEachPiece(text, ChordProParser.readAsWritten(text).song) { _, lyrics, _ ->
            lyrics.forEach { (written, line) -> if (written != null && line.marks.isNotEmpty()) marks[written.line] = line.marks }
        }
        return marks
    }

    /** Calls [action] with every line of [text] that holds more than a directive, and the lines of strokes waiting for it. */
    private inline fun forEachMarkable(text: String, action: (line: ChordProLineScanner.ScannedLine, strokes: List<ChordProLineScanner.ScannedLine>) -> Unit) {
        var pending = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            when {
                line.isSourceComment -> Unit
                line.directive?.name == MARK -> pending += line
                // Strokes left at a section's end are nobody's, as the parser has them.
                line.directive?.let { ChordProEnvironments.endOfEnvironment(it.name) } != null -> pending = mutableListOf()
                line.directive != null || line.trimmed.isEmpty() -> Unit
                else -> {
                    action(line, pending)
                    pending = mutableListOf()
                }
            }
        }
    }

    /**
     * [text] with the strokes of the lines of lyrics [marks] names by their written line (0-based) replaced by the ones given
     * for each, none taking them out. They are written directly above their line, whatever stood among the old ones kept;
     * every other line is kept as written, and a line whose strokes do not change changes no byte. A stroke that stays is
     * written as it was, and one that cannot be read is never taken out: a later version may say more of either.
     */
    public fun withMarks(text: String, marks: Map<Int, List<LyricMark>>): String {
        if (marks.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val removed = HashSet<Int>()
        val inserted = HashMap<Int, List<String>>()
        forEachMarkable(text) { line, pending ->
            val wanted = marks[line.index]
            val old = pending.mapNotNull { stroke -> LyricMarkDirectives.read(stroke.directive?.value)?.let { it to stroke } }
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
