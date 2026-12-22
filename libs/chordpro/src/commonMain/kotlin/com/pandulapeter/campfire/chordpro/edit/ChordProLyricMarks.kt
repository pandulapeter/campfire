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
import com.pandulapeter.campfire.chordpro.model.LyricMark
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.LyricMarkDirectives
import kotlin.math.abs

/** The strokes drawn on a song's lines of lyrics ([LyricMark]), written into its text. */
public object ChordProLyricMarks {

    /**
     * The lines of lyrics of every section of [text], in order, from each of its pieces on, by where that piece stands among
     * the top-level blocks of the song `ChordProParser.parse` reads; under a recall's place, those of the chorus it repeats,
     * so that a stroke drawn on either is the same stroke. A piece with no lyrics from it on, and a recall that repeats
     * nothing, is left out.
     */
    public fun lyricLinesOf(text: String): Map<Int, List<SongBlockLine>> {
        val reading = ChordProParser.readAsWritten(text)
        val lines = HashMap<Int, List<SongBlockLine>>()
        ChordProSongBlocks.blocksOf(text).filter { it.section != null }.forEach { block ->
            var remaining = block.lines.filter { it.lyricIndex != null }
            block.pieces.forEach { piece ->
                if (remaining.isNotEmpty()) lines[piece] = remaining
                remaining = remaining.drop((reading.song.blocks[piece] as? ChordProBlock.Section)?.lines.orEmpty().count { it is ChordProLine.Lyrics })
            }
        }
        reading.recalledFrom.forEach { (recall, chorus) -> lines[chorus]?.let { lines[recall] = it } }
        return lines
    }

    /**
     * [current], which was [text] when strokes were drawn on the written lines [lines] of it (0-based), with the strokes
     * [marksOf] gives each of them, asked with the line in [text] and the strokes it has in [current]. A line that moved is
     * found by its words, the one of those nearest where it stood, the strokes' own lines not counted. What was drawn on a line
     * that is gone goes with it.
     */
    public fun withMarksMoved(text: String, current: String, lines: Set<Int>, marksOf: (line: Int, marks: List<LyricMark>) -> List<LyricMark>): String {
        if (lines.isEmpty()) return current
        val places = HashMap<String, MutableList<IndexedValue<Int>>>()
        writtenLinesOf(current).forEachIndexed { place, (index, line) -> places.getOrPut(line) { mutableListOf() } += IndexedValue(place, index) }
        val there = marksIn(current)
        val moved = writtenLinesOf(text).withIndex().mapNotNull { (place, written) ->
            if (written.index !in lines) return@mapNotNull null
            places[written.value]?.minByOrNull { abs(it.index - place) }?.let { it.value to marksOf(written.index, there[it.value].orEmpty()) }
        }
        return withMarks(current, moved.toMap())
    }

    /** The written lines of [text] that are no strokes. */
    private fun writtenLinesOf(text: String): List<IndexedValue<String>> {
        val strokes = HashSet<Int>()
        ChordProLineScanner.read(text).forEach { line -> if (line.directive?.name == MARK) strokes += line.index until line.index + line.writtenLines.size }
        return ChordProLines.splitLines(text).withIndex().filter { it.index !in strokes }
    }

    /** The strokes standing above each written line of [text] (0-based) that has any. */
    public fun marksIn(text: String): Map<Int, List<LyricMark>> {
        val marks = HashMap<Int, List<LyricMark>>()
        forEachMarkable(text) { line, strokes -> strokes.mapNotNull { LyricMarkDirectives.read(it.directive?.value) }.takeIf { it.isNotEmpty() }?.let { marks[line.index] = it } }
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
