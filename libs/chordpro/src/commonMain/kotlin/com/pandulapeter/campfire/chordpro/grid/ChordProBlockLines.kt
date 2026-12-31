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

import com.pandulapeter.campfire.chordpro.edit.ChordProTypedWords
import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines

/**
 * Lyric lines added to and removed from a song's blocks ([ChordProSongBlocks.blocksOf]), as the editor's Visual pane adds
 * and removes them: a block named by its place among the blocks, a line by its place among the block's [SongBlock.lines].
 * The strokes drawn on a line ([SongBlockLine.firstLine]) move and go with it, and no line comes between the two.
 * Every other line is kept; an edit naming no such block or line, or one that is no lyric section
 * ([SongBlock.isLyricSection]), gives null. A block holding a grid is a lyric section like any other, its lines drawn
 * under its bars: a line never goes inside a grid, and no edit of its lines takes the grid with it.
 */
public object ChordProBlockLines {

    /**
     * [text] with [lines] added to the block [block] before the written line [before] of the text ([placesOf]). Null puts them first: right after its start line
     * or Campfire 3 heading, else before a paragraph's first line (in a block holding a grid, before its first line, else
     * right after its last grid: the pane draws its lines under its bars). A line break in a line starts another, blank
     * lines are kept only between lines of an environment (a stanza gap; a paragraph would end there), one for a run, and
     * never first or last. [isChordPro] lines are ChordPro (a converted chord sheet): their brackets are chords, kept; any other is
     * plain words, written as typed words are ([ChordProTypedWords]). Either way each stays a lyric line. Lines added to
     * an environment with no line yet take the place of the blank lines it holds (a new song's verse is written with one
     * for the caret), which would otherwise end it in a stanza gap. A tab or grid left open above them gets its end line before
     * them, and null is given where it goes on below them. The lines added are named in [SongBlockEdit.lines].
     */
    public fun withLinesAdded(text: String, block: Int, before: Int?, lines: List<String>, isChordPro: Boolean): SongBlockEdit? {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val target = blocks.getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        val added = writtenLinesOf(lines, isChordPro, keepsGaps = target.environment != null).ifEmpty { return null }
        return withWrittenLinesAdded(text, blocks, block, before, added)
    }

    /**
     * [text] with [directives], lines that are no words (a `{tempo}`, a `{comment}`, a `#` line), as written where [withLinesAdded] adds a line, the
     * blank ones among them left out. Null where that gives null.
     */
    public fun withDirectivesAdded(text: String, block: Int, before: Int?, directives: List<String>): SongBlockEdit? {
        val blocks = ChordProSongBlocks.blocksOf(text)
        if (blocks.getOrNull(block)?.isTypedInto != true) return null
        return withWrittenLinesAdded(text, blocks, block, before, directives.filter { it.isNotBlank() }.ifEmpty { return null })
    }

    private fun withWrittenLinesAdded(text: String, blocks: List<SongBlock>, block: Int, before: Int?, added: List<String>): SongBlockEdit? {
        val target = blocks[block]
        val written = ChordProLines.splitLines(text).let { if (text.isEmpty()) emptyList() else it }
        val place = (before ?: firstLineOf(text, target)).let { place -> target.lines.firstOrNull { it.line == place }?.firstLine ?: if (place in written.indices) LyricMarkLines.itemStartOf(written, place) else place }
        if (place !in placesOf(text, blocks, block, written)) return null
        // A tab or grid the block leaves open would take the lines in; one going on below them cannot be ended there.
        val from = minOf(target.firstLine, place)
        val closing = BlockEndings.openRunEndOf(written.subList(from, place))
        if (closing != null && place <= target.lastLine && BlockEndings.isRunGoingOn(written.subList(from, target.lastLine + 1), place - from)) return null
        var after = place
        if (target.lines.isEmpty() && target.environment != null) {
            while (after < target.lastLine && written[after].isBlank()) after++
        }
        val result = ChordProLines.inserted(written.subList(0, place) + written.subList(after, written.size), place, listOfNotNull(closing) + added)
        return SongBlockEdit(
            text = ChordProLines.joinLines(result, text),
            lines = added.indices.filter { added[it].isNotEmpty() }.map { place + it + if (closing == null) 0 else 1 },
        )
    }

    /**
     * [text] with a copy of the lyric line [line] of the block [block], its words and chords, right after it, named in
     * [SongBlockEdit.lines]. The strokes drawn on it stay its own.
     */
    public fun withLineDuplicated(text: String, block: Int, line: Int): SongBlockEdit? {
        val copied = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isTypedInto }?.lines?.getOrNull(line)?.takeIf { it.lyrics != null } ?: return null
        val written = ChordProContinuations.endedAt(ChordProLines.splitLines(text), copied.lastLine)
        val after = copied.lastLine + 1
        return SongBlockEdit(
            text = ChordProLines.joinLines(ChordProLines.inserted(written, after, written.subList(copied.line, after)), text),
            lines = listOf(after),
        )
    }

    /**
     * [text] without the line [line] of the block [block]: a lyric line with its chords and every written line of it, or
     * a blank line between stanzas with the blank lines beside it, joining the stanzas. A paragraph's or a Campfire 3
     * heading's only line takes the block with it ([ChordProSongBlocks.withBlockRemoved]), unless it is the song's last or
     * the block holds anything else (a grid, a tab, a picture, a comment, a change, a `#` line), before or after the line:
     * all of that stays, and only a blank line the line leaves doubled goes with it. Where the line stood is named in
     * [SongBlockEdit.lines] unless the block went with it.
     */
    public fun withLineRemoved(text: String, block: Int, line: Int): SongBlockEdit? {
        val target = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection && it.recall == null } ?: return null
        val removed = target.lines.getOrNull(line) ?: return null
        val isParagraph = target.environment == null
        if (isParagraph && target.contents.size == 1) {
            ChordProSongBlocks.withBlockRemoved(text, block).takeIf { it != text }?.let { return SongBlockEdit(it) }
        }
        val written = ChordProLines.splitLines(text)
        var from = removed.firstLine
        var to = removed.lastLine
        if (removed.lyrics == null) {
            while (from > target.firstLine && written[from - 1].isBlank()) from--
            while (to < target.lastLine && written[to + 1].isBlank()) to++
        } else if (isParagraph && target.contents.size > 1 && written.getOrNull(from - 1)?.isBlank() == true && written.getOrNull(to + 1)?.isBlank() != false) {
            from--
        }
        val result = ChordProLines.joinLines(written.subList(0, from) + written.subList(to + 1, written.size), text)
        // A blank line left last in a text with no line break at its end is read as one, so the text is a line shorter.
        return SongBlockEdit(result, lines = listOf(minOf(from, ChordProLines.splitLines(result).size)))
    }

    /**
     * [text] with the lyric line [line] of the block [block] moved one place up ([isUp]) or down among the song's lyric
     * lines, as the Visual pane moves the line typed into, every written line of it with it and its chords over the same
     * syllables: past the line beside it in its stanza, the two swapping places and what stands between them staying; from a
     * stanza's edge across the stanza gap to the near edge of the stanza beyond; and from the block's edge into the nearest
     * block that way the pane types into (a lyric section, no recall, and where it holds a grid, a line of its own: a grid of
     * nothing else draws no line to land beside), at its end going up and its start going down. A line that was its stanza's
     * only one takes the gap it leaves with it, so that no stanza gap ends a block or doubles; a paragraph's only line leaves
     * no blank line behind. Comments, tabs, and everything else the blocks hold stay where they stand. The moved line's first
     * written line is named in [SongBlockEdit.lines]. Null where [line] is no lyric line or there is nowhere to go.
     */
    public fun withLineMoved(text: String, block: Int, line: Int, isUp: Boolean): SongBlockEdit? {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val source = blocks.getOrNull(block)?.takeIf { it.isTypedInto } ?: return null
        val moved = source.lines.getOrNull(line)?.takeIf { it.lyrics != null } ?: return null
        val step = if (isUp) -1 else 1
        val neighbour = source.lines.getOrNull(line + step)
        val written = ChordProContinuations.endedAt(ChordProLines.splitLines(text), maxOf(moved.lastLine, neighbour?.lastLine ?: -1))
        if (neighbour?.lyrics != null) {
            // The lines swap places and whatever stands between them stays, so that a note or a change keeps its place in the stanza.
            val (upper, lower) = if (isUp) neighbour to moved else moved to neighbour
            val swapped = written.subList(0, upper.firstLine) + written.subList(lower.firstLine, lower.lastLine + 1) +
                written.subList(upper.lastLine + 1, lower.firstLine) + written.subList(upper.firstLine, upper.lastLine + 1) +
                written.subList(lower.lastLine + 1, written.size)
            val first = if (isUp) upper.firstLine + lower.line - lower.firstLine else lower.lastLine + 1 - (upper.lastLine - upper.line + 1)
            return SongBlockEdit(ChordProLines.joinLines(swapped, text), lines = listOf(first))
        }
        val removed = (moved.firstLine..moved.lastLine).toMutableSet()
        val isAlone = source.lines.getOrNull(line - step)?.lyrics == null && source.lines.getOrNull(line + step)?.lyrics == null
        val gapBeside = { direction: Int -> source.lines.gapFrom(line + direction, direction) }
        val insertAt = when {
            neighbour != null -> {
                if (isAlone) removed += gapBeside(step)
                val beyond = source.lines[line + step * (source.lines.gapCount(line + step, step) + 1)]
                if (isUp) beyond.lastLine + 1 else beyond.firstLine
            }
            else -> {
                if (isAlone) removed += gapBeside(-step)
                if (source.environment == null && source.lines.size == 1 && source.contents.count { it.line in source.firstLine..source.lastLine } <= 1) {
                    listOf(moved.lastLine + 1, moved.firstLine - 1).firstOrNull { it in written.indices && written[it].isBlank() }?.let { removed += it }
                }
                val target = (if (isUp) (block - 1 downTo 0) else (block + 1 until blocks.size)).map { blocks[it] }
                    .firstOrNull { it.isTypedInto && (it.grids.isEmpty() || it.lines.isNotEmpty()) } ?: return null
                val opening = firstLineOf(text, target)
                if (target.lines.isEmpty() && target.environment != null) {
                    var blank = opening
                    while (blank < target.lastLine && written[blank].isBlank()) removed += blank++
                }
                if (isUp && target.lines.isNotEmpty()) target.lines.last().lastLine + 1 else opening
            }
        }
        val result = mutableListOf<String>()
        var first = -1
        for (index in 0..written.size) {
            if (index == insertAt) {
                first = result.size + moved.line - moved.firstLine
                result += written.subList(moved.firstLine, moved.lastLine + 1)
            }
            if (index < written.size && index !in removed) result += written[index]
        }
        return SongBlockEdit(text = ChordProLines.joinLines(result, text), lines = listOf(first))
    }

    /**
     * The places a line may be added to the block [at] of [blocks] at, each the one of [text]'s [written] lines it goes
     * before, never inside anything the block holds: from its opening line until its end line. A paragraph, which neither
     * opens nor ends it, takes one anywhere between its neighbours, and so does the end of an environment left open: a note
     * beside its line is its neighbour's or the header's once that line is gone, and the line may come back to its other side.
     */
    private fun placesOf(text: String, blocks: List<SongBlock>, at: Int, written: List<String>): List<Int> {
        val block = blocks[at]
        val start = if (block.environment == null) blocks.getOrNull(at - 1)?.let { it.lastLine + 1 } ?: 0 else ChordProSongBlocks.openingLineOf(text, block)
        val end = if (block.isClosed) block.lastLine else blocks.getOrNull(at + 1)?.firstLine ?: written.size
        return (start..end).filter { place -> block.contents.none { place in LyricMarkLines.itemStartOf(written, it.line) + 1..it.lastLine } }
    }

    /** Whether the Visual pane types into this block's lines: a lyric section, no recall. */
    private val SongBlock.isTypedInto get() = isLyricSection && recall == null

    /**
     * Where a line put first among [block]'s goes (before the written line returned): its opening line
     * ([ChordProSongBlocks.openingLineOf]), but in a block holding a grid before its first line, else right after its last
     * grid, never inside one.
     */
    private fun firstLineOf(text: String, block: SongBlock): Int = when {
        block.grids.isEmpty() -> ChordProSongBlocks.openingLineOf(text, block)
        block.lines.isNotEmpty() -> block.lines.first().firstLine
        else -> block.contents.lastOrNull { it is SongBlockContent.Other && it.kind == SongBlockContent.Kind.GRID }?.let { it.lastLine + 1 }
            ?: ChordProSongBlocks.openingLineOf(text, block)
    }

    /** How many blank lines (a stanza gap) stand in a run from the line [from] on, going [direction]. */
    private fun List<SongBlockLine>.gapCount(from: Int, direction: Int): Int {
        var count = 0
        while (getOrNull(from + direction * count)?.let { it.lyrics == null } == true) count++
        return count
    }

    /** The written lines of the stanza gap from the line [from] on, going [direction]: empty where there is none. */
    private fun List<SongBlockLine>.gapFrom(from: Int, direction: Int): Set<Int> =
        (0 until gapCount(from, direction)).flatMap { this[from + direction * it].let { gap -> gap.line..gap.lastLine } }.toSet()

    /** [lines] as lyric lines of a block: split at their breaks, blank ones only between others where [keepsGaps], one for a run. */
    internal fun writtenLinesOf(lines: List<String>, isChordPro: Boolean, keepsGaps: Boolean): List<String> {
        val written = mutableListOf<String>()
        lines.flatMap { it.replace("\r\n", "\n").replace('\r', '\n').split('\n') }.forEach { line ->
            val trimmed = line.trimEnd()
            if (trimmed.isBlank()) {
                if (keepsGaps && written.lastOrNull()?.isNotEmpty() == true) written += ""
            } else {
                written += ChordProTypedWords.keptLyric(if (isChordPro) trimmed else ChordProTypedWords.escaped(trimmed))
            }
        }
        return written.dropLastWhile { it.isEmpty() }
    }
}
