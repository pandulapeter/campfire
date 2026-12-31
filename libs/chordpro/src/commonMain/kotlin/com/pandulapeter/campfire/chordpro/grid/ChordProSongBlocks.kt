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

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.edit.LyricMarkLines
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.chordpro.pictures.ChordProSongPictures
import com.pandulapeter.campfire.chordpro.syntax.ChordProContinuations
import com.pandulapeter.campfire.chordpro.syntax.ChordProConditionals
import com.pandulapeter.campfire.chordpro.syntax.ChordProEnvironments
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import com.pandulapeter.campfire.chordpro.syntax.ChordProLineScanner
import com.pandulapeter.campfire.chordpro.syntax.ChordProLines
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.MARK
import com.pandulapeter.campfire.chordpro.syntax.ChordProVocabulary.SOURCE_COMMENT
import com.pandulapeter.campfire.chordpro.syntax.SectionGroup

/**
 * A song's parts as its text writes them ([SongBlock]), read and edited whole: moved past their neighbours, copied,
 * recalled, renamed, and removed. A section is found by the parser's own `SectionGroup`s, never by a second reading of
 * where sections begin and end. Every edit keeps every line it does not touch; one naming no block gives the text back.
 * A block's `{tempo}` and `{time}` lines go with it, every other block playing on in the tempo and time signature it
 * played in ([ChordProBlockTimings]).
 */
public object ChordProSongBlocks {

    private const val CHORUS = "{chorus}"
    private const val CHORD_DIAGRAM = "chord"
    private const val CAMPFIRE_PREFIX = "x_campfire_"

    /**
     * Every section of [text] the file writes once, every explicit lyric environment holding no line (a block of none,
     * [SongBlock.section] null, which the parser reads no section of), and every `{chorus}` recall standing between them,
     * in order; where there is none of these, what else the body holds is one block ([SongBlock.isLoose]).
     */
    public fun blocksOf(text: String): List<SongBlock> = ChordProTextReading(text).blocks

    /** What [ChordProTextReading.blocks] holds, see [blocksOf]. */
    internal fun readBlocks(reading: ChordProTextReading): List<SongBlock> {
        val song = reading.songAsWritten
        val groups = reading.groups
        val scanned = reading.scanned
        val spans = reading.gridSpans
        val lines = reading.lines
        val bodyStart = shownStartOf(scanned, reading.bodyStart)
        val colors = ColorsInForce(scanned)
        val pictures = ChordProSongPictures.definedIn(reading.text)
        val sections = groups.mapIndexed { index, group ->
            val first = song.blocks[group.blocks.first()] as ChordProBlock.Section
            val environment = if (group.isExplicit) scanned.getOrNull(scannedAt(scanned, group.startLine))?.takeIf { it.index == group.startLine }?.directive?.name?.let(ChordProEnvironments::startOfEnvironment)?.lowercase() else null
            val from = scannedAt(scanned, group.firstLine)
            val blockLines = ChordProSongBlockLines.linesOf(scanned, from, group.endLine, colors, pictures)
            val lastLine = lastLineOf(lines, group.firstLine, group.endLine)
            SongBlock(
                section = index,
                recall = null,
                pieces = group.blocks.toList(),
                leadLine = leadLineOf(lines, group.firstLine, bodyStart),
                firstLine = group.firstLine,
                lastLine = lastLine,
                type = first.type,
                label = first.label,
                environment = environment,
                grids = gridsOf(spans, group.firstLine, group.endLine),
                lines = blockLines,
                isLyricSection = environment !in ChordProEnvironments.delegateEnvironments,
                contents = ChordProSongBlockContents.contentsOf(scanned, from, lastLine, blockLines, ownLinesOf(group)),
                selector = if (environment == null) null else ChordProConditionals.selectorOn(lines[group.startLine]),
                startLine = group.startLine,
                isClosed = group.isExplicit && group.isEnded,
            )
        }
        val empty = EmptyLyricEnvironments.spansOf(scanned, groups.mapTo(HashSet()) { it.startLine }).map { span ->
            val ownLines = setOfNotNull(span.start, span.lastLine.takeIf { span.isClosed })
            val lastLine = if (span.isClosed) span.lastLine else lastLineOf(lines, span.start, span.lastLine)
            SongBlock(
                section = null,
                recall = null,
                pieces = emptyList(),
                leadLine = leadLineOf(lines, span.start, bodyStart),
                firstLine = span.start,
                lastLine = lastLine,
                type = ChordProParser.sectionType(span.environment),
                label = ChordProEnvironments.label(span.value),
                environment = span.environment,
                grids = emptyList(),
                lines = emptyList(),
                // A comment in an environment with no lyric line is still the player's to read and change.
                contents = ChordProSongBlockContents.contentsOf(scanned, scannedAt(scanned, span.start), lastLine, emptyList(), ownLines),
                selector = ChordProConditionals.selectorOn(lines[span.start]),
                isClosed = span.isClosed,
            )
        }
        val written = (sections + empty).sortedBy { it.firstLine }
        val recallBlocks = song.blocks.indices.filter { song.blocks[it] is ChordProBlock.ChorusRecall }
        val recallLines = scanned.filter { !it.isSourceComment && !it.isDelegated && it.directive?.name == "chorus" }
        val recalls = recallLines.zip(recallBlocks).mapNotNull { (line, block) ->
            val before = written.binarySearchBy(line.index) { it.firstLine }.let { if (it >= 0) it else -it - 2 }
            if (written.getOrNull(before)?.let { line.index <= it.lastLine } == true) return@mapNotNull null
            SongBlock(
                section = null,
                recall = block,
                pieces = listOf(block),
                leadLine = leadLineOf(lines, line.index, bodyStart),
                firstLine = line.index,
                lastLine = line.index + line.writtenLines.size - 1,
                type = SectionType.Chorus,
                label = (song.blocks[block] as ChordProBlock.ChorusRecall).label,
                environment = null,
                grids = emptyList(),
                lines = emptyList(),
                isLyricSection = false,
            )
        }
        if (written.isEmpty() && recalls.isEmpty()) return listOfNotNull(looseBlockOf(scanned, lines, bodyStart))
        return withLeadsAndTail((written + recalls).sortedBy { it.firstLine }, scanned, lines, bodyStart)
    }

    /**
     * Where what the song shows starts: its body ([bodyStart]), or the chord diagrams, and the notes and pictures for some
     * players alone, standing directly before it, which begin no body: the header ends with the last line it reads.
     */
    private fun shownStartOf(scanned: List<ChordProLineScanner.ScannedLine>, bodyStart: Int): Int {
        var start = bodyStart
        for (at in scannedAt(scanned, bodyStart) - 1 downTo 0) {
            val line = scanned[at]
            if (line.isSourceComment || line.trimmed.isEmpty()) continue
            val name = line.directive?.name ?: break
            val base = ChordProConditionals.conditionalBaseOf(name) ?: name
            if (base != CHORD_DIAGRAM && base !in ChordProHeaderLayout.blockNames) break
            start = line.index
        }
        return start
    }

    /**
     * What the body of a song with no section and no recall holds, a picture or a note alone in its file, as one block
     * ([SongBlock.isLoose]): there is no part to be its lead or tail. Null where it holds nothing but Campfire's own lines.
     */
    private fun looseBlockOf(scanned: List<ChordProLineScanner.ScannedLine>, lines: List<String>, bodyStart: Int): SongBlock? {
        val contents = ChordProSongBlockContents.contentsOf(scanned, scannedAt(scanned, bodyStart), lines.lastIndex, emptyList(), campfireOwnLinesOf(scanned))
        if (contents.isEmpty()) return null
        return SongBlock(
            section = null,
            recall = null,
            pieces = emptyList(),
            leadLine = contents.first().line,
            firstLine = contents.first().line,
            lastLine = contents.last().lastLine,
            type = SectionType.Paragraph,
            label = null,
            environment = null,
            grids = emptyList(),
            lines = emptyList(),
            contents = contents,
        )
    }

    /**
     * [blocks] (in order of their lines) each taking what stands between it and the block before it (the header, for the
     * first) as its lead: its [SongBlock.leadLine] the first line there that is not blank, and what is there its first
     * [SongBlock.contents]; the last block takes what follows it as its contents' tail. So every line of the body a player
     * wrote belongs to a block, and a block moved, copied, or removed takes the note or picture standing before it. A
     * `{tempo}` or `{time}` line there is a change like any other, and the block's timing too ([ChordProBlockTimings]). A line of
     * Campfire's own (a backing style's, `{x_campfire_…}`) belongs to no block: a lead never reaches past one, so that a
     * part moved never takes the song's styles with it.
     */
    private fun withLeadsAndTail(blocks: List<SongBlock>, scanned: List<ChordProLineScanner.ScannedLine>, lines: List<String>, bodyStart: Int): List<SongBlock> {
        val ownLines = campfireOwnLinesOf(scanned)
        fun contentsBetween(from: Int, to: Int): List<SongBlockContent> {
            if (from > to) return emptyList()
            val left = (from..to).filterTo(HashSet()) { it in ownLines }
            return ChordProSongBlockContents.contentsOf(scanned, scannedAt(scanned, from), to, emptyList(), left)
        }
        return blocks.mapIndexed { index, block ->
            val after = blocks.getOrNull(index - 1)?.let { it.lastLine + 1 } ?: bodyStart
            var lead = block.leadLine
            var at = block.leadLine - 1
            while (at >= after && at !in ownLines) {
                if (lines[at].isNotBlank()) lead = at
                at--
            }
            val tailEnd = if (index == blocks.lastIndex) lines.indexOfLast { it.isNotBlank() } else -1
            val leading = contentsBetween(lead, block.firstLine - 1)
            val trailing = contentsBetween(block.lastLine + 1, tailEnd)
            if (leading.isEmpty() && trailing.isEmpty() && lead == block.leadLine) block else block.copy(leadLine = lead, contents = leading + block.contents + trailing)
        }
    }

    /** The written lines of [scanned] that are Campfire's own ([isCampfireOwn]), which no block holds. */
    private fun campfireOwnLinesOf(scanned: List<ChordProLineScanner.ScannedLine>): Set<Int> =
        scanned.filter(::isCampfireOwn).flatMapTo(HashSet()) { line -> line.index until line.index + line.writtenLines.size }

    /**
     * Whether [line] is one of Campfire's own, a backing style's: an `{x_campfire_…}` directive or a line inside one. A
     * stroke drawn on a line is not: it goes where its line goes.
     */
    private fun isCampfireOwn(line: ChordProLineScanner.ScannedLine) = line.directive?.name?.let { it.startsWith(CAMPFIRE_PREFIX) && it != MARK } == true ||
        line.environment?.startsWith(CAMPFIRE_PREFIX) == true

    /** [text] with the block [block] moved [offset] places (-1 before the one before it, 2 after the two after it). */
    public fun withBlockMoved(text: String, block: Int, offset: Int): String {
        val blocks = blocksOf(text)
        if (offset == 0 || block !in blocks.indices || block + offset !in blocks.indices) return text
        val order = blocks.indices.toMutableList<Int?>().apply { add(block + offset, removeAt(block)) }
        val placed = order.map { blocks[it!!] }
        val passed = minOf(block, block + offset)..maxOf(block, block + offset)
        val lines = ChordProContinuations.endedAt(ChordProLines.splitLines(text), blocks[passed.last].lastLine)
        val moved = lines.subList(0, blocks[passed.first].leadLine).toMutableList()
        closingLineBetween(lines, blocks.getOrNull(passed.first - 1), placed[passed.first])?.let { moved.add(blocks[passed.first - 1].lastLine + 1, it) }
        passed.forEach { place ->
            val here = placed[place]
            // A blank line keeps a part running on from taking in what now follows it.
            if (placed.getOrNull(place - 1)?.let(::runsOn) == true && runsOn(here) && moved.lastOrNull()?.isNotBlank() == true) moved += ""
            moved += linesOf(lines, here, here.leadLine)
            // What stands between two parts stays where it is, whichever parts it is between now.
            val between = lines.subList(blocks[place].lastLine + 1, blocks.getOrNull(place + 1)?.leadLine ?: lines.size)
            val next = between.firstOrNull() ?: placed.getOrNull(place + 1)?.let { lines[it.leadLine] }
            if (runsOn(here) && next?.isNotBlank() == true) moved += ""
            moved += between
        }
        blocks.getOrNull(passed.last + 1)?.let { moved += lines.subList(it.leadLine, lines.size) }
        return ChordProBlockTimings.withTimingsKept(text, ChordProLines.joinLines(moved, text), order)
    }

    /** [text] with a copy of the block [block] right after it, a blank line between them. */
    public fun withBlockDuplicated(text: String, block: Int): String {
        val blocks = blocksOf(text)
        val copied = blocks.getOrNull(block) ?: return text
        val lines = ChordProLines.splitLines(text)
        val inserted = withLinesAfterBlock(lines, copied, copied.lastLine, linesOf(lines, copied, copied.leadLine))
        val origins = blocks.indices.flatMap { if (it == block) listOf(it, it) else listOf(it) }
        return ChordProBlockTimings.withTimingsKept(text, ChordProLines.joinLines(inserted, text), origins)
    }

    /**
     * [text] with a `{chorus}` recall right after the block [block], a blank line between them; [text] itself where
     * [chorusRecallsAfter] says no.
     */
    public fun withChorusRecalled(text: String, block: Int): String {
        val blocks = blocksOf(text)
        if (!chorusRecallsAfter(blocks).getOrElse(block) { false }) return text
        val after = blocks[block]
        val lines = ChordProLines.splitLines(text)
        return ChordProLines.joinLines(withLinesAfterBlock(lines, after, after.lastLine, listOf(CHORUS)), text)
    }

    /**
     * For each of [blocks], whether a `{chorus}` recall after it repeats the same chorus for every reader: the last chorus
     * written at or before it must be everybody's. One with a selector (`{start_of_chorus-guitar}`) is left out for every
     * other instrument, whose players would recall an earlier chorus, or an empty one; a recall written with the selector
     * instead is dropped where the song is read as written, so the editor would lose the part it adds.
     */
    public fun chorusRecallsAfter(blocks: List<SongBlock>): List<Boolean> {
        var chorus: SongBlock? = null
        return blocks.map { block ->
            if (block.type == SectionType.Chorus && block.recall == null && block.isLyricSection) chorus = block
            chorus.let { it != null && it.selector == null }
        }
    }

    /**
     * [text] without the block [block] and one blank line beside it (the one before, else the one after), so that no two
     * blank lines are left nor one where it stood, unless the parts on either side, or the header and what leads the next
     * one, would be read as one; never the song's last block.
     */
    public fun withBlockRemoved(text: String, block: Int): String {
        val blocks = blocksOf(text)
        if (blocks.size <= 1) return text
        val removed = blocks.getOrNull(block) ?: return text
        val lines = ChordProLines.splitLines(text)
        val previous = blocks.getOrNull(block - 1)
        // A blank line the last line of the part before goes on in (`words \`) is that part's own, and parts nothing from it.
        val isPreviousAbove = previous?.lastLine == removed.leadLine - 1
        val blankBefore = !isPreviousAbove && removed.leadLine > 0 && lines[removed.leadLine - 1].isBlank()
        val blankAfter = !blankBefore && lines.getOrNull(removed.lastLine + 1)?.isBlank() == true
        val from = if (blankBefore) removed.leadLine - 1 else removed.leadLine
        val to = if (blankAfter) removed.lastLine + 1 else removed.lastLine
        // A part running on that the removed one stood after would take in the lines following it as its own, and so would
        // the header, the lead of the part after it included.
        val next = blocks.getOrNull(block + 1)
        // A line going on in the blank line taken out (`# a note \`) would go on in the next part.
        val isContinued = blankBefore && lines.getOrNull(from - 1)?.endsWith(ChordProContinuations.MARKER) == true
        val isJoining = isContinued || (previous == null || runsOn(previous)) && next != null && (runsOn(next) || next.leadLine < next.firstLine) &&
            (isPreviousAbove || lines.getOrNull(from - 1)?.isNotBlank() == true) && lines.getOrNull(to + 1)?.isNotBlank() == true
        val kept = lines.subList(0, from).toMutableList()
        closingLineBetween(lines, previous, next)?.let { kept.add(blocks[block - 1].lastLine + 1, it) }
        val after = ChordProLines.joinLines(kept + (if (isJoining) listOf("") else emptyList()) + lines.subList(to + 1, lines.size), text)
        return ChordProBlockTimings.withTimingsKept(text, after, blocks.indices.filter { it != block })
    }

    /**
     * [text] with the section [block] written as the environment [environment] (`verse`, `pre-chorus`) labelled [label]
     * (none where null or blank): its start and end lines written again where it has them, else the section put in an
     * environment of its own, a Campfire 3 heading replaced by its start line. Every section plays what it played before
     * ([ChordProSungSections.withPlaysKept]): one bound by its old name, or sung over an unlabelled grid in it found by that
     * name, names that grid as it is found now, and one its new name would bind plays nothing still. A recall is labelled alone, and a block that is no lyric
     * section ([SongBlock.isLyricSection]) left as it is. The selector of its start line is kept where the new kind takes one.
     */
    public fun withBlockRenamed(text: String, block: Int, environment: String, label: String?): String {
        val renamed = blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection || it.recall != null } ?: return text
        val (start, end) = environmentLinesOf(environment, label) ?: return text
        val lines = ChordProContinuations.endedAt(ChordProLines.splitLines(text), renamed.lastLine).toMutableList()
        if (renamed.recall != null) {
            lines.writeOver(renamed.firstLine, renamed.lastLine - renamed.firstLine + 1, recallLineOf(label))
            return ChordProLines.joinLines(lines, text)
        }
        val startLine = startLineOf(text, renamed)
        // A start line written over several (`{start_of_verse: Verse \` and `  one}`) is written again as one.
        val startLineCount = if (ChordProContinuations.opensDirective(lines[startLine])) ChordProContinuations.lineCountAt(lines, startLine) else 1
        when {
            renamed.environment != null -> {
                if (renamed.isClosed) lines[renamed.lastLine] = end else lines.add(renamed.lastLine + 1, end)
                // The players a section is written for stay its players, where its new kind can be written for some.
                lines.writeOver(startLine, startLineCount, renamed.selector?.let { ChordProConditionals.withSelector(start, it) } ?: start)
            }
            isHeading(text, renamed) -> {
                lines.add(renamed.lastLine + 1, end)
                lines.writeOver(startLine, startLineCount, start)
            }
            else -> {
                lines.add(renamed.lastLine + 1, end)
                lines.add(renamed.firstLine, start)
            }
        }
        return ChordProSungSections.withPlaysKept(text, ChordProLines.joinLines(lines, text))
    }

    /** The [count] lines from [at] written over by [line] alone. */
    private fun MutableList<String>.writeOver(at: Int, count: Int, line: String) {
        repeat(count - 1) { removeAt(at + 1) }
        set(at, line)
    }

    /**
     * Whether [block] takes in a line written directly after it, or may be taken in by one running on before it: a paragraph,
     * a Campfire 3 heading, and a grid or tab outside a section (which opens a paragraph of its own), never an environment
     * nor a recall.
     */
    private fun runsOn(block: SongBlock) = block.environment == null && block.recall == null

    /**
     * The lines of [block] from [start], closed where it was left open ([BlockEndings.closingLineOf]): placed before other lines,
     * an open environment would take them in as its own.
     */
    internal fun linesOf(lines: List<String>, block: SongBlock, start: Int): List<String> {
        val closing = BlockEndings.closingLineOf(lines, block) ?: return lines.subList(start, block.lastLine + 1)
        return ChordProContinuations.endedAt(lines, block.lastLine).subList(start, block.lastLine + 1) + closing
    }

    /**
     * The line closing [block] ([BlockEndings.closingLineOf]) where [next] comes to stand after it and opens with anything but a
     * start line that ends it ([BlockEndings.isEndedBy]).
     */
    private fun closingLineBetween(lines: List<String>, block: SongBlock?, next: SongBlock?): String? =
        block?.takeIf { next != null && (next.environment == null || next.leadLine < next.firstLine || !BlockEndings.isEndedBy(lines, it, lines[next.startLine])) }?.let { BlockEndings.closingLineOf(lines, it) }

    /** [lines] with [added] after the block [block], which ends there ([BlockEndings.closingLineOf]) unless their start line ends it. */
    internal fun withLinesAfterBlock(lines: List<String>, block: SongBlock, after: Int, added: List<String>): List<String> {
        val closing = if (BlockEndings.isEndedBy(lines, block, added.first())) null else BlockEndings.closingLineOf(lines, block)
        if (closing == null) return withLinesAfter(lines, after, added)
        return withLinesAfter(ChordProLines.inserted(lines, block.lastLine + 1, listOf(closing)), after + 1, added)
    }

    /** [lines] with [added] after the line [after], a blank line between, and one after them where a line follows. */
    internal fun withLinesAfter(lines: List<String>, after: Int, added: List<String>): List<String> {
        val next = lines.getOrNull(after + 1)
        val trailing = if (next != null && next.isNotBlank()) listOf("") else emptyList()
        return ChordProLines.inserted(lines, after + 1, listOf("") + added + trailing)
    }

    /**
     * The written line of [lines] what is added after the block [after] of [blocks] follows ([withLinesAfter]): its last
     * line, else (the song's last block) the last line holding anything, so that what is added after the last part ends
     * the song, after its tail.
     */
    internal fun lineEndingBlock(lines: List<String>, blocks: List<SongBlock>, after: Int): Int =
        if (after == blocks.lastIndex) lines.indexOfLast { it.isNotBlank() } else blocks[after].lastLine

    /** Where the first of [scanned] (in order of their lines) at or after the written line [line] stands among them. */
    private fun scannedAt(scanned: List<ChordProLineScanner.ScannedLine>, line: Int) = scanned.binarySearchBy(line) { it.index }.let { if (it >= 0) it else -it - 1 }

    /** The environment of every grid of [spans] (in order of their lines) starting from [firstLine] to [lastLine]. */
    private fun gridsOf(spans: List<GridEnvironmentSpan>, firstLine: Int, lastLine: Int): List<Int> {
        val from = spans.binarySearchBy(firstLine) { it.start }.let { if (it >= 0) it else -it - 1 }
        return (from until spans.size).asSequence().map(spans::get).takeWhile { it.start <= lastLine }.map { it.environment }.toList()
    }

    /**
     * The last line of a section reading from [firstLine] to [endLine] that is not blank: a `{tempo}` or `{time}` line ending
     * a section left with no end line is the next one's ([SongBlock.leadLine]) where that one starts directly below it, as
     * the strokes drawn on notation starting there are (and a `#` line above those, which the section never read), and
     * a change in this one before a blank line or the file's end. The blank lines above what is the next one's are neither's.
     * A blank line a backslash goes on in is part of the line before it.
     */
    private fun lastLineOf(lines: List<String>, firstLine: Int, endLine: Int): Int {
        fun lastWrittenFrom(line: Int): Int {
            var last = line
            while (last > firstLine && lines[last].isBlank() && !lines[last - 1].endsWith(ChordProContinuations.MARKER)) last--
            return last
        }
        var last = lastWrittenFrom(maxOf(endLine, firstLine))
        val isNextDirectlyAfter = last == endLine && lines.getOrNull(endLine + 1)?.isNotBlank() == true
        if (isNextDirectlyAfter && isNotationStart(lines[endLine + 1])) while (last > firstLine && (LyricMarkLines.isStroke(lines[last]) || lines[last].trimStart().startsWith(SOURCE_COMMENT))) last--
        if (isNextDirectlyAfter) last = ChordProSectionTimings.startAbove(lines, last + 1, from = firstLine + 1) - 1
        return lastWrittenFrom(last)
    }

    /** The first of the `{tempo}` and `{time}` lines standing directly before [firstLine], never one of the header's. */
    private fun leadLineOf(lines: List<String>, firstLine: Int, bodyStart: Int): Int = ChordProSectionTimings.startAbove(lines, firstLine, from = bodyStart)

    /**
     * The lines of [group] that are its own (its start, the end line that ended it, or its heading, and its sung-over and style
     * lines, which its head shows and its part's sheet edits, an unreadable `{x_campfire_over}` included), none of its contents.
     */
    private fun ownLinesOf(group: SectionGroup): Set<Int> = when {
        group.isExplicit -> setOfNotNull(group.startLine, group.endLine.takeIf { group.isEnded })
        group.isParagraph -> emptySet()
        else -> setOf(group.startLine)
    } + group.directiveLines + group.styleLines

    /**
     * Where a line put first among the lines of the section [block] goes (before the written line returned): right after
     * its start line or Campfire 3 heading, else before a paragraph's first line.
     */
    internal fun openingLineOf(text: String, block: SongBlock): Int {
        val lines = ChordProLines.splitLines(text)
        val start = startLineOf(text, block)
        return when {
            block.environment != null -> start + if (ChordProContinuations.opensDirective(lines[start])) ChordProContinuations.lineCountAt(lines, start) else 1
            isHeading(text, block) -> start + 1
            else -> start
        }
    }

    /**
     * The line that opened the section [block]: its start line or heading, after any directive heading it, or a paragraph's
     * first line, from the strokes drawn on that (on a tab or a grid it starts with too) on.
     */
    internal fun startLineOf(text: String, block: SongBlock): Int {
        val groups = ChordProParser.readAsWritten(text).groups
        val group = block.section?.let(groups::getOrNull) ?: return block.firstLine
        return if (group.isParagraph) group.insertAt else group.startLine
    }

    internal fun isHeading(text: String, block: SongBlock): Boolean {
        val group = block.section?.let(ChordProParser.readAsWritten(text).groups::getOrNull) ?: return false
        return !group.isParagraph && !group.isExplicit
    }

    private fun isNotationStart(line: String) = ChordProLineScanner.scan(listOf(line)).firstOrNull()?.directive?.name?.let(ChordProEnvironments::startOfEnvironment)?.lowercase() in ChordProEnvironments.delegateEnvironments

    internal fun isStartLine(line: String) = ChordProLineScanner.scan(listOf(line)).firstOrNull()?.directive?.name?.let(ChordProEnvironments::startOfEnvironment) != null

    /**
     * The start and end lines of the environment [environment] (`verse`, `pre-chorus`) labelled [label] (none where null or
     * blank), or null where nothing is left of its name.
     */
    internal fun environmentLinesOf(environment: String, label: String?): Pair<String, String>? {
        val name = environment.trim().lowercase().filter { !it.isWhitespace() && it != '{' && it != '}' && it != ':' }.ifEmpty { return null }
        val value = label?.let(::labelValueOf)
        return (if (value == null) "{start_of_$name}" else "{start_of_$name: $value}") to "{end_of_$name}"
    }

    /** A `{chorus}` recall labelled [label] (none where null or blank). */
    internal fun recallLineOf(label: String?): String = label?.let(::labelValueOf)?.let { "{chorus: $it}" } ?: CHORUS

    /** A label as a section's start line writes it: bare where ChordPro reads it back whole, else quoted. */
    private fun labelValueOf(label: String): String? {
        val clean = label.filter { it != '{' && it != '}' && it != '\n' && it != '\r' }.trim().takeIf { it.isNotEmpty() } ?: return null
        return if (clean.any { it == '"' || it == '=' || it == '\'' }) "label=\"${clean.replace('"', '\'')}\"" else clean
    }
}
