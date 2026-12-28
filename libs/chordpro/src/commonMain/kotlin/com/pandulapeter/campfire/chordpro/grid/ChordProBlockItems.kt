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

import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * An item among a song's blocks moved and removed by its written lines, as the editor's Visual pane walks a note, a
 * picture, a tab, or a tune to its place: whatever its lines hold, they are moved and removed whole, and every other line
 * is kept. A comment is named as [ChordProBlockComments] names it; any other item by the lines the pane types it as.
 */
public object ChordProBlockItems {

    /**
     * [text] with the item written on [lines] moved past the item beside it, up ([isUp]) or down: a lyric line, a run of
     * anything else ([SongBlock.contents]), or any other line (a section's start or end line, a directive), blank lines
     * staying where they stand. It so walks out of a section into the space between two (the lead of the one after), and
     * into the next. An item that is an environment of its own (a tab, a tune), which no section can hold, passes a
     * section with an environment whole instead, and every item so passes an environment handed to another program (a
     * tune, a text block), where it would be read as that program's text. A blank line is kept between it and a section's end line above it or
     * start line below it, and a gap it leaves is not doubled. The strokes drawn on a tab, a grid, or notation go with it. Its first written line, after those, is named in [SongBlockEdit.lines].
     * Null where its lines are not in [text], they hold only blank lines, or there is nowhere to go.
     */
    public fun withItemMoved(text: String, lines: IntRange, isUp: Boolean): SongBlockEdit? {
        val written = ChordProLines.splitLines(text)
        val neighbourLine = neighbourLineOf(written, lines, isUp) ?: return null
        val first = LyricMarkLines.itemStartOf(written, lines.first)
        val blocks = ChordProSongBlocks.blocksOf(text)
        val units = blocks.flatMap { block ->
            block.lines.filter { it.lyrics != null }.map { it.firstLine..it.lastLine } + block.contents.map { LyricMarkLines.itemStartOf(written, it.line)..it.lastLine }
        }
        val isEnvironment = ChordProSongBlocks.isStartLine(written[lines.first])
        val unitOf = { line: Int ->
            blocks.firstOrNull { block ->
                (isEnvironment || !block.isLyricSection) && block.environment != null && line in block.firstLine..block.lastLine &&
                    first !in block.firstLine..block.lastLine
            }
                ?.let { it.firstLine..it.lastLine }
                ?: units.firstOrNull { line in it }
                ?: line..line
        }
        val neighbour = unitOf(neighbourLine)
        val ended = ChordProContinuations.endedAt(written, maxOf(lines.last, neighbour.last))
        val moved = ended.subList(first, lines.last + 1)
        val before = ended.subList(0, first)
        val after = ended.subList(lines.last + 1, ended.size)
        // A gap the item stood alone in closes behind it, and one it leaves at the song's end goes.
        val closed = if (before.lastOrNull()?.isBlank() == true && after.firstOrNull()?.isBlank() == true) 1 else 0
        // What the item's start line ended would go on in the lines after it, and what it leaves open itself in those it lands
        // above; the first rows of a tab cut by a `#` line or a picture, an item without the rest, close nothing, nor does
        // what lands between such rows.
        val isWhole = isEnvironment && !BlockEndings.isInsideRun(written, lines.last + 1)
        val above = if (isWhole) BlockEndings.endedBefore(before, after) else before
        val rest = if (after.isEmpty()) before.dropLastWhile { it.isBlank() } else above + after.drop(closed)
        val at = if (isUp) neighbour.first else neighbour.last + 1 - moved.size - closed + above.size - before.size
        val placed = if (isWhole && !BlockEndings.isInsideRun(rest, at)) BlockEndings.endedBefore(moved, rest.drop(at)) else moved
        val aboveIsEnd = rest.getOrNull(at - 1)?.let(BlockEndings::isEndLine) == true
        val belowIsStart = rest.drop(at).firstOrNull { !LyricMarkLines.isStroke(it) }?.let(ChordProSongBlocks::isStartLine) == true
        val inserted = (if (aboveIsEnd) listOf("") else emptyList()) + placed + (if (belowIsStart) listOf("") else emptyList())
        val result = rest.subList(0, at) + inserted + rest.subList(at, rest.size)
        return SongBlockEdit(ChordProLines.joinLines(result, text), lines = listOf(at + (if (aboveIsEnd) 1 else 0) + lines.first - first))
    }

    /**
     * Whether the item written on [lines] has somewhere to go, up ([isUp]) or down, so that [withItemMoved] moves it: false
     * at the song's ends, and where its lines are not in [text] or hold only blank lines.
     */
    public fun canItemMove(text: String, lines: IntRange, isUp: Boolean): Boolean = neighbourLineOf(ChordProLines.splitLines(text), lines, isUp) != null

    /** The line nearest the item written on [lines] that is not blank, up to the header or down to the song's end; null where there is none. */
    private fun neighbourLineOf(written: List<String>, lines: IntRange, isUp: Boolean): Int? {
        if (lines.isEmpty() || lines.last !in written.indices || written.subList(lines.first, lines.last + 1).all { it.isBlank() }) return null
        val candidates = if (isUp) {
            LyricMarkLines.itemStartOf(written, lines.first) - 1 downTo ChordProHeaderLayout.bodyStartIndex(written)
        } else {
            lines.last + 1..written.lastIndex
        }
        return candidates.firstOrNull { written[it].isNotBlank() }
    }

    /**
     * [text] without the item written on [lines] and the strokes drawn on it, a gap it stood alone in not doubled, nor left at the song's end. Null
     * where its lines are not in [text].
     */
    public fun withItemRemoved(text: String, lines: IntRange): String? {
        val written = ChordProLines.splitLines(text)
        if (lines.isEmpty() || lines.first < 0 || lines.last !in written.indices) return null
        val before = written.subList(0, LyricMarkLines.itemStartOf(written, lines.first))
        val after = written.subList(lines.last + 1, written.size)
        // At the song's end the gap before it goes too, the file ending where it ended.
        if (after.isEmpty()) return ChordProLines.joinLines(before.dropLastWhile { it.isBlank() }, text)
        val closed = if (before.lastOrNull()?.isBlank() == true && after.first().isBlank()) 1 else 0
        val isWhole = ChordProSongBlocks.isStartLine(written[lines.first]) && !BlockEndings.isInsideRun(written, lines.last + 1)
        val above = if (isWhole) BlockEndings.endedBefore(before, after) else before
        return ChordProLines.joinLines(above + after.drop(closed), text)
    }
}
