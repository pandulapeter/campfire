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

import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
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
        return withBlocksAdded(text, after, listOf(start, end))
    }

    /**
     * [text] with the sections of the ChordPro text [fragment] (a converted chord sheet, lyrics pasted) added in order
     * where [withSectionInserted] puts one: the fragment's header left out, each paragraph put in a
     * `{start_of_verse}` environment, every other section (a heading's, an environment, a recall, a grid, notation)
     * kept as written, an environment left open closed, and whatever stands between them (a `{tempo}`, a picture, a
     * comment) kept where it stands. Null where the fragment holds no section, or [after] names no block.
     */
    public fun withFragmentAdded(text: String, after: Int?, fragment: String): SongBlockEdit? {
        val lines = ChordProLines.splitLines(fragment)
        val bodyStart = ChordProHeaderLayout.bodyStartIndex(lines)
        val opened = HashMap<Int, String>()
        val closed = HashMap<Int, String>()
        val sections = ChordProSongBlocks.blocksOf(fragment).filter { it.firstLine >= bodyStart && !it.isLoose }.ifEmpty { return null }
        sections.forEach { block ->
            when {
                block.environment == null && block.recall == null && !ChordProSongBlocks.isHeading(fragment, block) -> {
                    opened[block.firstLine] = VERSE_START
                    closed[block.lastLine] = VERSE_END
                }
                else -> BlockEndings.closingLineOf(lines, block)?.let { closed[block.lastLine] = it }
            }
        }
        val added = (bodyStart until lines.size).flatMap { index -> listOfNotNull(opened[index], lines[index], closed[index]) }
            .dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        return withBlocksAdded(text, after, added)
    }

    /**
     * [text] with a verse for each of [stanzas] after the block [after], else (null) before the first, in order, a blank
     * line between them: each stanza's lines written as [ChordProBlockLines.withLinesAdded] writes them into an empty
     * verse inserted by [withSectionInserted], in one edit, so that the text is read once however many stanzas there are.
     * Null where there is no stanza, or [after] names no block.
     */
    public fun withVersesAdded(text: String, after: Int?, stanzas: List<List<String>>, isChordPro: Boolean): SongBlockEdit? {
        val added = stanzas.map { ChordProBlockLines.writtenLinesOf(it, isChordPro, keepsGaps = true) }.flatMapIndexed { index, lines ->
            (if (index == 0) emptyList() else listOf("")) + VERSE_START + lines + VERSE_END
        }.ifEmpty { return null }
        return withBlocksAdded(text, after, added)
    }

    /**
     * [text] with the environment [lines] write (a tab's staff, a tune's header, as written) after the block [after], else
     * (null) before the first; after the song's last block it goes after everything that follows it, ending the song.
     */
    public fun withEnvironmentAdded(text: String, after: Int?, lines: List<String>): SongBlockEdit? = withBlocksAdded(text, after, lines, isAtEnd = true)

    /**
     * [text] with [added] (lines holding whole sections) put right after the block [after], else before the first; with
     * [isAtEnd], after everything following the song's last block where [after] is that one.
     */
    private fun withBlocksAdded(text: String, after: Int?, added: List<String>, isAtEnd: Boolean = false): SongBlockEdit? {
        val blocks = ChordProSongBlocks.blocksOf(text)
        if (after != null && after !in blocks.indices) return null
        val lines = ChordProLines.splitLines(text).let { if (text.isEmpty()) emptyList() else it }
        val written = when {
            after != null -> ChordProSongBlocks.withLinesAfterBlock(lines, blocks[after], if (isAtEnd) ChordProSongBlocks.lineEndingBlock(lines, blocks, after) else blocks[after].lastLine, added)
            blocks.isNotEmpty() -> withLinesBefore(lines, blocks.first().leadLine, added)
            else -> lines.dropLastWhile { it.isBlank() }.let { header -> if (header.isEmpty()) added else header + "" + added }
        }
        // A loose block is no part any more once the song has one, but the lead or tail of what is added.
        val kept = blocks.filterNot { it.isLoose }
        val place = if (after == null || kept.isEmpty()) 0 else after + 1
        val count = ChordProSongBlocks.blocksOf(ChordProLines.joinLines(written, text)).size - kept.size
        val origins = kept.indices.toMutableList<Int?>().apply { addAll(place, List(count) { null }) }
        return SongBlockEdit(ChordProBlockTimings.withTimingsKept(text, ChordProLines.joinLines(written, text), origins), blocks = (place until place + count).toList())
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
        val written = ChordProLines.splitLines(text)
        // Only an environment left open has its last line stay the last.
        val lines = if (split.environment == null) ChordProContinuations.endedAt(written, split.lastLine) else written
        // A stanza gap named is cut at the line after it, so that the blank lines stay between the two parts.
        val cut = split.lines[line].let { if (it.lyrics == null) split.lines[line + 1] else it }.firstLine
        var firstEnd = cut
        while (firstEnd > split.firstLine && lines[firstEnd - 1].isBlank()) firstEnd--
        val gap = lines.subList(firstEnd, cut).ifEmpty { listOf("") }
        val rest = lines.subList(cut, split.lastLine + 1)
        val second = when {
            split.environment == null -> rest + end
            BlockEndings.isClosed(lines, split) -> rest.dropLast(1) + end
            else -> rest
        }
        val firstPart = lines.subList(0, firstEnd) + listOfNotNull(split.environment?.let { "{end_of_$it}" })
        val result = firstPart + gap + start + second + lines.subList(split.lastLine + 1, lines.size)
        return SongBlockEdit(ChordProLines.joinLines(result, text), blocks = listOf(block + 1))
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
        val hasEnd = BlockEndings.isClosed(lines, below)
        val aboveEnds = BlockEndings.isClosed(lines, above)
        val ended = if (aboveEnds) ChordProContinuations.endedAt(lines, below.lastLine) else lines
        val content = lines.subList(below.firstLine, ChordProSongBlocks.startLineOf(text, below)) +
            ended.subList(opening, if (hasEnd) below.lastLine else below.lastLine + 1)
        val joined = content.dropWhile { it.isBlank() }.dropLastWhile { it.isBlank() }
        if (above.environment == null && joined.any { it.isBlank() }) return null
        val aboveLast = if (aboveEnds) above.lastLine - 1 else above.lastLine
        val aboveLines = lines.subList(0, aboveLast + 1).dropLastWhile { it.isBlank() }
        // A tab either part leaves open, which its end line or the next start line ended, would take in what now follows it.
        val aboveClosing = BlockEndings.openRunEndOf(aboveLines.drop(above.firstLine))
        val ending = if (aboveEnds) lines[above.lastLine] else BlockEndings.openRunEndOf(joined)
        val written = aboveLines + listOfNotNull(aboveClosing) + between.filter { it.isNotBlank() } + joined + listOfNotNull(ending) +
            lines.subList(below.lastLine + 1, lines.size)
        return SongBlockEdit(ChordProLines.joinLines(written, text), blocks = listOf(block - 1))
    }

    /**
     * [text] with the chorus [block] written as a `{chorus}` recall of the one written before it, which must be the same
     * line for line (its words, chords, notes, and the bars it names; only the label may differ, which the recall keeps)
     * and play the same, so that nothing it held is lost; null for any other block. Neither may be written for some
     * players alone ([ChordProSongBlocks.chorusRecallsAfter]). One holding a `{tempo}`, a `{time}`,
     * or a key change is never one either, as a recall leaves those out of the chorus it repeats, nor is one holding a
     * grid, which other sections may be played over.
     */
    public fun withChorusRepeated(text: String, block: Int): SongBlockEdit? {
        val choruses = ChordProSongBlocks.blocksOf(text).withIndex()
            .filter { (_, it) -> it.type == SectionType.Chorus && it.recall == null && it.isLyricSection && it.environment != null && it.section != null }
        val at = choruses.indexOfFirst { it.index == block }
        val (repeated, written) = listOf(choruses.getOrNull(at), choruses.getOrNull(at - 1)).map { it?.value ?: return null }
        // A recall repeats everybody's chorus alone, see ChordProSongBlocks.chorusRecallsAfter.
        if (repeated.environment != written.environment || repeated.selector != null || written.selector != null) return null
        if (repeated.lines.isEmpty() || repeated.grids.isNotEmpty() || repeated.contents.any { it is SongBlockContent.Change && it.line >= repeated.firstLine }) return null
        val lines = ChordProLines.splitLines(text)
        if (contentOf(text, lines, repeated) != contentOf(text, lines, written)) return null
        val played = ChordProSungSections.sectionsOf(text, SectionMatches.NONE).filter { !it.isRecall }
            .associate { it.section to listOf(it.grid, it.tab, it.times, it.sungOver?.name, it.sungOver?.styleName, it.isNone) }
        if (played[repeated.section] != played[written.section]) return null
        val recall = ChordProSongBlocks.recallLineOf(repeated.label)
        val result = lines.subList(0, repeated.firstLine) + recall + lines.subList(repeated.lastLine + 1, lines.size)
        return SongBlockEdit(
            text = ChordProBlockTimings.withTimingsKept(text, ChordProLines.joinLines(result, text), ChordProSongBlocks.blocksOf(text).indices.toList()),
            blocks = listOf(block),
        )
    }

    /** What [block] of [text] holds as written, but for its start and end lines and the blank lines beside those. */
    private fun contentOf(text: String, lines: List<String>, block: SongBlock): List<String> {
        val heading = lines.subList(block.firstLine, ChordProSongBlocks.startLineOf(text, block))
        val end = if (BlockEndings.isEndLine(lines[block.lastLine])) block.lastLine else block.lastLine + 1
        return heading + lines.subList(ChordProSongBlocks.openingLineOf(text, block), end).map { it.trimEnd() }.dropWhile { it.isEmpty() }.dropLastWhile { it.isEmpty() }
    }

    /** [lines] with [added] before the line [before], a blank line after them, and one before them where a line precedes. */
    internal fun withLinesBefore(lines: List<String>, before: Int, added: List<String>): List<String> {
        val leading = if (lines.getOrNull(before - 1)?.isNotBlank() == true) listOf("") else emptyList()
        return lines.subList(0, before) + leading + added + "" + lines.subList(before, lines.size)
    }

    private const val VERSE_START = "{start_of_verse}"
    private const val VERSE_END = "{end_of_verse}"
}
