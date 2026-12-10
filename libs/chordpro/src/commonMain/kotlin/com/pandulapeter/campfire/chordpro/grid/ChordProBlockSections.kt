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

    /** [lines] with [added] before the line [before], a blank line after them, and one before them where a line precedes. */
    internal fun withLinesBefore(lines: List<String>, before: Int, added: List<String>): List<String> {
        val leading = if (lines.getOrNull(before - 1)?.isNotBlank() == true) listOf("") else emptyList()
        return lines.subList(0, before) + leading + added + "" + lines.subList(before, lines.size)
    }
}
