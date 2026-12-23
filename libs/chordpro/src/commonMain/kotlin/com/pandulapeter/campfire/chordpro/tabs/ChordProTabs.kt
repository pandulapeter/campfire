/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.tabs

import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.chordpro.model.ChordProSong
import com.pandulapeter.campfire.chordpro.model.CommentPlacement
import com.pandulapeter.campfire.chordpro.model.CommentStyle
import com.pandulapeter.campfire.chordpro.model.TabNotice
import com.pandulapeter.campfire.chordpro.model.TabPlayer
import com.pandulapeter.campfire.chordpro.model.TabTuning

/**
 * The tabs of a parsed song as one reader is shown them: what they are told about the ones that were moved for them or
 * hidden from them ([withNotices]). The moving itself is the transposition's (see `ChordProTransposer.transpose`'s
 * `tabPlayer`), which runs first; which tabs the reader sees at all is `ChordProConditionals.resolved`'s, before parsing.
 */
public object ChordProTabs {

    /**
     * [song] with every notice the transposition left on a run of tablature written above it as a comment, in the words
     * [describe] gives it: a note about the tab, folded and left out with it ([ChordProBlock.Comment.isInTabOrGrid]),
     * which the song's page and the printed one both draw the way they draw any other. Where the reader's instrument
     * [TabPlayer.hidesTabs], every tab is taken out, its comments with it, and a notice of that stands in its place.
     */
    public fun withNotices(song: ChordProSong, player: TabPlayer, describe: (TabNotice) -> String): ChordProSong =
        song.copy(blocks = blocksWithNotices(song.blocks, player, describe))

    private fun blocksWithNotices(blocks: List<ChordProBlock>, player: TabPlayer, describe: (TabNotice) -> String): List<ChordProBlock> {
        val result = mutableListOf<ChordProBlock>()
        blocks.forEach { block ->
            when (block) {
                is ChordProBlock.Section -> result += sectionWithNotices(block, player, describe)
                is ChordProBlock.Comment -> if (!(player.hidesTabs && block.isInTab)) result += block
                is ChordProBlock.ChorusRecall -> result += block.copy(blocks = blocksWithNotices(block.blocks, player, describe))
                else -> result += block
            }
        }
        return result.withPlacementsMended()
    }

    /**
     * The section cut in front of every run of tablature it says something about, with the notice between the pieces
     * as the comment a file would have there, and the run taken out where tabs are hidden.
     */
    private fun sectionWithNotices(section: ChordProBlock.Section, player: TabPlayer, describe: (TabNotice) -> String): List<ChordProBlock> {
        val runs = runsOf(section.lines)
        if (runs.none { run -> player.hidesTabs || (section.lines[run.first] as ChordProLine.Tab).notice != null }) return listOf(section)
        val pieces = mutableListOf<ChordProBlock>()
        var lines = mutableListOf<ChordProLine>()
        var isContinuation = section.isContinuation
        fun cut(notice: TabNotice) {
            if (lines.any { it != ChordProLine.Blank }) {
                pieces += section.copy(lines = lines, isContinuation = isContinuation)
                isContinuation = true
            }
            lines = mutableListOf()
            pieces += ChordProBlock.Comment(
                text = describe(notice),
                style = CommentStyle.ITALIC,
                placement = if (isContinuation) CommentPlacement.IN_SECTION else CommentPlacement.START_OF_SECTION,
                isInTabOrGrid = true,
                isInTab = !player.hidesTabs,
            )
        }
        var index = 0
        while (index < section.lines.size) {
            val run = runs.firstOrNull { it.first == index }
            val first = section.lines[index]
            when {
                run != null && player.hidesTabs -> {
                    cut(TabNotice(TabNotice.Kind.HIDDEN, instrument = instrumentOf(run.map { section.lines[it] }, player)))
                    index = run.last + 1
                    continue
                }
                run != null && first is ChordProLine.Tab && first.notice != null -> cut(first.notice)
            }
            lines += section.lines[index]
            index++
        }
        if (lines.any { it != ChordProLine.Blank }) pieces += section.copy(lines = lines, isContinuation = isContinuation)
        // A notice whose run was taken out with nothing of the section after it is about the section before it, or,
        // where nothing of the section is left at all, about nothing but itself.
        return pieces.withTrailingNoticesPlaced()
    }

    /** The [pieces][this] a section was cut into, the notices with none of the section after them placed where they then stand. */
    internal fun List<ChordProBlock>.withTrailingNoticesPlaced(): List<ChordProBlock> = mapIndexed { index, piece ->
        if (piece !is ChordProBlock.Comment || drop(index + 1).any { it is ChordProBlock.Section }) return@mapIndexed piece
        piece.copy(placement = if (take(index).any { it is ChordProBlock.Section }) CommentPlacement.IN_SECTION else CommentPlacement.BETWEEN_SECTIONS)
    }

    /** The instrument a hidden run is for: the one its selector names, or the one its strings make it most likely. */
    private fun instrumentOf(lines: List<ChordProLine>, player: TabPlayer): String? =
        ChordProTabRetuner.instrumentOf(lines.map { line -> (line as? ChordProLine.Tab)?.text.orEmpty() }, (lines.first() as ChordProLine.Tab).selector, player)

    /** The runs of tablature among [lines]: from a tab line that starts an environment to the last tab line of it. */
    private fun runsOf(lines: List<ChordProLine>): List<IntRange> {
        val runs = mutableListOf<IntRange>()
        var start = -1
        var end = -1
        lines.forEachIndexed { index, line ->
            when {
                line is ChordProLine.Tab -> {
                    if (start < 0 || !line.continuesEnvironment) {
                        if (start >= 0) runs += start..end
                        start = index
                    }
                    end = index
                }
                line == ChordProLine.Blank -> Unit
                start >= 0 -> {
                    runs += start..end
                    start = -1
                }
            }
        }
        if (start >= 0) runs += start..end
        return runs
    }

    /**
     * Where a section was taken out from between its comments, the comments it opened with no longer open anything:
     * they are written between sections again, which is where the reader finds them, rather than over whatever section
     * comes next. A section taken out from after its first half leaves the comments that half ended with in its place.
     */
    internal fun List<ChordProBlock>.withPlacementsMended(): List<ChordProBlock> = mapIndexed { index, block ->
        if (block is ChordProBlock.Comment && block.placement == CommentPlacement.START_OF_SECTION) {
            val next = subList(index + 1, size).firstOrNull { !(it is ChordProBlock.Comment && it.placement == CommentPlacement.START_OF_SECTION) }
            if (next is ChordProBlock.Section && !next.isContinuation) block else block.copy(placement = CommentPlacement.BETWEEN_SECTIONS)
        } else {
            block
        }
    }

    /**
     * The lines of an empty staff of one bar for [strings] (as [TabTuning.strings] holds them, the bottom string first),
     * each named the way a tab moved to them is (`e|----------------|`), which is what the editor writes for a new tab:
     * a staff that names its strings says what it is written in to whoever reads it on another tuning.
     */
    public fun emptyStaff(strings: List<Int>, stringName: (Int) -> String): List<String> {
        val names = ChordProTabRetuner.stringNamesOf(strings.asReversed(), stringName).map { it.orEmpty() }
        val width = names.maxOfOrNull { it.length } ?: 0
        return names.map { name -> name.padStart(width) + "|" + "-".repeat(EMPTY_BAR_LENGTH) + "|" }
    }

    private const val EMPTY_BAR_LENGTH = 16
}
