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
     * [current], which was [text] when [marks] were drawn on it, with them on the lines written as the ones they were drawn
     * on, each the one of those nearest where it stood. What was drawn on a line that is gone goes with it.
     */
    public fun withMarksMoved(text: String, current: String, marks: Map<Int, List<LyricMark>>): String {
        val lines = ChordProLines.splitLines(text)
        val places = ChordProLines.splitLines(current).withIndex().groupBy({ it.value }, { it.index })
        val moved = marks.mapNotNull { (line, drawn) -> places[lines[line]]?.minByOrNull { abs(it - line) }?.let { it to drawn } }
        return withMarks(current, moved.toMap())
    }

    /**
     * [text] with the strokes of the lines of lyrics [marks] names by their written line (0-based) replaced by the ones given
     * for each, none taking them out. They are written directly above their line, whatever stood among the old ones kept;
     * every other line is kept as written, and a line whose strokes do not change changes no byte.
     */
    public fun withMarks(text: String, marks: Map<Int, List<LyricMark>>): String {
        if (marks.isEmpty()) return text
        val lines = ChordProLines.splitLines(text)
        val removed = HashSet<Int>()
        val inserted = HashMap<Int, List<String>>()
        var pending = mutableListOf<ChordProLineScanner.ScannedLine>()
        ChordProLineScanner.read(text).forEach { line ->
            when {
                line.isSourceComment -> Unit
                line.directive?.name == MARK -> pending += line
                line.directive != null || line.trimmed.isEmpty() -> Unit
                else -> {
                    val wanted = marks[line.index]
                    if (wanted != null && wanted != pending.mapNotNull { LyricMarkDirectives.read(it.directive?.value) }) {
                        pending.forEach { old -> removed += old.index until old.index + old.writtenLines.size }
                        inserted[line.index] = wanted.map(LyricMarkDirectives::lineOf)
                    }
                    pending = mutableListOf()
                }
            }
        }
        if (inserted.isEmpty()) return text
        return ChordProLines.joinLines(
            lines = lines.flatMapIndexed { index, line -> inserted[index].orEmpty() + if (index in removed) emptyList() else listOf(line) },
            original = text,
        )
    }
}
