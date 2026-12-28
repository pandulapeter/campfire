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
import com.pandulapeter.campfire.chordpro.ChordProTempo
import com.pandulapeter.campfire.chordpro.syntax.ChordProHeaderLayout
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProBlockSectionsTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}",
        "{tempo: 100}",
        "",
        "{start_of_verse}",
        "[G]One",
        "{end_of_verse}",
        "",
        "{tempo: 80}",
        "{start_of_chorus}",
        "[C]Two",
        "{end_of_chorus}",
    )

    /** The tempo each block of [text] starts in, as the song is read line by line. */
    private fun tempos(text: String): List<Int?> {
        val lines = text.lines()
        var tempo = ChordProParser.parse(text).metadata.tempo
        var read = ChordProHeaderLayout.bodyStartIndex(lines)
        return ChordProSongBlocks.blocksOf(text).map { block ->
            while (read < block.firstLine) {
                if (ChordProSectionTimings.kindOf(lines[read]) == ChordProSectionTimings.Field.TEMPO) ChordProSectionTimings.valueOf(lines[read])?.let { tempo = it }
                read++
            }
            ChordProTempo.parse(tempo)
        }
    }

    private fun withTwoChoruses(second: List<String>, start: String = "{start_of_chorus}") = text(
        "{start_of_chorus}", "[C]Two", "{comment: Softly}", "Three", "{end_of_chorus}", "", "{start_of_verse}", "One", "{end_of_verse}", "",
        "{tempo: 80}", start, *second.toTypedArray(), "{end_of_chorus}", "", "{start_of_verse}", "Four", "{end_of_verse}",
    )

    @Test
    fun `a chorus written again word for word becomes a recall which sings the same`() {
        val written = withTwoChoruses(listOf("", "[C]Two", "{comment: Softly}", "Three "), start = "{start_of_chorus: Last one}")
        val repeated = ChordProBlockSections.withChorusRepeated(written, block = 2)!!
        assertEquals(
            text(
                "{start_of_chorus}", "[C]Two", "{comment: Softly}", "Three", "{end_of_chorus}", "", "{start_of_verse}", "One", "{end_of_verse}", "",
                "{tempo: 80}", "{chorus: Last one}", "", "{start_of_verse}", "Four", "{end_of_verse}",
            ),
            repeated.text,
        )
        assertEquals(listOf(2), repeated.blocks)
        assertEquals(tempos(written), tempos(repeated.text))
    }

    @Test
    fun `a chorus of other words or chords or notes is never made a recall`() {
        listOf(
            listOf("[C]Two", "{comment: Softly}", "Four"),
            listOf("[D]Two", "{comment: Softly}", "Three"),
            listOf("[C]Two", "Three"),
            listOf("[C]Two", "{comment: Softly}", "Three", "More"),
        ).forEach { second -> assertNull(ChordProBlockSections.withChorusRepeated(withTwoChoruses(second), block = 2), second.toString()) }
    }

    @Test
    fun `neither the first chorus nor a verse nor a chorus compared past another one is made a recall`() {
        val written = withTwoChoruses(listOf("[C]Two", "{comment: Softly}", "Three"))
        listOf(0, 1, 3, 4).forEach { assertNull(ChordProBlockSections.withChorusRepeated(written, block = it)) }
        val other = text("{soc}", "Two", "{eoc}", "", "{soc}", "Three", "{eoc}", "", "{soc}", "Two", "{eoc}")
        assertNull(ChordProBlockSections.withChorusRepeated(other, block = 2))
    }

    @Test
    fun `a chorus playing other bars than the same words before it is never made a recall`() {
        val grids = listOf("{start_of_grid: A}", "| C |", "{end_of_grid}", "", "{start_of_grid: B}", "| F |", "{end_of_grid}", "").toTypedArray()
        val over = { second: String -> text(*grids, "{soc}", "{x_campfire_over: A}", "[C]Two", "{eoc}", "", "{soc}", "{x_campfire_over: $second}", "[C]Two", "{eoc}") }
        assertNull(ChordProBlockSections.withChorusRepeated(over("B"), block = 3))
        assertEquals("{chorus}", ChordProBlockSections.withChorusRepeated(over("A"), block = 3)!!.text.trim().lines().last())
    }

    @Test
    fun `a chorus written for some players alone is never made a recall which the others would read empty`() {
        listOf("guitar", "guitar!").forEach { selector ->
            val chorus = listOf("{start_of_chorus-$selector}", "[C]Two", "{end_of_chorus}").toTypedArray()
            assertNull(ChordProBlockSections.withChorusRepeated(text("{soc}", "One", "{eoc}", "", *chorus, "", *chorus), block = 2), selector)
        }
    }

    @Test
    fun `a chorus changing the tempo inside it is never made a recall which would leave the change out`() {
        val chorus = listOf("{soc}", "Two", "{tempo: 60}", "Three", "{eoc}").toTypedArray()
        assertNull(ChordProBlockSections.withChorusRepeated(text(*chorus, "", *chorus), block = 1))
    }

    @Test
    fun `a section inserted after a block lands before the next one’s tempo and leaves every tempo as it was`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = 0, environment = "bridge", label = "Middle")!!
        assertEquals(
            text("{title: Song}", "{tempo: 100}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{start_of_bridge: Middle}", "{end_of_bridge}", "", "{tempo: 80}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"),
            inserted.text,
        )
        assertEquals(listOf(1), inserted.blocks)
        assertEquals("Middle", ChordProSongBlocks.blocksOf(inserted.text)[1].label)
        assertEquals(listOf(100, 100, 80), tempos(inserted.text))
    }

    @Test
    fun `a section inserted after the last block ends the song`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = 1, environment = "Outro", label = null)!!
        assertEquals(song + text("", "{start_of_outro}", "{end_of_outro}"), inserted.text)
        assertEquals(listOf(2), inserted.blocks)
        assertEquals(song.trimEnd() + "\n\n{start_of_outro}\n{end_of_outro}", ChordProBlockSections.withSectionInserted(song.trimEnd(), after = 1, environment = "outro", label = null)?.text)
    }

    @Test
    fun `an environment added after the last block ends the song after what follows it as written`() {
        val ending = song + text("", "{comment: Fade out}")
        val tab = listOf("{start_of_tab}", "e|---|", "{end_of_tab}")
        val added = ChordProBlockSections.withEnvironmentAdded(ending, after = 1, lines = tab)!!
        assertEquals(ending + text("", *tab.toTypedArray()), added.text)
        assertEquals(listOf(2), added.blocks)
        assertEquals(SongBlockContent.Kind.TAB, ChordProSongBlocks.blocksOf(added.text)[2].contents.filterIsInstance<SongBlockContent.Other>().single().kind)
    }

    @Test
    fun `a section inserted first opens the song’s body`() {
        val inserted = ChordProBlockSections.withSectionInserted(song, after = null, environment = "intro", label = null)!!
        assertEquals(text("{title: Song}", "{tempo: 100}", "", "{start_of_intro}", "{end_of_intro}", "", "{start_of_verse}", "[G]One", "{end_of_verse}", "", "{tempo: 80}", "{start_of_chorus}", "[C]Two", "{end_of_chorus}"), inserted.text)
        assertEquals(listOf(0), inserted.blocks)
        val tight = "{title: Song}\r\n[G]Paragraph line\r\n"
        assertEquals("{title: Song}\r\n\r\n{start_of_verse}\r\n{end_of_verse}\r\n\r\n[G]Paragraph line\r\n", ChordProBlockSections.withSectionInserted(tight, after = null, environment = "verse", label = null)?.text)
    }

    @Test
    fun `a section inserted after a paragraph is kept apart from what follows it`() {
        val paragraphs = text("Line A", "{comment: Chorus}", "Line B")
        assertEquals(text("Line A", "", "{start_of_verse}", "{end_of_verse}", "", "{comment: Chorus}", "Line B"), ChordProBlockSections.withSectionInserted(paragraphs, after = 0, environment = "verse", label = null)?.text)
    }

    @Test
    fun `a section inserted into a song with none follows its header`() {
        assertEquals("{start_of_verse}\n{end_of_verse}", ChordProBlockSections.withSectionInserted("", after = null, environment = "verse", label = null)?.text)
        assertEquals("{title: Song}\n\n{start_of_verse}\n{end_of_verse}\n", ChordProBlockSections.withSectionInserted("{title: Song}\n\n", after = null, environment = "verse", label = null)?.text)
        assertEquals(1, ChordProSongBlocks.blocksOf(ChordProBlockSections.withSectionInserted("{title: Song}\n", after = null, environment = "verse", label = null)!!.text).size)
    }

    @Test
    fun `an insertion naming no block or no environment does nothing`() {
        assertNull(ChordProBlockSections.withSectionInserted(song, after = 2, environment = "verse", label = null))
        assertNull(ChordProBlockSections.withSectionInserted(song, after = 0, environment = " {} ", label = null))
    }

    private val stanzas = text("{title: Song}", "{tempo: 90}", "", "{start_of_verse: First}", "One", "Two", "", "Three", "{end_of_verse}", "", "{chorus}")

    @Test
    fun `an environment split at a line ends before it and the new section takes its end line`() {
        val edit = ChordProBlockSections.withBlockSplit(stanzas, block = 0, line = 1, environment = "chorus", label = null)!!
        assertEquals(text("{title: Song}", "{tempo: 90}", "", "{start_of_verse: First}", "One", "{end_of_verse}", "", "{start_of_chorus}", "Two", "", "Three", "{end_of_chorus}", "", "{chorus}"), edit.text)
        assertEquals(listOf(1), edit.blocks)
        assertEquals(listOf("First", null, "recall"), ChordProSongBlocks.blocksOf(edit.text).map { if (it.recall != null) "recall" else it.label })
    }

    @Test
    fun `a split at a stanza gap keeps the gap between the parts and never doubles it`() {
        val expected = text("{title: Song}", "{tempo: 90}", "", "{start_of_verse: First}", "One", "Two", "{end_of_verse}", "", "{start_of_bridge}", "Three", "{end_of_bridge}", "", "{chorus}")
        assertEquals(expected, ChordProBlockSections.withBlockSplit(stanzas, block = 0, line = 3, environment = "bridge", label = null)?.text)
        assertEquals(expected, ChordProBlockSections.withBlockSplit(stanzas, block = 0, line = 2, environment = "bridge", label = null)?.text)
    }

    @Test
    fun `a paragraph split is cut by the new section’s start line and stays a paragraph`() {
        val paragraph = "{title: Song}\r\n\r\n[G]One\r\n[C]Two \\\r\n  more\r\nThree"
        val edit = ChordProBlockSections.withBlockSplit(paragraph, block = 0, line = 1, environment = "chorus", label = "Hook")!!
        assertEquals("{title: Song}\r\n\r\n[G]One\r\n\r\n{start_of_chorus: Hook}\r\n[C]Two \\\r\n  more\r\nThree\r\n{end_of_chorus}", edit.text)
        val blocks = ChordProSongBlocks.blocksOf(edit.text)
        assertEquals(listOf(null, "chorus"), blocks.map { it.environment })
        assertEquals(listOf(listOf("One"), listOf("Two more", "Three")), blocks.map { block -> block.lines.mapNotNull { it.lyrics?.text } })
    }

    @Test
    fun `a heading section split keeps its heading for the first part`() {
        val heading = text("{comment: Chorus}", "Sing", "Again")
        assertEquals(text("{comment: Chorus}", "Sing", "", "{start_of_verse}", "Again", "{end_of_verse}"), ChordProBlockSections.withBlockSplit(heading, block = 0, line = 1, environment = "verse", label = null)?.text)
    }

    @Test
    fun `a split at the first line or naming no line or a recall does nothing`() {
        assertNull(ChordProBlockSections.withBlockSplit(stanzas, block = 0, line = 0, environment = "chorus", label = null))
        assertNull(ChordProBlockSections.withBlockSplit(stanzas, block = 0, line = 4, environment = "chorus", label = null))
        assertNull(ChordProBlockSections.withBlockSplit(stanzas, block = 1, line = 1, environment = "chorus", label = null))
    }

    private fun merged(text: String, block: Int) = ChordProBlockSections.withBlockMerged(text, block)?.text

    @Test
    fun `a block merged into the one above follows on from its last line and the tempo between stays put`() {
        val two = text("{title: Song}", "{tempo: 90}", "", "{start_of_verse}", "One", "", "{end_of_verse}", "", "{tempo: 120}", "{start_of_chorus: Hook}", "", "Two", "", "Three", "{end_of_chorus}", "", "{chorus}")
        val edit = ChordProBlockSections.withBlockMerged(two, block = 1)!!
        assertEquals(text("{title: Song}", "{tempo: 90}", "", "{start_of_verse}", "One", "{tempo: 120}", "Two", "", "Three", "{end_of_verse}", "", "{chorus}"), edit.text)
        assertEquals(listOf(0), edit.blocks)
        assertEquals(listOf(90, 120), tempos(two).take(2))
        assertEquals(listOf(90, 120), tempos(edit.text))
    }

    @Test
    fun `a paragraph and an environment merge either way`() {
        assertEquals(text("[G]One", "[C]Two", "Three"), merged(text("[G]One", "", "{start_of_chorus}", "[C]Two", "Three", "{end_of_chorus}"), block = 1))
        assertEquals(text("{start_of_verse}", "One", "Two", "{end_of_verse}"), merged(text("{start_of_verse}", "One", "{end_of_verse}", "", "Two"), block = 1))
        assertEquals("{comment: Verse}\r\nOne\r\nTwo", merged("{comment: Verse}\r\nOne\r\n\r\n{comment: Chorus}\r\nTwo", block = 1))
    }

    @Test
    fun `an empty section merges into the one above and the one above can be empty`() {
        assertEquals(text("{start_of_verse}", "One", "{end_of_verse}"), merged(text("{start_of_verse}", "One", "{end_of_verse}", "", "{start_of_chorus}", "", "{end_of_chorus}"), block = 1))
        assertEquals(text("{start_of_verse}", "Two", "{end_of_verse}"), merged(text("{start_of_verse}", "{end_of_verse}", "{start_of_chorus}", "Two", "{end_of_chorus}"), block = 1))
    }

    @Test
    fun `no merge with a recall a grid notation a paragraph gaining a gap or anything standing between`() {
        assertNull(merged(stanzas, block = 1))
        assertNull(merged(stanzas, block = 0))
        assertNull(merged(text("{start_of_grid}", "| G |", "{end_of_grid}", "", "{start_of_verse}", "One", "{end_of_verse}"), block = 1))
        assertNull(merged(text("{start_of_abc}", "X:1", "{end_of_abc}", "", "{start_of_verse}", "One", "{end_of_verse}"), block = 1))
        assertNull(merged(text("One", "", "{start_of_verse}", "Two", "", "Three", "{end_of_verse}"), block = 1))
        assertNull(merged(text("{start_of_verse}", "One", "{end_of_verse}", "{image: a.png}", "{start_of_verse}", "Two", "{end_of_verse}"), block = 1))
    }

    @Test
    fun `a tab the part above leaves open is closed before the words merged into it`() {
        val merged = merged(text("One", "{start_of_tab}", "e|--1--|", "", "{start_of_verse}", "Two", "{end_of_verse}"), block = 1)
        assertEquals(text("One", "{start_of_tab}", "e|--1--|", "{end_of_tab}", "Two"), merged)
    }

    @Test
    fun `a chorus left open after its tab still repeats the same one written with its end line`() {
        val chorus = listOf("{start_of_chorus}", "One", "{start_of_tab}", "e|--1--|", "{end_of_tab}")
        val choruses = chorus + listOf("{end_of_chorus}", "") + chorus
        val repeated = ChordProBlockSections.withChorusRepeated(text(*choruses.toTypedArray()), block = 1)
        assertEquals(text(*(chorus + listOf("{end_of_chorus}", "", "{chorus}")).toTypedArray()), repeated?.text)
    }
}
