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
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import com.pandulapeter.campfire.chordpro.model.ChordProLine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChordProSongBlocksTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}",
        "{tempo: 100}",
        "",
        "{start_of_grid: Intro}",
        "| G | C |",
        "{end_of_grid}",
        "",
        "{start_of_verse}",
        "[G]Paper boat on the [C]river",
        "",
        "Second stanza",
        "{end_of_verse}",
        "",
        "{tempo: 80}",
        "{start_of_chorus: Ember}",
        "[Am]Hold on",
        "{end_of_chorus}",
        "",
        "{chorus}",
        "",
        "A plain paragraph",
        "with two lines",
    )

    /** What each block of [text] is: its section's label or kind, or "recall", in order. */
    private fun names(text: String) = ChordProSongBlocks.blocksOf(text).map { block ->
        when {
            block.section == null -> "recall"
            block.label != null -> block.label
            else -> block.type.toString()
        }
    }

    @Test
    fun `a line of a block has the strokes drawn on it as the page reads them`() {
        fun stroke(at: Int) = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"$at\" path=\"0 0\"}"
        val drawn = text(
            "{start_of_verse}", stroke(1), "{comment: Softly}", stroke(2), "", "[C]One", "Two",
            stroke(3), "{start_of_tab}", "e|--0--|", "{end_of_tab}", "Three", stroke(4), "Four", "{end_of_verse}",
        )
        val lines = ChordProSongBlocks.blocksOf(drawn).single().lines.mapNotNull { it.lyrics }
        assertEquals(listOf("One" to listOf(1, 2), "Two" to emptyList(), "Three" to emptyList(), "Four" to listOf(4)), lines.map { line -> line.text to line.marks.map { it.position } })
        val read = ChordProParser.parse(drawn).blocks.filterIsInstance<ChordProBlock.Section>().flatMap { it.lines }.filterIsInstance<ChordProLine.Lyrics>()
        assertEquals(read.map { it.marks }, lines.map { it.marks })
    }

    @Test
    fun `a song’s blocks are its sections and recalls in order with the lines each spans`() {
        val blocks = ChordProSongBlocks.blocksOf(song)
        assertEquals(listOf("Intro", "Verse", "Ember", "recall", "Paragraph"), names(song))
        assertEquals(listOf(0), blocks[0].grids)
        assertEquals(7 to 11, blocks[1].firstLine to blocks[1].lastLine)
        assertEquals("verse", blocks[1].environment)
        assertEquals(13, blocks[2].leadLine)
        assertEquals(14, blocks[2].firstLine)
        assertEquals(18, blocks[3].firstLine)
        assertEquals(20 to 21, blocks[4].firstLine to blocks[4].lastLine)
        assertNull(blocks[4].environment)
    }

    @Test
    fun `a block’s lines are its lyrics with the blank lines between them`() {
        val lines = ChordProSongBlocks.blocksOf(song)[1].lines
        assertEquals(listOf(8, 9, 10), lines.map { it.line })
        assertEquals(listOf("Paper boat on the river", null, "Second stanza"), lines.map { it.lyrics?.text })
        assertEquals(listOf("G", "C"), lines[0].lyrics?.chords?.map { it.name })
        assertEquals(emptyList(), ChordProSongBlocks.blocksOf(song)[0].lines)
    }

    @Test
    fun `a recall is named by the song’s block it is`() {
        val recall = ChordProSongBlocks.blocksOf(song)[3]
        assertTrue(ChordProParser.readAsWritten(song).song.blocks[recall.recall!!] is ChordProBlock.ChorusRecall)
    }

    @Test
    fun `a section moved swaps with its neighbour and takes its tempo with it while the one passed keeps its own`() {
        val moved = ChordProSongBlocks.withBlockMoved(song, block = 2, offset = -1)
        assertEquals(listOf("Intro", "Ember", "Verse", "recall", "Paragraph"), names(moved))
        val lines = moved.lines()
        assertEquals("{tempo: 80}", lines[lines.indexOf("{start_of_chorus: Ember}") - 1])
        assertEquals("{tempo: 100}", lines[lines.indexOf("{start_of_verse}") - 1], moved)
    }

    @Test
    fun `a section moved down past two blocks lands after them`() {
        val moved = ChordProSongBlocks.withBlockMoved(song, block = 1, offset = 2)
        assertEquals(listOf("Intro", "Ember", "recall", "Verse", "Paragraph"), names(moved))
    }

    @Test
    fun `a move past either end changes nothing`() {
        assertEquals(song, ChordProSongBlocks.withBlockMoved(song, block = 0, offset = -1))
        assertEquals(song, ChordProSongBlocks.withBlockMoved(song, block = 4, offset = 1))
    }

    @Test
    fun `a section duplicated follows itself with its tempo and the one after keeps its own`() {
        val copied = ChordProSongBlocks.withBlockDuplicated(song, block = 2)
        assertEquals(listOf("Intro", "Verse", "Ember", "Ember", "recall", "Paragraph"), names(copied))
        assertEquals(2, copied.lines().count { it == "{tempo: 80}" })
    }

    @Test
    fun `a recall written after a chorus follows it with a blank line between`() {
        val recalled = ChordProSongBlocks.withChorusRecalled(song, block = 2)
        assertEquals(listOf("Intro", "Verse", "Ember", "recall", "recall", "Paragraph"), names(recalled))
        val lines = recalled.lines()
        assertEquals(listOf("{end_of_chorus}", "", "{chorus}", ""), lines.subList(16, 20))
    }

    @Test
    fun `a recall is written only after a chorus every player reads`() {
        val song = listOf("{soc}", "One", "{eoc}", "", "{start_of_chorus-guitar}", "Two", "{eoc}", "", "{sov}", "Three", "{eov}", "", "{soc}", "Four", "{eoc}")
            .joinToString("\n", postfix = "\n")
        assertEquals(listOf(true, false, false, true), ChordProSongBlocks.chorusRecallsAfter(ChordProSongBlocks.blocksOf(song)))
        assertEquals(song, ChordProSongBlocks.withChorusRecalled(song, block = 2))
        assertEquals(listOf(false), ChordProSongBlocks.chorusRecallsAfter(ChordProSongBlocks.blocksOf("{sov}\nOne\n{eov}\n")))
    }

    @Test
    fun `a section removed takes one blank line with it and its tempo while the rest keep theirs`() {
        val removed = ChordProSongBlocks.withBlockRemoved(song, block = 2)
        assertEquals(listOf("Intro", "Verse", "recall", "Paragraph"), names(removed))
        // The recall after it played at the chorus's tempo, and goes on doing so by a line of its own.
        val lines = removed.lines()
        assertEquals("{tempo: 80}", lines[lines.indexOf("{chorus}") - 1])
        assertEquals(1, lines.count { it == "{tempo: 80}" })
        assertEquals(false, removed.contains("\n\n\n"))
    }

    @Test
    fun `a section removed before a section of another tempo keeps the next one in its own`() {
        val removed = ChordProSongBlocks.withBlockRemoved(song, block = 0)
        assertEquals(listOf("Verse", "Ember", "recall", "Paragraph"), names(removed))
        assertEquals(1, removed.lines().count { it == "{tempo: 80}" })
    }

    @Test
    fun `an environment renamed rewrites its start and end lines`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(song, block = 1, environment = "bridge", label = null)
        val lines = renamed.lines()
        assertEquals("{start_of_bridge}", lines[7])
        assertEquals("{end_of_bridge}", lines[11])
        assertEquals(SectionType.Bridge, ChordProSongBlocks.blocksOf(renamed)[1].type)
    }

    @Test
    fun `a label is written on the start line and a quote is kept from breaking it`() {
        assertEquals("{start_of_chorus: Last one}", ChordProSongBlocks.withBlockRenamed(song, block = 2, environment = "chorus", label = "Last one").lines()[14])
        val quoted = ChordProSongBlocks.withBlockRenamed(song, block = 2, environment = "chorus", label = "Say \"hi\"")
        assertEquals("Say 'hi'", ChordProSongBlocks.blocksOf(quoted)[2].label)
    }

    @Test
    fun `a paragraph renamed is put in an environment of its own`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(song, block = 4, environment = "outro", label = null)
        assertEquals(listOf("{start_of_outro}", "A plain paragraph", "with two lines", "{end_of_outro}"), renamed.lines().subList(20, 24))
        assertEquals("outro", ChordProSongBlocks.blocksOf(renamed)[4].environment)
    }

    @Test
    fun `a recall renamed keeps its recall and gains a label`() {
        val renamed = ChordProSongBlocks.withBlockRenamed(song, block = 3, environment = "chorus", label = "Again")
        assertEquals("{chorus: Again}", renamed.lines()[18])
    }

    @Test
    fun `an environment left open is closed when it moves before another`() {
        val open = text("{start_of_verse}", "One", "", "{start_of_chorus}", "Two", "{end_of_chorus}")
        // The verse is closed by the chorus's start, so moved after it, it is closed by an end line of its own.
        val moved = ChordProSongBlocks.withBlockMoved(open, block = 0, offset = 1)
        assertEquals(listOf("Chorus", "Verse"), names(moved))
        assertEquals("{end_of_verse}", moved.lines().last { it.isNotEmpty() })
    }

    @Test
    fun `a block moved in a long song keeps every timing in time growing with its length`() {
        fun songOf(blocks: Int) = "{title: Song}\n{tempo: 100}\n{time: 3/4}\n" +
            (0 until blocks).joinToString("\n") { "\n{start_of_verse: V$it}\n[G]Words [C]here\n{end_of_verse}" }
        // Each block's timing read from the song parsed again takes time growing with the square of the blocks.
        assertTakesTimeInProportion(wholeSize = 1_024, inputOf = ::songOf) { ChordProSongBlocks.withBlockMoved(it, block = 0, offset = 1) }
    }

    @Test
    fun `a tempo line the parser cannot read is not copied before a moved block`() {
        val text = text(
            "{title: Song}", "{tempo: 100}", "",
            "{start_of_verse: A}", "Words", "{end_of_verse}", "",
            "{tempo: fast}", "{start_of_verse: B}", "Words", "{end_of_verse}", "",
            "{start_of_verse: C}", "Words", "{end_of_verse}",
        )
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 2, offset = -1)
        assertEquals(listOf("A", "C", "B"), names(moved))
        assertEquals(1, moved.lines().count { it == "{tempo: fast}" })
    }

    @Test
    fun `a long song’s blocks are read in time growing with its length`() {
        fun songOf(blocks: Int) = "{title: Song}\n" + (0 until blocks).joinToString("\n") {
            "\n{start_of_verse: V$it}\n[G]Words [C]here\n\nMore words\n{end_of_verse}\n\n{start_of_grid}\n| G |\n{end_of_grid}\n\n{chorus}"
        }
        // Each section's lines, grids, or recalls looked for over the whole song takes time growing with the square of its blocks.
        assertTakesTimeInProportion(wholeSize = 4_096, inputOf = ::songOf) { ChordProSongBlocks.blocksOf(it) }
        assertEquals(3 * 64, ChordProSongBlocks.blocksOf(songOf(64)).size)
    }

    @Test
    fun `a block with no end line moved never runs into the one after it`() {
        assertEquals("{comment: Chorus}\nLine B\n\nLine A\n", ChordProSongBlocks.withBlockMoved("Line A\n{comment: Chorus}\nLine B\n", block = 1, offset = -1))
        assertEquals("{comment: Chorus}\nLine B\n\nLine A", ChordProSongBlocks.withBlockMoved("Line A\n{comment: Chorus}\nLine B", block = 0, offset = 1))
        val crlf = "{title: S}\r\n\r\nLine A\r\n{comment: Chorus}\r\nLine B\r\n"
        val moved = ChordProSongBlocks.withBlockMoved(crlf, block = 1, offset = -1)
        assertEquals("{title: S}\r\n\r\n{comment: Chorus}\r\nLine B\r\n\r\nLine A\r\n", moved)
        assertEquals(listOf("Chorus", "Paragraph"), names(moved))
    }

    @Test
    fun `environments written with no blank line between stay so when moved`() {
        val tight = text("{start_of_verse}", "One", "{end_of_verse}", "{start_of_chorus}", "Two", "{end_of_chorus}")
        assertEquals(text("{start_of_chorus}", "Two", "{end_of_chorus}", "{start_of_verse}", "One", "{end_of_verse}"), ChordProSongBlocks.withBlockMoved(tight, block = 1, offset = -1))
    }

    @Test
    fun `a line written over several names its first and last written line`() {
        val line = ChordProSongBlocks.blocksOf(text("{start_of_verse}", "[G]One two \\", "  three four", "Five", "{end_of_verse}"))[0].lines
        assertEquals(listOf(1 to 2, 3 to 3), line.map { it.line to it.lastLine })
        assertEquals("One two three four", line[0].lyrics?.text)
    }

    @Test
    fun `a start line written over several lines is renamed whole`() {
        val continued = text("{start_of_verse: Verse \\", "  one}", "Words", "{end_of_verse}", "", "{chorus: Last \\", "  time}")
        val renamed = ChordProSongBlocks.withBlockRenamed(continued, block = 0, environment = "bridge", label = "Middle")
        assertEquals(text("{start_of_bridge: Middle}", "Words", "{end_of_bridge}", "", "{chorus: Last \\", "  time}"), renamed)
        assertEquals(listOf("Middle", "recall"), names(renamed))
        assertEquals("Last time", ChordProSongBlocks.blocksOf(renamed)[1].label)
        val recall = ChordProSongBlocks.withBlockRenamed(continued, block = 1, environment = "chorus", label = "Again")
        assertEquals(text("{start_of_verse: Verse \\", "  one}", "Words", "{end_of_verse}", "", "{chorus: Again}"), recall)
    }

    @Test
    fun `a block handed to another program is never renamed and says it is no lyric section`() {
        listOf("abc", "ly", "svg", "textblock").forEach { environment ->
            val delegated = text("{start_of_$environment}", "X:1", "{end_of_$environment}", "", "{start_of_verse}", "Words", "{end_of_verse}", "", "{chorus}")
            assertEquals(delegated, ChordProSongBlocks.withBlockRenamed(delegated, block = 0, environment = "chorus", label = null), environment)
            assertEquals(listOf(false, true, false), ChordProSongBlocks.blocksOf(delegated).map { it.isLyricSection }, environment)
        }
    }

    @Test
    fun `a section written for some players carries its selector and keeps it when renamed`() {
        val text = "{start_of_verse-guitar}\n[C]Words\n{end_of_verse}\n\n{start_of_chorus-ukulele!: Refrain}\nMore\n{end_of_chorus}\n\nLoose"
        assertEquals(listOf("guitar", "ukulele!", null), ChordProSongBlocks.blocksOf(text).map { it.selector })
        assertEquals("{start_of_chorus-guitar}", ChordProSongBlocks.withBlockRenamed(text, block = 0, environment = "chorus", label = null).lines()[0])
    }

    @Test
    fun `a note between two sections is the lead of the one after it which moves and is copied and removed with it`() {
        val text = "{title: Song}\n{comment: Capo 2}\n\n{start_of_verse}\nOne\n{end_of_verse}\n\n{comment: Softly}\n{image: src=\"a.png\"}\n\n" +
            "{start_of_chorus}\nTwo\n{end_of_chorus}\n\n{comment: Fade out}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        assertEquals(listOf(1, 7), blocks.map { it.leadLine })
        assertEquals("Capo 2", (blocks[0].contents.first() as SongBlockContent.Comment).text)
        assertEquals(listOf("Softly", "Fade out"), blocks[1].contents.filterIsInstance<SongBlockContent.Comment>().map { it.text })
        assertEquals(SongBlockContent.Kind.PICTURE, blocks[1].contents.filterIsInstance<SongBlockContent.Other>().single().kind)
        val moved = ChordProSongBlocks.withBlockMoved(text, 1, -1)
        assertTrue(moved.indexOf("{comment: Softly}") < moved.indexOf("{start_of_chorus}"), moved)
        assertTrue(moved.indexOf("{start_of_chorus}") < moved.indexOf("{start_of_verse}"), moved)
        assertTrue(moved.indexOf("{comment: Capo 2}") < moved.indexOf("{start_of_verse}"), moved)
        val removed = ChordProSongBlocks.withBlockRemoved(text, 1)
        assertTrue("Softly" !in removed && "a.png" !in removed, removed)
        val duplicated = ChordProSongBlocks.withBlockDuplicated(text, 1)
        assertEquals(2, duplicated.split("{comment: Softly}").size - 1, duplicated)
    }

    @Test
    fun `a backing style at the top of the body is no part’s lead and never moves with one`() {
        val text = "{title: Song}\n\n{x_campfire_start_of_style: label=\"Kick\"}\n{x_campfire_track: kick: x . x .}\n{x_campfire_end_of_style}\n\n" +
            "{start_of_verse}\nOne\n{end_of_verse}\n\n{start_of_chorus}\nTwo\n{end_of_chorus}\n"
        val blocks = ChordProSongBlocks.blocksOf(text)
        assertEquals(6, blocks[0].leadLine)
        assertTrue(blocks[0].contents.none { it.line < blocks[0].firstLine }, blocks[0].contents.toString())
        val moved = ChordProSongBlocks.withBlockMoved(text, 0, 1)
        assertTrue(moved.indexOf("{x_campfire_end_of_style}") < moved.indexOf("{start_of_chorus}"), moved)
    }

    @Test
    fun `a source comment line is among a block’s contents as other lines`() {
        val text = "{start_of_verse}\nOne\n# arranged by a friend\nTwo\n{end_of_verse}\n"
        val contents = ChordProSongBlocks.blocksOf(text).single().contents
        assertEquals(listOf(SongBlockContent.Other(SongBlockContent.Kind.OTHER, selector = null, line = 2, lastLine = 2)), contents.filterIsInstance<SongBlockContent.Other>())
    }

    @Test
    fun `a grid moved past a section and a paragraph stays a part apart from the paragraph`() {
        val text = text("{title: T}", "{start_of_grid}", "| C | G |", "{end_of_grid}", "{start_of_verse}", "[C]a", "{end_of_verse}", "[G]Line two")
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 0, offset = 2)
        assertEquals(listOf(1, 4, 6), ChordProSongBlocks.blocksOf(moved).map { it.firstLine }, moved)
        assertTrue(moved.indexOf("[G]Line two") < moved.indexOf("{start_of_grid}"), moved)
    }

    @Test
    fun `a section moved from between two paragraphs leaves them two parts`() {
        val text = text("{title: T}", "", "[C]Para one", "{start_of_verse}", "[C]a", "{end_of_verse}", "[G]Para two")
        val moved = ChordProSongBlocks.withBlockMoved(text, block = 1, offset = 1)
        assertEquals(text("{title: T}", "", "[C]Para one", "", "[G]Para two", "", "{start_of_verse}", "[C]a", "{end_of_verse}"), moved)
        assertEquals(3, ChordProSongBlocks.blocksOf(moved).size, moved)
    }

    @Test
    fun `a section removed from between two paragraphs leaves them two parts`() {
        val text = text("[C]Para one", "", "{start_of_verse}", "[C]a", "{end_of_verse}", "[G]Para two")
        assertEquals(text("[C]Para one", "", "[G]Para two"), ChordProSongBlocks.withBlockRemoved(text, block = 1))
    }

    @Test
    fun `a paragraph ending the song in a backslash keeps its words and its end line once renamed or moved`() {
        fun wordsOf(text: String) = ChordProSongBlocks.blocksOf(text).map { block -> block.lines.mapNotNull { it.lyrics?.text } }
        assertEquals("{start_of_verse}\nOne &#92;\n{end_of_verse}", ChordProSongBlocks.withBlockRenamed("One \\", block = 0, environment = "verse", label = null))
        assertEquals("{start_of_verse}\nOne \\\n\n{end_of_verse}\n", ChordProSongBlocks.withBlockRenamed("One \\\n\n", block = 0, environment = "verse", label = null))
        assertEquals(listOf(listOf("Two \\"), listOf("One")), wordsOf(ChordProSongBlocks.withBlockMoved("One\n\nTwo \\\n", block = 1, offset = -1)))
    }

    @Test
    fun `the first part removed leaves the note leading the next one apart from the header`() {
        listOf(listOf("Two"), listOf("{start_of_verse}", "Two", "{end_of_verse}")).forEach { next ->
            val lines = listOf("{title: S}", "", "One", "# My note", "") + next
            assertEquals(text(*(lines - "One").toTypedArray()), ChordProSongBlocks.withBlockRemoved(text(*lines.toTypedArray()), block = 0))
        }
    }

    @Test
    fun `a part moved past every other takes time growing with the song’s length`() {
        fun songOf(blocks: Int) = "{title: Song}\n" + (0 until blocks).joinToString("\n") { "\n{start_of_verse: V$it}\n[G]Words [C]here\n{end_of_verse}" }
        assertTakesTimeInProportion(wholeSize = 1_024, inputOf = { blocks -> songOf(blocks) to blocks - 1 }) { (song, offset) -> ChordProSongBlocks.withBlockMoved(song, block = 0, offset = offset) }
    }

    @Test
    fun `a tab left open is closed before what a move or a copy or a removal puts after it`() {
        val open = text("{start_of_tab}", "e|--1--|", "", "{start_of_verse}", "One", "{end_of_verse}", "", "Two")
        val ended = listOf("{start_of_tab}", "e|--1--|", "{end_of_tab}")
        assertEquals(listOf("{start_of_verse}", "One", "{end_of_verse}", "") + ended + listOf("", "Two"), ChordProSongBlocks.withBlockMoved(open, block = 0, offset = 1).trimEnd().lines())
        // Moved away from under it, the verse no longer ends the tab for the paragraph after it.
        assertEquals(ended + listOf("", "Two", "", "{start_of_verse}", "One", "{end_of_verse}"), ChordProSongBlocks.withBlockMoved(open, block = 1, offset = 1).trimEnd().lines())
        assertEquals(ended + listOf("", "Two"), ChordProSongBlocks.withBlockRemoved(open, block = 1).trimEnd().lines())
        val copied = text("One", "{start_of_grid}", "| Am |")
        assertEquals(listOf("One", "{start_of_grid}", "| Am |", "{end_of_grid}", "", "One", "{start_of_grid}", "| Am |", "{end_of_grid}"), ChordProSongBlocks.withBlockDuplicated(copied, block = 0).trimEnd().lines())
    }

    @Test
    fun `a verse whose last line ends the tab in it is still open and closed when it moves`() {
        val open = text("{start_of_verse}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "", "{start_of_chorus}", "Two", "{end_of_chorus}", "", "Three")
        val moved = ChordProSongBlocks.withBlockMoved(open, block = 0, offset = 1)
        assertEquals(listOf("{end_of_tab}", "{end_of_verse}", "", "Three"), moved.trimEnd().lines().takeLast(4))
        assertEquals(listOf("Chorus", "Verse", "Paragraph"), names(moved))
    }

    @Test
    fun `a verse left open whose last line ends the tab in it keeps that line when it is renamed`() {
        val open = text("{start_of_verse}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}")
        val renamed = ChordProSongBlocks.withBlockRenamed(open, block = 0, environment = "bridge", label = null)
        assertEquals(text("{start_of_bridge}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "{end_of_bridge}"), renamed)
    }

    @Test
    fun `a section ends where the parser ends it whichever end line that is`() {
        fun renamed(vararg lines: String) = ChordProSongBlocks.withBlockRenamed(text(*lines), block = 0, environment = "bridge", label = null)
        // No notation is open for the end line to end, so it ends the chorus.
        val stray = text("{start_of_chorus}", "One", "{end_of_abc}")
        assertEquals(text("{start_of_bridge}", "One", "{end_of_bridge}"), renamed("{start_of_chorus}", "One", "{end_of_abc}"))
        assertEquals(text("{start_of_bridge}", "One", "{start_of_tab}", "e|--1--|", "{end_of_bridge}"), renamed("{start_of_chorus}", "One", "{start_of_tab}", "e|--1--|", "{end_of_ly}"))
        val place = ChordProSongBlocks.blocksOf(stray).single().contents.last().lastLine + 1
        assertEquals(text("{start_of_chorus}", "One", "Two", "{end_of_abc}"), ChordProBlockLines.withLinesAdded(stray, block = 0, before = place, listOf("Two"), isChordPro = false)?.text)
        // Notation written in the chorus is ended by its own line, and a tab's end line never ends a section.
        val notation = arrayOf("One", "{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}")
        assertEquals(text("{start_of_bridge}", *notation, "{end_of_bridge}"), renamed("{start_of_chorus}", *notation))
        assertEquals(text("{start_of_bridge}", "One", "{end_of_tab}", "{end_of_bridge}"), renamed("{start_of_chorus}", "One", "{end_of_tab}"))
    }

    @Test
    fun `a chorus left open is closed before a tune or a tab that comes to stand after it`() {
        val tune = listOf("{start_of_abc}", "X:1", "K:C", "CDE|", "{end_of_abc}")
        val open = listOf("{start_of_chorus}", "One")
        val song = text(*(open + listOf("", "{start_of_verse}", "Two", "{end_of_verse}", "") + tune).toTypedArray())
        assertEquals(open + "{end_of_chorus}" + "" + tune, ChordProSongBlocks.withBlockRemoved(song, block = 1).trimEnd().lines())
        val tab = listOf("{start_of_tab}", "e|--1--|", "{end_of_tab}")
        assertEquals(open + "{end_of_chorus}" + "" + tab, ChordProBlockSections.withEnvironmentAdded(text(*open.toTypedArray()), after = 0, tab)?.text?.trimEnd()?.lines())
    }

    @Test
    fun `a part left open ends above the blank line over the tempo of the next one which goes with it`() {
        val open = listOf("{title: T}", "{tempo: 100}", "", "{start_of_bridge}", "[C]Bridge words")
        val song = text(*(open + listOf("", "{tempo: 80}", "{start_of_verse}", "[G]Verse words", "{end_of_verse}", "", "{chorus}")).toTypedArray())
        assertEquals(4, ChordProSongBlocks.blocksOf(song).first().lastLine)
        // The chorus after it plays on in the tempo it played in.
        assertEquals(open + listOf("{end_of_bridge}", "", "{tempo: 80}", "{chorus}"), ChordProSongBlocks.withBlockRemoved(song, block = 1).trimEnd().lines())
    }

    @Test
    fun `a part removed after one whose last line goes on in a blank line leaves that line to it`() {
        val verse = listOf("{start_of_verse}", "x", "{end_of_verse}", "")
        val open = listOf("{start_of_chorus}", "[Am]Goes on \\", "")
        assertEquals(open + listOf("{end_of_chorus}", "[Am]para"), ChordProSongBlocks.withBlockRemoved(text(*(open + verse + "[Am]para").toTypedArray()), block = 1).trimEnd().lines())
        // Nor do two paragraphs become one, the blank line between them being the first one's.
        val paragraph = listOf("One \\", "")
        assertEquals(paragraph + listOf("", "Two"), ChordProSongBlocks.withBlockRemoved(text(*(paragraph + verse + "Two").toTypedArray()), block = 1).trimEnd().lines())
    }

    @Test
    fun `the strokes drawn on a tune are its own after a part holding only an empty tab too`() {
        val stroke = "{x_campfire_mark: tool=\"pen\" color=\"red\" at=\"0\" path=\"0 0\"}"
        val tune = listOf(stroke, "{start_of_abc}", "X:1", "K:C", "CDEF|", "{end_of_abc}")
        val empty = listOf("{start_of_chorus}", "{start_of_tab}")
        val song = text(*(empty + tune).toTypedArray())
        assertEquals(listOf(0 to 1, 2 to 7), ChordProSongBlocks.blocksOf(song).map { it.leadLine to it.lastLine })
        val moved = ChordProSongBlocks.withBlockMoved(song, block = 0, offset = 1).lines().filter(String::isNotBlank)
        assertEquals(tune + empty, moved.filterNot { it.startsWith("{end_of_chorus") || it.startsWith("{end_of_tab") })
    }
}
