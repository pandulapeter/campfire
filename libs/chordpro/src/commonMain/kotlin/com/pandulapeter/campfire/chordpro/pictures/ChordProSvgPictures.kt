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
import com.pandulapeter.campfire.chordpro.syntax.ChordProKeyValues
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabs.withPlacementsMended
import com.pandulapeter.campfire.chordpro.tabs.ChordProTabs.withTrailingNoticesPlaced

/** The pictures a song writes out as `{start_of_svg}` blocks, as a reader who cannot be shown them is told of them. */
public object ChordProSvgPictures {

    /**
     * [song] without the source of its SVG blocks, which says nothing to a reader. [notice] stands in the place of each as
     * a comment, but for one that has an `id`: ChordPro draws that one only where an `<img>` or an `{image}` names it, so
     * nothing is missing where it is written.
     */
    public fun withNotices(song: ChordProSong, notice: String): ChordProSong {
        val pictures = song.blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Verbatim>().filter { it.isSvg() }
        if (pictures.isEmpty()) return song
        // By block rather than by section, as a directive written inside a block cuts it in two.
        val named = pictures.groupBy { it.block }.filterValues(::hasId).keys
        return song.copy(blocks = blocksWithNotices(song.blocks, named, notice))
    }

    private fun blocksWithNotices(blocks: List<ChordProBlock>, named: Set<Int>, notice: String): List<ChordProBlock> = blocks.flatMap { block ->
        when (block) {
            is ChordProBlock.Section -> sectionWithNotices(block, named, notice)
            is ChordProBlock.ChorusRecall -> listOf(block.copy(blocks = blocksWithNotices(block.blocks, named, notice)))
            else -> listOf(block)
        }
    }.withPlacementsMended()

    private fun sectionWithNotices(section: ChordProBlock.Section, named: Set<Int>, notice: String): List<ChordProBlock> {
        if (section.lines.none { it.isSvg() }) return listOf(section)
        val pieces = mutableListOf<ChordProBlock>()
        var lines = mutableListOf<ChordProLine>()
        var isContinuation = section.isContinuation
        var noticed: Int? = null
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
                line.block !in named && line.block != noticed -> {
                    cut()
                    noticed = line.block
                    pieces += ChordProBlock.Comment(
                        text = notice,
                        style = CommentStyle.ITALIC,
                        placement = if (isContinuation) CommentPlacement.IN_SECTION else CommentPlacement.START_OF_SECTION,
                    )
                }
            }
        }
        cut()
        return pieces.withTrailingNoticesPlaced()
    }

    /** Whether the block of [lines] has an `id`: its start's, or one of the `key=value` lines ChordPro reads before the `<svg`. */
    private fun hasId(lines: List<ChordProLine.Verbatim>) = lines.first().id != null ||
        lines.takeWhile { SVG_TAG !in it.text }.any { line -> !ChordProKeyValues.wordsOf(line.text.trim())?.let(ChordProKeyValues::keyed)?.get(ID).isNullOrEmpty() }

    private fun ChordProLine.isSvg() = this is ChordProLine.Verbatim && environment == ChordProEnvironments.SVG

    private const val SVG_TAG = "<svg"
    private const val ID = "id"
}
