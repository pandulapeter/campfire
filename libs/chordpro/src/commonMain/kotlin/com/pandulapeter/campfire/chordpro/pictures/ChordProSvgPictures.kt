/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.pictures

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ImageBlocks
import com.pandulapeter.campfire.chordpro.syntax.SvgBlock
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabs.withPlacementsMended
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabs.withTrailingNoticesPlaced

/** The pictures a song writes out as `{start_of_svg}` blocks, put where a reader sees them. */
public object ChordProSvgPictures {

    /**
     * [song] with a picture in the place of each of its SVG blocks, whose source says nothing to a reader, but for one that
     * has an `id`: ChordPro draws that one only where an `<img>` or an `{image}` names it, so nothing is missing where it is
     * written. [notice] stands as a comment in the place of a picture that cannot be drawn (`SvgPictureReader`), an
     * `{image}`'s too; an `<img>`'s is only left out, as a sentence would break the line it stands in. So do those past what
     * one song may draw ([SongDrawings]).
     */
    public fun placed(song: ChordProSong, notice: String): ChordProSong {
        val lines = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Verbatim>().filter { it.isSvg() }
        if (lines.isEmpty() && song.blocks.none { it.holdsDrawing() }) return song
        // By block rather than by section, as a directive written inside a block cuts it in two.
        val pictures = lines.groupBy { it.block }.mapValues { (_, block) -> SvgBlock.read(block.map { it.text }, block.first().options) }
        return song.copy(blocks = blocksPlaced(song.blocks, pictures, SongDrawings(), notice))
    }

    private fun ChordProBlock.holdsDrawing() = when (this) {
        is ChordProBlock.Section -> lines.any { it.holdsDrawing() }
        is ChordProBlock.Image -> svg != null
        else -> false
    }

    private fun ChordProLine.holdsDrawing() = this is ChordProLine.Lyrics && pictures.any { it.svg != null }

    private fun blocksPlaced(blocks: List<ChordProBlock>, pictures: Map<Int, SvgBlock>, drawings: SongDrawings, notice: String): List<ChordProBlock> = blocks.flatMap { block ->
        when (block) {
            is ChordProBlock.Section -> sectionPlaced(if (block.holdsDrawing()) block.withDrawings(drawings) else block, pictures, drawings, notice)
            is ChordProBlock.ChorusRecall -> listOf(block.copy(blocks = blocksPlaced(block.blocks, pictures, drawings, notice)))
            is ChordProBlock.Image -> listOf(if (block.svg == null) block else drawings.drawn(block.svg)?.let { block.copy(svg = it) } ?: ChordProBlock.Comment(notice, CommentStyle.ITALIC))
            else -> listOf(block)
        }
    }.withPlacementsMended()

    private fun ChordProBlock.Section.withDrawings(drawings: SongDrawings) = copy(
        lines = lines.map { line ->
            if (line is ChordProLine.Lyrics && line.holdsDrawing()) line.copy(pictures = line.pictures.map { it.copy(svg = it.svg?.let(drawings::drawn)) }) else line
        },
    )

    private fun sectionPlaced(section: ChordProBlock.Section, pictures: Map<Int, SvgBlock>, drawings: SongDrawings, notice: String): List<ChordProBlock> {
        if (section.lines.none { it.isSvg() }) return listOf(section)
        val pieces = mutableListOf<ChordProBlock>()
        var lines = mutableListOf<ChordProLine>()
        var isContinuation = section.isContinuation
        var placed: Int? = null
        fun cut() {
            if (lines.any { it != ChordProLine.Blank }) {
                pieces += section.copy(lines = lines, isContinuation = isContinuation)
                isContinuation = true
            }
            lines = mutableListOf()
        }
        section.lines.forEach { line ->
            when {
                line !is ChordProLine.Verbatim || !line.isSvg() -> lines += line
                pictures[line.block]?.id == null && line.block != placed -> {
                    cut()
                    placed = line.block
                    val picture = pictures[line.block]
                    val drawing = picture?.source?.let(drawings::drawn)
                    pieces += if (drawing != null) {
                        ImageBlocks.image(src = "", svg = drawing, options = picture.options)
                    } else {
                        ChordProBlock.Comment(
                            text = notice,
                            style = CommentStyle.ITALIC,
                            placement = if (isContinuation) CommentPlacement.IN_SECTION else CommentPlacement.START_OF_SECTION,
                        )
                    }
                }
            }
        }
        cut()
        return pieces.withTrailingNoticesPlaced()
    }

    private fun ChordProLine.isSvg() = this is ChordProLine.Verbatim && environment == ChordProEnvironments.SVG
}
