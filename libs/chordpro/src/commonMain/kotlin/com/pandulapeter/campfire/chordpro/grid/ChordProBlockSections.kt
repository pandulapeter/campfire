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

import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * Lyric sections added to a song's blocks ([ChordProSongBlocks.blocksOf]), as the editor's Visual pane adds them. Each
 * edit keeps every line it does not touch and the tempo and time signature every other block plays in
 * ([ChordProBlockTimings]), and says where what it wrote landed ([SongBlockEdit]); one naming no block gives null.
 */
public object ChordProBlockSections {

    /**
     * [text] with an empty section of the environment [environment] (`verse`, `pre-chorus`) labelled [label] (none where
     * null or blank, written as [ChordProSongBlocks.withBlockRenamed] writes one): its start line and its end line, a
     * blank line between it and each neighbour. It goes right after the block [after], else (null) before the song's
     * first block, or after the header of a song with none.
     */
    public fun withSectionInserted(text: String, after: Int?, environment: String, label: String?): SongBlockEdit? {
        val (start, end) = ChordProSongBlocks.environmentLinesOf(environment, label) ?: return null
        val blocks = ChordProSongBlocks.blocksOf(text)
        if (after != null && after !in blocks.indices) return null
        val lines = ChordProLines.splitLines(text).let { if (text.isEmpty()) emptyList() else it }
        val section = listOf(start, end)
        val written = when {
            after != null -> ChordProSongBlocks.withLinesAfter(lines, blocks[after].lastLine, section)
            blocks.isNotEmpty() -> withLinesBefore(lines, blocks.first().leadLine, section)
            else -> lines.dropLastWhile { it.isBlank() }.let { header -> if (header.isEmpty()) section else header + "" + section }
        }
        val place = after?.plus(1) ?: 0
        val origins = blocks.indices.toMutableList<Int?>().apply { add(place, null) }
        return SongBlockEdit(ChordProBlockTimings.withTimingsKept(text, ChordProLines.joinLines(written, text), origins), blocks = listOf(place))
    }

    /**
     * [text] with the block [block] cut before its line [line] (a place among its [SongBlock.lines] past the first): the
     * lines from there on become a section of the environment [environment] labelled [label] right after it, the first
     * part keeping its kind and name. An environment gets an end line after its last line before the cut (blank lines
     * there kept between the two, one written where none is), and its own end line ends the new one; a paragraph or a
     * Campfire 3 heading is cut by the new section's start line, its end line written after the block's last line.
     */
    public fun withBlockSplit(text: String, block: Int, line: Int, environment: String, label: String?): SongBlockEdit? {
        val (start, end) = ChordProSongBlocks.environmentLinesOf(environment, label) ?: return null
        val split = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        if (line !in 1 until split.lines.size) return null
        val lines = ChordProLines.splitLines(text)
        // A stanza gap named is cut at the line after it, so that the blank lines stay between the two parts.
        val cut = split.lines[line].let { if (it.lyrics == null) split.lines[line + 1] else it }.line
        var firstEnd = cut
        while (firstEnd > split.firstLine && lines[firstEnd - 1].isBlank()) firstEnd--
        val gap = lines.subList(firstEnd, cut).ifEmpty { listOf("") }
        val rest = lines.subList(cut, split.lastLine + 1)
        val second = when {
            split.environment == null -> rest + end
            ChordProSongBlocks.isEndLine(lines[split.lastLine]) -> rest.dropLast(1) + end
            else -> rest
        }
        val firstPart = lines.subList(0, firstEnd) + listOfNotNull(split.environment?.let { "{end_of_$it}" })
        val written = firstPart + gap + start + second + lines.subList(split.lastLine + 1, lines.size)
        return SongBlockEdit(ChordProLines.joinLines(written, text), blocks = listOf(block + 1))
    }

    /**
     * [text] with the block [block] merged into the block right above it: its lines appended to that block's as lines
     * that follow on (no blank line between), its start and end lines (or heading) taken out, the `{tempo}` and `{time}`
     * lines between the two left where they stand. Null unless both are lyric sections holding no grid, nothing else
     * stands between them, and, where the one above is a paragraph or a Campfire 3 heading (which a blank line ends),
     * the merged block holds no stanza gap.
     */
    public fun withBlockMerged(text: String, block: Int): SongBlockEdit? {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val (above, below) = listOf(blocks.getOrNull(block - 1), blocks.getOrNull(block)).map { found ->
            found?.takeIf { it.isLyricSection && it.recall == null && it.grids.isEmpty() } ?: return null
        }
        val lines = ChordProLines.splitLines(text)
        val between = lines.subList(above.lastLine + 1, below.firstLine)
        if (between.any { it.isNotBlank() && ChordProSectionTimings.kindOf(it) == null }) return null
        val opening = ChordProSongBlocks.openingLineOf(text, below)
        val hasEnd = below.environment != null && ChordProSongBlocks.isEndLine(lines[below.lastLine])
        val content = lines.subList(below.firstLine, ChordProSongBlocks.startLineOf(text, below)) +
            lines.subList(opening, if (hasEnd) below.lastLine else below.lastLine + 1)
        val joined = content.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (above.environment == null && joined.any { it.isBlank() }) return null
        val aboveEnds = above.environment != null && ChordProSongBlocks.isEndLine(lines[above.lastLine])
        val aboveLast = if (aboveEnds) above.lastLine - 1 else above.lastLine
        val aboveLines = lines.subList(0, aboveLast + 1).dropLastWhile { it.isBlank() }
        val written = aboveLines + between.filter { it.isNotBlank() } + joined + listOfNotNull(lines[above.lastLine].takeIf { aboveEnds }) +
            lines.subList(below.lastLine + 1, lines.size)
        return SongBlockEdit(ChordProLines.joinLines(written, text), blocks = listOf(block - 1))
    }

    /** [lines] with [added] before the line [before], a blank line after them, and one before them where a line precedes. */
    internal fun withLinesBefore(lines: List<String>, before: Int, added: List<String>): List<String> {
        val leading = if (lines.getOrNull(before - 1)?.isNotBlank() == true) listOf("") else emptyList()
        return lines.subList(0, before) + leading + added + "" + lines.subList(before, lines.size)
    }
}
