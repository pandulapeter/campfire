/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.presentation.ui.screens.songDetails

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.SongBlock
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.presentation.ui.pictures.SongImageSize
import com.pandulapeter.campfire.presentation.ui.pictures.withPictureSizes
import com.pandulapeter.campfire.presentation.ui.screens.songDetails.stepping.piecesOnScreen
import com.pandulapeter.campfire.presentation.ui.songView.SongPiece
import com.pandulapeter.campfire.presentation.ui.songView.SongRows
import com.pandulapeter.campfire.presentation.ui.songView.model.RenderSection
import com.pandulapeter.campfire.presentation.ui.songView.model.SectionItem
import com.pandulapeter.campfire.presentation.ui.songView.model.showsWithoutChords

/*
 * A line of the page and a written line of the song's text, told apart and matched through what both can name: one of the
 * song's top-level blocks (`RenderSection.Lines.block` on the page, `SongBlock.pieces` in the text) and the line of lyrics
 * of it ([ChordProLine.Lyrics]) counted as the page shows them, which lyrics-only mode ([showsChords] false) shows without
 * the lines that were only chords, or chords and pictures the library has not got (the page's own `imageSizes` say which).
 * Anything else a section holds (a tab, a grid, sheet music, a comment) and a recalled
 * chorus are named by their block alone, which is its first written line: the `{chorus}` line of a recall.
 */

/**
 * The written line of [text] the [piece] of the page shows, laid out from [sections]: its first line of lyrics, or the
 * first line of its block where it shows none; a piece of no block (the dock's Chords or Scales, a picture, a comment
 * between sections) is the first line of the next section that has one, or, with none after it, where the page ends: the
 * last line of lyrics of the last one before it. Null where no section has one.
 */
internal fun writtenLineOf(text: String, sections: List<RenderSection>, piece: SongPiece, showsChords: Boolean, imageSizes: Map<String, SongImageSize>): Int? {
    val written = sections.withIndex().mapNotNull { (index, section) -> (section as? RenderSection.Lines)?.takeIf { it.block != null }?.let { index to it } }
    val (index, section) = written.firstOrNull { (index, _) -> index >= piece.section } ?: written.lastOrNull() ?: return null
    val shownLyric = when {
        index == piece.section -> section.lyricIndexIn(piece.items)
        index < piece.section -> section.sectionItems.indices.count { section.sectionItems.isLyricAt(it) }.takeIf { it > 0 }?.minus(1)
        else -> null
    }
    val song = ChordProParser.parse(text).withPictureSizes(imageSizes)
    val (block, lyric) = blockLyricOf(song, checkNotNull(section.block), shownLyric, showsChords)
    val songBlocks = ChordProSongBlocks.blocksOf(text)
    val owner = songBlocks.firstOrNull { block in it.pieces } ?: songBlocks.firstOrNull { (it.pieces.firstOrNull() ?: -1) > block } ?: return null
    if (lyric == null) return owner.startLine
    val lyricIndex = owner.pieces.filter { it < block }.sumOf { song.lyricsOf(it).size } + lyric
    return owner.lines.firstOrNull { it.lyricIndex == lyricIndex }?.line ?: owner.startLine
}

/**
 * The piece of [rows] that shows the written line [line] of [text]: its line of lyrics, or the last one before it in its
 * block, or the block's first piece where there is none. A line above the song's first block (its header) is the song's
 * first piece. Null where [rows] hold no piece of it, and where they are laid out of another text: the lyrics they show at
 * that place are not the ones [text] writes there (a page still showing the song as it was before a Save).
 */
internal fun pieceOfWrittenLine(text: String, rows: SongRows, line: Int, showsChords: Boolean, imageSizes: Map<String, SongImageSize>): SongPiece? {
    val songBlocks = ChordProSongBlocks.blocksOf(text)
    val owner = songBlocks.lastOrNull { it.leadLine <= line } ?: return rows.pieces.firstOrNull()
    val song = ChordProParser.parse(text).withPictureSizes(imageSizes)
    val written = owner.lines.lastOrNull { it.line <= line && it.lyrics?.withPictureSizes(imageSizes)?.isShown(showsChords) == true }?.lyricIndex
    val (block, lyric) = written?.let { pieceLyricOf(song, owner, it) } ?: ((owner.pieces.firstOrNull() ?: return null) to null)
    val first = owner.pieces.firstOrNull() ?: block
    val lines = rows.sections.withIndex().mapNotNull { (index, section) -> (section as? RenderSection.Lines)?.takeIf { it.block != null }?.let { index to it } }
    val start = lines.filter { (_, section) -> checkNotNull(section.block) in first..block }.maxOfOrNull { checkNotNull(it.second.block) }
    val (index, section) = lines.firstOrNull { it.second.block == start } ?: lines.firstOrNull { checkNotNull(it.second.block) > block } ?: return null
    val item = if (lyric != null && section.block == start) {
        val shown = (checkNotNull(start) until block).sumOf { song.lyricsOf(it).count { lyrics -> lyrics.isShown(showsChords) } } +
            song.lyricsOf(block).take(lyric).count { it.isShown(showsChords) }
        val item = section.itemOfLyric(shown)
        val drawn = item?.let { (section.sectionItems[it] as? SectionItem.Line)?.line as? ChordProLine.Lyrics }
        if (drawn?.text != song.lyricsOf(block).getOrNull(lyric)?.text) return null
        item
    } else {
        null
    }
    return rows.pieces.firstOrNull { it.section == index && item != null && item in it.items } ?: rows.pieces.firstOrNull { it.section == index }
}

/** The lines of lyrics of the top-level block [block] of the song, none for one that is no section. */
private fun ChordProSong.lyricsOf(block: Int) = (blocks.getOrNull(block) as? ChordProBlock.Section)?.lines?.filterIsInstance<ChordProLine.Lyrics>().orEmpty()

/** Whether the page shows this line of lyrics, which lyrics-only mode leaves out where it was only chords. */
private fun ChordProLine.Lyrics.isShown(showsChords: Boolean) = showsChords || showsWithoutChords()

/** Which of the section's lines of lyrics is the first of [items], counted among those it shows; null where none is. */
private fun RenderSection.Lines.lyricIndexIn(items: IntRange): Int? {
    val first = items.firstOrNull { sectionItems.isLyricAt(it) } ?: return null
    return (0 until first).count { sectionItems.isLyricAt(it) }
}

/** The item of the section that shows its [lyric]-th line of lyrics, null where it shows fewer. */
private fun RenderSection.Lines.itemOfLyric(lyric: Int): Int? {
    var seen = 0
    return sectionItems.indices.firstOrNull { sectionItems.isLyricAt(it) && seen++ == lyric }
}

private fun List<SectionItem>.isLyricAt(index: Int) = (getOrNull(index) as? SectionItem.Line)?.line is ChordProLine.Lyrics

/**
 * The top-level block of [song] and its line of lyrics that the [shownLyric]-th line of lyrics shown of the section made from
 * the blocks from [start] is, counting on through the pieces a comment, a break, or a key change cut it into; the section's
 * own block and no line where [shownLyric] is null, the section is a recall, or it shows fewer.
 */
private fun blockLyricOf(song: ChordProSong, start: Int, shownLyric: Int?, showsChords: Boolean): Pair<Int, Int?> {
    val first = (start until song.blocks.size).firstOrNull { song.blocks[it] is ChordProBlock.Section || song.blocks[it] is ChordProBlock.ChorusRecall } ?: start
    if (shownLyric == null || song.blocks.getOrNull(first) !is ChordProBlock.Section) return first to null
    var remaining: Int = shownLyric
    for (block in first until song.blocks.size) {
        val piece = song.blocks[block]
        if (piece is ChordProBlock.ChorusRecall || piece is ChordProBlock.Section && block != first && !piece.isContinuation) break
        song.lyricsOf(block).forEachIndexed { lyric, line ->
            if (line.isShown(showsChords) && remaining-- == 0) return block to lyric
        }
    }
    return first to null
}

/** The piece of [owner] and its line of lyrics that is the block's [lyricIndex]-th line of lyrics (`SongBlockLine.lyricIndex`). */
private fun pieceLyricOf(song: ChordProSong, owner: SongBlock, lyricIndex: Int): Pair<Int, Int>? {
    var remaining = lyricIndex
    owner.pieces.forEach { piece ->
        val count = song.lyricsOf(piece).size
        if (remaining < count) return piece to remaining
        remaining -= count
    }
    return null
}

/**
 * The written line of [text] the reader of the page being read is at, for the song editor to open on: the first piece on
 * the screen ([piecesOnScreen]); null before the page is laid out, and at the song's top, which the editor opens on as it
 * opens anywhere else, its caret at the start and its Visual pane at its head.
 */
internal fun CurrentSongPage.readingLineOf(text: String?, showsChords: Boolean, imageSizesOf: (text: String) -> Map<String, SongImageSize>): Int? {
    text ?: return null
    val scroll = scrollState?.takeIf { it.value > 0 } ?: return null
    val flingBehavior = stepper?.flingBehavior ?: return null
    val rows = flingBehavior.rows
    val piece = piecesOnScreen(scroll.value, scroll.viewportSize, rows, flingBehavior.readingWindow)?.firstOrNull() ?: return null
    return writtenLineOf(text, rows.sections, piece, showsChords, imageSizesOf(text))
}
