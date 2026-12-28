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
import com.pandulapeter.campfire.chordpro.edit.ChordProLyricWords
import com.pandulapeter.campfire.chordpro.edit.ChordProMetadataFields
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockChords
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockLines
import com.pandulapeter.campfire.chordpro.grid.ChordProBlockSections
import com.pandulapeter.campfire.chordpro.grid.ChordProSongBlocks
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals

/**
 * What the editor's edits promise, held against generated songs of the lines an edit by line number gets wrong: chord rows
 * holding marks, lines going on in the next, brackets, tabs, grids, and sections left open, and strokes. Every word, chord,
 * and stroke not asked to change is read after the edit as it was before it, and as the same kind of line.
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
        assertEquals(emptyList(), linesOf(removed) - lines.toSet(), "$block removed:\n$removed")
        ChordProBlockSections.withBlockMerged(text, block)?.let { assertEquals(lines, linesOf(it.text), "$block merged:\n${it.text}") }
    }

    @Test
    fun `a line typed into a part is read as words and changes no other line`() = forEachEdited { text, random ->
        val blocks = ChordProSongBlocks.blocksOf(text)
        val block = if (blocks.isEmpty()) return@forEachEdited else random.nextInt(blocks.size)
        if (!blocks[block].isLyricSection || blocks[block].recall != null) return@forEachEdited
        // Every place the Visual pane asks for: beside a line, after all the part holds, and first in it.
        val places = blocks[block].lines.flatMap { listOf(it.line, it.lastLine + 1) } + listOfNotNull(blocks[block].contents.lastOrNull()?.let { it.lastLine + 1 }) + null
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

    private fun forEachEdited(check: (String, Random) -> Unit) =
        forEachGeneratedSong(SEEDS, ITERATIONS, generate = { nextSong() }) { text -> repeat(3) { check(text, Random(it)) } }

    private fun sectionLinesOf(text: String) = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }

    /** Every line of the sections of [text] that is not blank, as the kind it is read as. */
    private fun linesOf(text: String) = sectionLinesOf(text).filter { it != ChordProLine.Blank }.map { line ->
        when (line) {
            is ChordProLine.Lyrics -> "${line.text.trim()} ${line.chords.map { "${it.position}${it.name}" }} ${line.marks.size}"
            is ChordProLine.Tab -> "Tab ${line.text}"
            is ChordProLine.Grid -> "Grid ${line.tokens}"
            is ChordProLine.Verbatim -> "${line.environment} ${line.text}"
            else -> line.toString()
        }
    }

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
            addAll(nextPart())
            if (nextInt(5) > 0) add("")
        }
    }

    private fun Random.nextPart(): List<String> = when (nextInt(13)) {
        0, 1 -> nextLyrics()
        2 -> listOf("{start_of_verse}") + nextLyrics() + "{end_of_verse}"
        3 -> listOf("{start_of_chorus: Refrain}") + nextLyrics() + listOf("") + nextLyrics() + "{end_of_chorus}"
        // Left open: the next start line ends it, or the end of the song.
        4 -> listOf("{start_of_bridge}") + nextLyrics()
        5 -> listOf("{start_of_tab}", "e|--1--3--|") + listOf("", "{end_of_tab}").random(this)
        6 -> listOf("{start_of_grid}", "| Am . | G . |") + listOf("", "{end_of_grid}").random(this)
        7 -> listOf("{start_of_verse}") + nextLyrics() + listOf("{start_of_tab}", "e|--5--|") + listOf("", "{end_of_tab}", "{end_of_verse}").random(this)
        9 -> listOf("{start_of_chorus}") + nextLyrics() + listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}") + listOf("", "{end_of_chorus}").random(this)
        10 -> listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}")
        // An end line of something not open: the parser ends the section at notation's, never at a tab's.
        11 -> listOf("{start_of_chorus}") + nextLyrics() + listOf("{end_of_abc}", "{end_of_tab}", "{end_of_bridge}").random(this)
        8 -> listOf("{start_of_verse}") + nextLyrics() + listOf("{start_of_grid}", "| Em . |") + listOf("", "{end_of_grid}", "{end_of_verse}").random(this)
        else -> listOf("Verse 1:") + nextLyrics()
    }

    private fun Random.nextLyrics() = List(nextInt(1, 4)) {
        listOfNotNull("{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"1\" path=\"0 0 9 9\"}".takeIf { nextInt(5) == 0 }) + LYRICS.random(this)
    }.flatten()

    private companion object {
        val SEEDS = 1..3
        const val ITERATIONS = 100
        const val TYPED = "zed"
        val HEADER = listOf("{title: Foo}", "{key: Bm}", "{artist: One}", "# my note \\", "# a note")
        val LYRICS = listOf(
            listOf("[Am]Some [G]words"), listOf("plain words here"), listOf("| [Am] . . . |"), listOf("[*riff] [G] . [C] x2"), listOf("[Am] [G]"),
            listOf("   [Am]    [G]", "Sing this line"), listOf("  [Am]     [G]", "a [not closed"), listOf(" [Am]    [G]", "Sing \\", "  the rest"),
            listOf("going \\", "[G]on now"), listOf("a [not closed"), listOf("words [D]here] too"), listOf("<b>bo[C]ld</b> x"),
        )
    }
}
