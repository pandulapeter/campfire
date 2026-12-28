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

import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.SectionType

/**
 * A part of a song as its text writes it, in order ([ChordProSongBlocks.blocksOf]): a section the file writes once (its
 * pieces a comment, a picture, or a recall cut it into included), a `{chorus}` recall, or all a song without either holds
 * ([isLoose]). What the editor's Visual pane draws and moves, copies, renames, and removes whole.
 *
 * @param section Which section of the file it is, counted from 0 as [LyricSection.section] counts them; null for a recall,
 *   for an explicit lyric environment holding no line, and for a loose block (no [pieces], [recall] null), which the parser
 *   reads none of.
 * @param pieces Where its pieces stand among the top-level blocks of the song `ChordProParser.parse` reads, in order: a
 *   section's every piece, a recall itself.
 * @param recall Where a recall stands among the top-level blocks of the song `ChordProParser.parse` reads (as
 *   [LyricSection.block] names it); null for a section.
 * @param leadLine Its first written line: the first line that is not blank of what stands between it and the block before
 *   it (its lead: a note, a picture, a `{tempo}` or `{time}`), never the header's (the song's own).
 * @param firstLine Its own first written line: its start line, a directive heading it, or a paragraph's first line, from the
 *   strokes drawn on that on.
 * @param lastLine Its last written line: its `{end_of_…}`, else the last line of it that is neither blank nor a `{tempo}`
 *   or `{time}` line standing directly before the next block, which is that one's.
 * @param environment The environment its start line opens, lowercase (`verse`, `pre-chorus`), or null where it has none
 *   (a paragraph, a Campfire 3 heading, a recall).
 * @param grids The environment of every grid it holds, in order.
 * @param lines Its lyric lines, and the blank lines between them, in order.
 * @param isLyricSection Whether it is a section of lyrics a player may rename, type into, and add lines to: never a recall
 *   or an environment handed to another program (`abc`, `ly`, `svg`, `textblock`), which is never renamed.
 * @param contents Everything it holds, in order: its lead's (those before [firstLine]), then its [lines] and, kept apart so
 *   that a line's place among [lines] stays what it is, its comments and runs of anything else (tabs, notation, pictures),
 *   then, for the song's last block, what follows it (those after [lastLine]); a `{tempo}` or `{time}` line is never one.
 * @param selector The selector written on its start line, as written (`guitar`, `guitar!`): the players a section is for
 *   (ChordPro's conditional directives) or what a tab or a delegated environment is written for; null where it has none.
 */
public data class SongBlock(
    val section: Int?,
    val recall: Int?,
    val pieces: List<Int>,
    val leadLine: Int,
    val firstLine: Int,
    val lastLine: Int,
    val type: SectionType,
    val label: String?,
    val environment: String?,
    val grids: List<Int>,
    val lines: List<SongBlockLine>,
    val isLyricSection: Boolean = true,
    val contents: List<SongBlockContent> = emptyList(),
    val selector: String? = null,
    /** The written line that opened it: [firstLine], or, below what heads it and the strokes drawn on it, its start line. */
    val startLine: Int = firstLine,
    /** Whether [lastLine] is the `{end_of_…}` that ends its [environment], not one of a tab, a grid, or notation in it: false where it was left open. */
    val isClosed: Boolean = false,
) {

    /**
     * Whether it is no part of the song but what a song of none holds: notes, pictures, and anything else but lyrics. Always
     * the only block, and one until the song has a part, whose lead or tail its [contents] then are.
     */
    val isLoose: Boolean get() = section == null && recall == null && environment == null
}

/**
 * A line of a [SongBlock]: a line of lyrics, the written line [line] of the text, parsed ([lyrics]), or a blank line between
 * two ([lyrics] null). One written over several lines ([isContinued]) is read whole, ends at the written line [lastLine]
 * (what a line added after it goes after), and is edited only as text. [lyricIndex] is a line of lyrics' place among the
 * lines its block's sections read as lyrics (`ChordProLine.Lyrics`, a text block's prose among them), in order; null for a
 * blank line. [firstLine] is the first of the strokes drawn on it, which stand right above it and go wherever it goes, [line]
 * where there are none.
 */
public data class SongBlockLine(
    val line: Int,
    val lyrics: ChordProLine.Lyrics?,
    val isContinued: Boolean = false,
    val lastLine: Int = line,
    val lyricIndex: Int? = null,
    val firstLine: Int = line,
)
