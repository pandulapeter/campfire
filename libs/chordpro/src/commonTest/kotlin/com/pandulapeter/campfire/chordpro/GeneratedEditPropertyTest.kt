/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro

import com.pandulapeter.campfire.chordpro.edit.ChordProCaretSections
import com.pandulapeter.campfire.chordpro.edit.ChordProChordLinesAbove
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricChords
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.grid.BackingAddition
import com.pandulapeter.campfire.chordpro.grid.BlockEndings
import com.pandulapeter.campfire.chordpro.grid.ChordProAddedBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChanges
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockComments
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockItems
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProChartCopy
import com.pandulapeter.campfire.chordpro.grid.ChordProGridFolds
import com.pandulapeter.campfire.chordpro.grid.ChordProGridLengths
import com.pandulapeter.campfire.chordpro.grid.ChordProGridSections
import com.pandulapeter.campfire.chordpro.grid.ChordProGridWriter
import com.pandulapeter.campfire.chordpro.grid.ChordProSectionTimings
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSuggestions
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent
import com.pandulapeter.campfire.chordpro.grid.SongBlockContent.Change.Setting
import com.pandulapeter.campfire.chordpro.grid.SongBlockLine
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import com.pandulapeter.campfire.testing.HardName
import com.pandulapeter.campfire.testing.HardText
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the editor's edits promise, held against generated songs of the lines an edit by line number gets wrong: chord rows
 * holding marks, lines going on in the next, brackets, tabs, grids, and sections left open, tempo and time signature lines
 * before parts and inside them, and strokes. Every word, chord,
 * and stroke not asked to change is read after the edit as it was before it, and as the same kind of line. A tab or a grid
 * that a `#` line or a picture cuts into several items has them moved past one another alone: one removed, or
 * moved past what is not of the same tab, leaves the rest where it stands, whatever that is then read as.
 */
internal class GeneratedEditPropertyTest {

    @Test
    fun `a part moved is all the song reads otherwise and a far move is the same as many near ones`() = forEachEdited { text, random ->
        val count = ChordProSongBlocks.blocksOf(text).size
        if (count > 1) {
            val from = random.nextInt(count)
            val to = random.nextInt(count)
            val moved = ChordProSongBlocks.withBlockMoved(text, from, to - from)
            assertEquals(linesOf(text).sorted(), linesOf(moved).sorted(), "$from to $to:\n$moved")
            var stepped = text
            for (at in if (to > from) from until to else from downTo to + 1) stepped = ChordProSongBlocks.withBlockMoved(stepped, at, if (to > from) 1 else -1)
            assertEquals(linesOf(stepped), linesOf(moved), "$from to $to:\n$moved\n---\n$stepped")
        }
    }

    @Test
    fun `a part copied taken out or joined to the one above leaves every other line as it was`() = forEachEdited { text, random ->
        val blocks = ChordProSongBlocks.blocksOf(text)
        val block = if (blocks.isEmpty()) return@forEachEdited else random.nextInt(blocks.size)
        val lines = linesOf(text)
        val copied = ChordProSongBlocks.withBlockDuplicated(text, block)
        assertEquals(lines.toSet(), linesOf(copied).toSet(), "$block copied:\n$copied")
        val removed = ChordProSongBlocks.withBlockRemoved(text, block)
        assertEquals(partsOf(text).filterIndexed { index, _ -> index != block || blocks.size == 1 }, partsOf(removed), "$block removed:\n$removed")
        ChordProBlockSections.withBlockMerged(text, block)?.let { assertEquals(lines, linesOf(it.text), "$block merged:\n${it.text}") }
    }

    @Test
    fun `a line typed into a part is read as words and changes no other line`() = forEachEdited { text, random ->
        val blocks = ChordProSongBlocks.blocksOf(text)
        val block = if (blocks.isEmpty()) return@forEachEdited else random.nextInt(blocks.size)
        if (!blocks[block].isLyricSection || blocks[block].recall != null) return@forEachEdited
        // Every place the Visual pane asks for: beside a line, after all the part holds, and first in it.
        val places = blocks[block].lines.flatMap { listOf(it.line, it.lastLine + 1) } + listOfNotNull(blocks[block].contents.lastOrNull { it.line >= blocks[block].firstLine }?.let { it.lastLine + 1 }) + null
        val before = places.random(random)
        val edit = ChordProBlockLines.withLinesAdded(text, block, before, listOf(TYPED), isChordPro = false) ?: throw AssertionError("$block before $before is refused")
        assertEquals(linesOf(text), linesOf(edit.text) - "$TYPED [] 0", "$block before $before:\n${edit.text}")
        assertEquals(listOf(TYPED), edit.lines.map { edit.text.lines()[it] })
    }

    @Test
    fun `a part renamed reads every line as it was and keeps the end lines of what it holds`() = forEachEdited { text, random ->
        val blocks = ChordProSongBlocks.blocksOf(text)
        val block = if (blocks.isEmpty()) return@forEachEdited else random.nextInt(blocks.size)
        if (!blocks[block].isLyricSection || blocks[block].recall != null) return@forEachEdited
        val renamed = ChordProSongBlocks.withBlockRenamed(text, block, environment = "outro", label = null)
        assertEquals(linesOf(text), linesOf(renamed), "$block:\n$renamed")
        assertEquals(runEndsOf(text), runEndsOf(renamed), "$block:\n$renamed")
        assertEquals("outro", ChordProSongBlocks.blocksOf(renamed).first { it.firstLine >= blocks[block].leadLine }.environment, "$block:\n$renamed")
    }

    @Test
    fun `a line joined to the one above keeps the words chords and strokes of both`() = forEachEdited { text, random ->
        // The editor never offers a join to a chord row holding marks, which would be words from then on.
        val line = ChordProSongBlocks.blocksOf(text).flatMap { it.lines.zipWithNext() }
            .filter { (above, line) -> line.lyrics != null && above.lyrics?.chords.orEmpty().none { it.isMark } }
            .randomOrNull(random)?.second?.line ?: return@forEachEdited
        val joined = ChordProLyricWords.withLineJoined(text, line)
        assertEquals(sungOf(text), sungOf(joined), "$line joined:\n$joined")
    }

    @Test
    fun `chords set over a part from another change no word mark or stroke and no other part`() = forEachEdited { text, random ->
        val blocks = ChordProSongBlocks.blocksOf(text)
        val source = if (blocks.isEmpty()) return@forEachEdited else random.nextInt(blocks.size)
        val target = random.nextInt(blocks.size)
        val copied = ChordProBlockChords.withChordsCopied(text, source, target) ?: return@forEachEdited
        val blocksNow = ChordProSongBlocks.blocksOf(copied)
        assertEquals(blocks.indices - target, blocksNow.indices.filter { blocksNow[it] == blocks.getOrNull(it) } - target, "$source to $target:\n$copied")
        assertEquals(blocks[target].lines.map { it.lyrics?.markedWords }, blocksNow[target].lines.map { it.lyrics?.markedWords }, "$source to $target:\n$copied")
    }

    @Test
    fun `chords written above set into their lyric keep every word chord and stroke`() = forEachEdited { text, _ ->
        ChordProChordLinesAbove.merged(text)?.let { merged ->
            assertEquals(sungOf(text).first, sungOf(merged).first, merged)
            assertEquals(sungOf(text).second.sorted(), sungOf(merged).second.sorted(), merged)
            assertEquals(sungOf(text).third, sungOf(merged).third, merged)
        }
    }

    @Test
    fun `a title and a section’s style line written change no line of the song`() = forEachEdited { text, random ->
        val titled = ChordProMetadataFields.set(text, mapOf(ChordProMetadataFields.Field.TITLE to TYPED))
        assertEquals(TYPED, ChordProParser.parse(titled).metadata.title, titled)
        assertEquals(ChordProParser.parse(text).metadata.key, ChordProParser.parse(titled).metadata.key, titled)
        assertEquals(linesOf(text), linesOf(titled), titled)
        ChordProCaretSections.styleNamed(text, random.nextInt(text.length + 1))?.let { assertEquals(linesOf(text), linesOf(it.text), it.text) }
    }

    @Test
    fun `whatever else is added moved or set in a part or a grid loses no line of the song`() {
        val made = mutableSetOf<String>()
        forEachEdited { text, random -> assertLosesNoLine(text, placeIn(text, random), made) }
        // An edit that is refused in every song would be held by nothing here.
        assertEquals(emptySet(), additions.keys + moves.keys + rewrites.keys - made, "Never made")
    }

    private fun assertLosesNoLine(text: String, place: Place, made: MutableSet<String>) {
        val lines = linesOf(text)
        additions.forEach { (name, edit) ->
            val edited = edit(place) ?: return@forEach
            made += name
            assertEquals(emptyList(), lines.withoutEach(linesOf(edited)), "$name $place:\n$edited")
        }
        moves.forEach { (name, edit) ->
            val edited = edit(place) ?: return@forEach
            made += name
            assertEquals(lines.sorted(), linesOf(edited).sorted(), "$name $place:\n$edited")
        }
        rewrites.forEach { (name, edit) ->
            val edited = edit(place) ?: return@forEach
            made += name
            assertEquals(wordsOf(text), wordsOf(edited), "$name $place:\n$edited")
        }
    }

    @Test
    fun `a chart copied out of a song plays every grid at its tempo and in its time signature`() = forEachEdited { text, _ ->
        val chart = ChordProChartCopy.chartOf(text, ChordProParser.summarize(text).metadata) ?: return@forEachEdited
        fun timings(song: String) = ChordProSectionTimings.timingsOf(song).map { it.tempo to it.time }
        assertEquals(timings(text), timings(chart), chart)
    }

    @Test
    fun `a line an item or a grid taken out takes nothing else with it`() = forEachEdited { text, random ->
        val place = placeIn(text, random)
        val blocks = ChordProSongBlocks.blocksOf(text)
        fun assertOnly(name: String, asked: List<String>, edited: String?) {
            if (edited == null) return
            val gone = linesOf(text).withoutEach(linesOf(edited))
            assertEquals(emptyList(), gone.withoutEach(asked), "$name $place:\n$edited")
            assertEquals(emptyList(), linesOf(edited).withoutEach(linesOf(text)), "$name $place:\n$edited")
        }
        val line = blocks.getOrNull(place.block)?.lines?.getOrNull(place.line)
        assertOnly("line removed", listOfNotNull(line?.lyrics?.let(::readAs)), ChordProBlockLines.withLineRemoved(text, place.block, place.line)?.text)
        val item = place.item
        if (item != null) {
            val asked = linesOf(text.lines().subList(item.first, item.last + 1).joinToString("\n"))
            assertOnly("item removed", asked, ChordProBlockItems.withItemRemoved(text, item))
        }
        val part = partsOf(text).getOrNull(place.block).orEmpty()
        assertOnly("chorus repeated", part, ChordProBlockSections.withChorusRepeated(text, place.block)?.text)
        val bars = linesOf(text).filter { it.startsWith("Grid ") }
        assertOnly("grid removed", bars, ChordProGridSections.withSectionRemoved(text, place.grid))
    }

    /** Where an edit is made: a part, a line of it, the written lines of one of the things it holds, and a grid, each at random. */
    private data class Place(val text: String, val block: Int, val line: Int, val after: Int, val item: IntRange?, val movedItem: IntRange?, val grid: Int, val otherGrid: Int, val isUp: Boolean)

    private fun placeIn(text: String, random: Random): Place {
        val blocks = ChordProSongBlocks.blocksOf(text)
        val grids = ChordProGridSections.sectionsOf(text).size
        val at = if (blocks.isEmpty()) 0 else random.nextInt(blocks.size)
        val block = blocks.getOrNull(at)
        val content = block?.contents?.randomOrNull(random)
        val isUp = random.nextBoolean()
        val lines = text.lines()
        val item = when {
            content == null || content is SongBlockContent.Line -> null
            block.isLyricSection || content.line !in block.firstLine..block.lastLine -> content.line..content.lastLine
            // The inside of a tune is typed with its start and end lines.
            else -> (block.startLine..block.lastLine).takeIf { block.isClosed }
        }
        return Place(
            text = text,
            block = at,
            line = random.nextInt(maxOf(1, block?.lines?.size ?: 0)),
            after = random.nextInt(-1, maxOf(1, block?.lines?.size ?: 0)),
            item = item?.takeIf { cutRunOf(lines, it) == null },
            movedItem = item?.takeIf { moved ->
                val beside = if (isUp) (0 until moved.first).lastOrNull { lines[it].isNotBlank() } else (moved.last + 1..lines.lastIndex).firstOrNull { lines[it].isNotBlank() }
                // An end line is no content's, but the run's it ends.
                val contents = blocks.flatMap { it.contents }
                val neighbour = beside?.let { if (isUp) contents.lastOrNull { it.line <= beside } else contents.firstOrNull { it.lastLine >= beside } }
                cutRunOf(lines, moved) == neighbour?.let { cutRunOf(lines, it.line..it.lastLine) }
            },
            grid = random.nextInt(maxOf(1, grids)),
            otherGrid = random.nextInt(maxOf(1, grids)),
            isUp = isUp,
        )
    }

    /** The start line of the tab or grid that [item] is one of several items of, a `#` line or a picture cutting it; null for an item that is a whole. */
    private fun cutRunOf(lines: List<String>, item: IntRange): Int? {
        val isStart = ChordProSongBlocks.isStartLine(lines[item.first])
        val isCut = BlockEndings.isInsideRun(lines, item.last + 1) || !isStart && BlockEndings.isInsideRun(lines, item.first)
        return if (isCut) (0..item.first).last { ChordProSongBlocks.isStartLine(lines[it]) } else null
    }

    /** Asserts that [text] is that of [place] with one lyric line more, equal to the one there and right after it. */
    private fun assertDuplicated(place: Place, text: String) {
        val blocks = ChordProSongBlocks.blocksOf(place.text)
        val lines = blocks.flatMap { it.lines }
        val at = blocks.take(place.block).sumOf { it.lines.size } + place.line
        assertEquals((lines.take(at + 1) + lines.drop(at)).map(::wordsOf), ChordProSongBlocks.blocksOf(text).flatMap { it.lines }.map(::wordsOf), "Line $at of ${place.text} duplicated: $text")
    }

    private fun wordsOf(line: SongBlockLine) = line.lyrics?.let { lyrics -> lyrics.text to lyrics.chords }

    private val additions = mapOf<String, (Place) -> String?>(
        "section inserted" to { ChordProBlockSections.withSectionInserted(it.text, it.block, "verse", null)?.text },
        "section inserted first" to { ChordProBlockSections.withSectionInserted(it.text, null, "verse", null)?.text },
        "song pasted" to { ChordProBlockSections.withFragmentAdded(it.text, it.block, PASTED)?.text },
        "stanzas pasted" to { ChordProBlockSections.withVersesAdded(it.text, it.block, listOf(listOf(TYPED), listOf(TYPED)), isChordPro = false)?.text },
        "line duplicated" to { place -> ChordProBlockLines.withLineDuplicated(place.text, place.block, place.line)?.text?.also { assertDuplicated(place, it) } },
        "tab added" to { ChordProBlockSections.withEnvironmentAdded(it.text, it.block, listOf("{start_of_tab}", "e|--7--|", "{end_of_tab}"))?.text },
        "tempo pasted" to { place ->
            val line = ChordProSongBlocks.blocksOf(place.text).getOrNull(place.block)?.lines?.getOrNull(place.line)?.line
            ChordProBlockLines.withDirectivesAdded(place.text, place.block, line, listOf("{tempo: 70}"))?.text
        },
        "chorus recalled" to { ChordProSongBlocks.withChorusRecalled(it.text, it.block) },
        "part split" to { ChordProBlockSections.withBlockSplit(it.text, it.block, it.line, "verse", null)?.text },
        "comment added" to { ChordProBlockComments.withCommentAdded(it.text, it.block, it.after, TYPED)?.text },
        "comment added after a part" to { ChordProBlockComments.withCommentAfterBlock(it.text, it.block, TYPED)?.text },
        "tempo changed after a line" to { ChordProBlockChanges.withChangeAdded(it.text, it.block, it.after, Setting.TEMPO, "120")?.text },
        "time changed before a part" to { ChordProBlockChanges.withChangeBefore(it.text, it.block, Setting.TIME, "4/4")?.text },
        "part tempo set" to { ChordProBlockTimings.withTempo(it.text, it.block, "66", "120") },
        "part tempo cleared" to { ChordProBlockTimings.withTempo(it.text, it.block, null, "120") },
        "part time set" to { ChordProBlockTimings.withTime(it.text, it.block, "6/8", "4/4") },
        "grid copied" to { ChordProGridSections.withSectionDuplicated(it.text, it.grid) },
        "grid added" to { ChordProGridSections.withSectionAdded(it.text, it.grid, "New", listOf(listOf(listOf("D")))) },
        "grid added before" to { ChordProGridSections.withSectionAddedBefore(it.text, it.grid, "New", listOf(listOf(listOf("D")))) },
        "grid named" to { ChordProGridSections.withLabel(it.text, it.grid, "Named") },
        "grid hidden" to { ChordProGridSections.withHidden(it.text, it.grid, isHidden = true) },
        "grid tempo set" to { ChordProSectionTimings.withTempo(it.text, it.grid, "66", "120") },
        "grid tempo cleared" to { ChordProSectionTimings.withTempo(it.text, it.grid, null, "120") },
        "grid time set" to { ChordProSectionTimings.withTime(it.text, it.grid, "6/8", "4/4") },
        "part sung over a grid" to { ChordProSungSections.withSungOver(it.text, it.block, "Riff", null, null) },
        "backing added" to { (ChordProAddedBacking.withBackingAddedEverywhere(it.text, { part -> "Part $part" }, 4) as? BackingAddition.Written)?.text },
    )

    private val moves = mapOf<String, (Place) -> String?>(
        "line moved" to { ChordProBlockLines.withLineMoved(it.text, it.block, it.line, it.isUp)?.text },
        "item moved" to { place -> place.movedItem?.let { ChordProBlockItems.withItemMoved(place.text, it, place.isUp)?.text } },
        "grid moved" to { ChordProGridSections.withSectionMoved(it.text, it.grid, it.otherGrid - it.grid) },
    )

    /** Edits of bars, chords, and marks, which change no word sung and nothing that is neither. */
    private val rewrites = mapOf<String, (Place) -> String?>(
        "bar written" to { place -> place.writtenBar { line, bar -> ChordProGridWriter.withBar(place.text, place.grid, line, bar, NEW_BAR) } },
        "bar added" to { place -> place.writtenBar { line, bar -> ChordProGridWriter.withBarAdded(place.text, place.grid, line, bar + 1, NEW_BAR) } },
        "bar removed" to { place -> place.writtenBar { line, bar -> ChordProGridWriter.withBarRemoved(place.text, place.grid, line, bar) } },
        "bar added last" to { ChordProGridSections.withBarAppended(it.text, it.grid, NEW_BAR) },
        "grid repeated" to { ChordProGridSections.withPasses(it.text, it.grid, 3) },
        "grid slower" to { ChordProGridLengths.withChordsLonger(it.text, it.grid) },
        "grid faster" to { ChordProGridLengths.withChordsShorter(it.text, it.grid) },
        "grid folded" to { ChordProGridFolds.withFoldFor(it.text, it.block, it.grid) },
        "grid styled" to { ChordProGridSections.withSectionStyle(it.text, it.grid, "folk") },
        "part silent" to { ChordProSungSections.withoutBacking(it.text, it.block) },
        "suggestion taken" to { ChordProSungSuggestions.withSuggestionTaken(it.text, it.grid) },
        "chord added" to { place -> place.lyricLineEdited { text, line -> ChordProLyricChords.withChordAdded(text, line, 1, "Dm") } },
        "chord moved" to { place -> place.lyricLineEdited { text, line -> ChordProLyricChords.withChordMoved(text, line, 0, 2) } },
        "chord removed" to { place -> place.lyricLineEdited { text, line -> ChordProLyricChords.withChordRemoved(text, line, 0) } },
        "line unbroken" to { place -> place.lyricLineEdited { text, _ -> text } },
        "line coloured" to { place -> place.lyricLineEdited { text, line -> ChordProBlockChanges.withLinesColored(text, line..line, Setting.TEXT_COLOR, "red")?.text } },
        "change written" to { place -> place.change?.let { ChordProBlockChanges.withChangeWritten(place.text, it, "90") } },
        "change removed" to { place -> place.change?.let { ChordProBlockChanges.withChangeRemoved(place.text, it) } },
    )

    private val Place.change get() = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.contents?.filterIsInstance<SongBlockContent.Change>()?.firstOrNull()

    private fun Place.writtenBar(edit: (line: Int, bar: Int) -> String): String? =
        ChordProGridSections.sectionsOf(text).getOrNull(grid)?.bars?.lastOrNull()?.let { edit(it.line, it.bar) }

    /** Edits a line of lyrics at its first written line, on one line as the pane writes it before any edit of its letters. */
    private fun Place.lyricLineEdited(edit: (text: String, line: Int) -> String?): String? {
        val at = ChordProSongBlocks.blocksOf(text).getOrNull(block)?.takeIf { it.isLyricSection }?.lines?.getOrNull(line)?.takeIf { it.lyrics != null }?.line ?: return null
        return edit(ChordProLyricWords.withLineUnbroken(text, at), at)
    }

    private fun List<String>.withoutEach(others: List<String>) = toMutableList().apply { others.forEach(::remove) }.toList()

    private fun forEachEdited(check: (String, Random) -> Unit) =
        forEachGeneratedSong(SEEDS, ITERATIONS, generate = { nextSong() }) { text -> repeat(3) { check(text, Random(it)) } }

    private fun sectionLinesOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }

    /** Every line of the sections of [text] that is not blank, as the kind it is read as. */
    private fun linesOf(text: String) = sectionLinesOf(text).filter { it != ChordProLine.Blank }.map(::readAs)

    private fun readAs(line: ChordProLine) = when (line) {
        is ChordProLine.Lyrics -> "${line.text.trim()} ${line.chords.map { "${it.position}${it.name}" }} ${line.marks.size}"
        is ChordProLine.Tab -> "Tab ${line.text}"
        is ChordProLine.Grid -> "Grid ${line.tokens}"
        is ChordProLine.Verbatim -> "${line.environment} ${line.text}"
        else -> line.toString()
    }

    /** The lines of each part of [text] ([linesOf]), a recall's and an empty environment's none. */
    private fun partsOf(text: String): List<List<String>> {
        val song = ChordProParser.parse(text)
        return ChordProSongBlocks.blocksOf(text).map { block ->
            block.pieces.map(song.blocks::get).filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filter { it != ChordProLine.Blank }.map(::readAs)
        }
    }

    /** The words sung in [text], their spacing aside, and its other lines that are no bars. */
    private fun wordsOf(text: String) = sungOf(text).first to
        sectionLinesOf(text).filter { it != ChordProLine.Blank && it !is ChordProLine.Lyrics && it !is ChordProLine.Grid }.map(::readAs)

    private fun runEndsOf(text: String) = text.lines().filter { it == "{end_of_tab}" || it == "{end_of_grid}" }

    /** The letters sung in [text], its chords, and how many strokes it has, in order. */
    private fun sungOf(text: String): Triple<String, List<String>, Int> {
        val lyrics = sectionLinesOf(text).filterIsInstance<ChordProLine.Lyrics>()
        return Triple(lyrics.joinToString("") { it.text }.filterNot(Char::isWhitespace), lyrics.flatMap { line -> line.chords.map { it.name } }, lyrics.sumOf { it.marks.size })
    }

    /** What no chord set over a line may change: its words (a row's spacing aside), its marks and annotations, and its strokes. */
    private val ChordProLine.Lyrics.markedWords get() = Triple(text.trim(), chords.filter { it.isMark || it.isAnnotation }.map { it.name }, marks.size)

    private fun Random.nextSong(): List<String> = buildList {
        repeat(nextInt(3)) { add(HEADER.random(this@nextSong)) }
        add("")
        repeat(nextInt(1, 6)) {
            if (nextInt(4) == 0) addAll(nextTimings())
            addAll(nextPart())
            if (nextInt(5) > 0) add("")
        }
    }

    private fun Random.nextPart(): List<String> = when (nextInt(16)) {
        0, 1 -> nextLyrics()
        2 -> listOf("{start_of_verse}") + nextLyrics() + "{end_of_verse}"
        3 -> listOf("{start_of_chorus: Refrain}") + nextLyrics() + listOf("") + nextLyrics() + "{end_of_chorus}"
        // Left open: the next start line ends it, or the end of the song.
        4 -> listOf("{start_of_bridge}") + nextLyrics()
        5 -> nextStrokes() + listOf("{start_of_tab}", "e|--1--3--|") + nextCut("e|--5--7--|") + listOf("", "{end_of_tab}").random(this)
        // A chart, its grids directly under each other or apart.
        6 -> List(nextInt(1, 4)) {
            (if (nextInt(3) == 0) nextTimings() else emptyList()) + nextStrokes() + listOf("{start_of_grid}", "| Am . | G . |") + nextCut("| C . | D . |") + listOf(listOf(), listOf(""), listOf("{end_of_grid}")).random(this)
        }.flatten()
        7 -> listOf("{start_of_verse}") + nextLyrics() + listOf("{start_of_tab}", "e|--5--|") + listOf("", "{end_of_tab}", "{end_of_verse}").random(this)
        9 -> listOf("{start_of_chorus}") + nextLyrics() + listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}") + listOf("", "{end_of_chorus}").random(this)
        10 -> listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}")
        // An end line of something not open: the parser ends the section at notation's, never at a tab's.
        11 -> listOf("{start_of_chorus}") + nextLyrics() + listOf("{end_of_abc}", "{end_of_tab}", "{end_of_bridge}").random(this)
        8 -> listOf("{start_of_verse}") + nextLyrics() + listOf("{start_of_grid}", "| Em . |") + listOf("", "{end_of_grid}", "{end_of_verse}").random(this)
        12 -> listOf("{chorus}")
        // A part just added, nothing typed into it yet.
        13 -> listOf("{start_of_verse}", "", "{end_of_verse}")
        14 -> listOf("{start_of_chorus}", "[C]Every time", "{end_of_chorus}")
        else -> listOf("Verse 1:") + nextLyrics()
    }

    /**
     * A tempo or a time signature, or both, with a blank line after them or directly before what follows; the first is at
     * times no line of its own, but what a comment or a row above goes on in.
     */
    private fun Random.nextTimings() = listOfNotNull(listOf("# a note \\", "[Am]Goes on \\").random(this).takeIf { nextInt(6) == 0 }) + List(nextInt(1, 3)) { TIMINGS.random(this) } + listOfNotNull("".takeIf { nextInt(3) == 0 })

    private fun Random.nextLyrics() = List(nextInt(1, 4)) {
        (if (nextInt(8) == 0) nextTimings() else emptyList()) + nextStrokes() + LYRICS.random(this)
    }.flatten()

    /** More of a tab or a grid, [row], under a `#` line or a picture, which its item on the pane ends at. */
    private fun Random.nextCut(row: String) = if (nextInt(5) == 0) listOf(listOf("# second half", "{image: src=a.png}").random(this), row) else emptyList()

    private fun Random.nextStrokes() = listOfNotNull("{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"1\" path=\"0 0 9 9\"}".takeIf { nextInt(5) == 0 })

    private companion object {
        val SEEDS = 1..3
        const val ITERATIONS = 100
        val NEW_BAR = listOf(listOf("D"))
        const val TYPED = "zed"
        val HEADER = listOf("{title: Foo}", "{key: Bm}", "{artist: One}", "# my note \\", "# a note", "{tempo: 100}")
        val TIMINGS = listOf("{tempo: 80}", "{tempo: 120}", "{time: 3/4}", "{tempo: Moderato}")
        const val PASTED = "[D]Pasted words\n\n{tempo: 70}\n{start_of_chorus}\nPasted too"
        val LYRICS = listOf(
            listOf("[Am]Some [G]words"), listOf("plain words here"), listOf("| [Am] . . . |"), listOf("[*riff] [G] . [C] x2"), listOf("[Am] [G]"),
            listOf("   [Am]    [G]", "Sing this line"), listOf("  [Am]     [G]", "a [not closed"), listOf(" [Am]    [G]", "Sing \\", "  the rest"),
            listOf("going \\", "[G]on now"), listOf("a [not closed"), listOf("words [D]here] too"), listOf("<b>bo[C]ld</b> x"),
            // But for directives cut short, two lines of which joined are at times a whole one (`{title:` and `{:}`).
        ) + (HardName.entries.map { it.text } + (HardText.entries - HardText.DIRECTIVES_CUT).map { it.text }).filter { it.length < MAX_LINE_LENGTH }.map { listOf("[Am]Now $it") }

        /** The longest texts are held by [GeneratedSongPropertyTest]: here every edit reads the song several times. */
        const val MAX_LINE_LENGTH = 500
    }
}
