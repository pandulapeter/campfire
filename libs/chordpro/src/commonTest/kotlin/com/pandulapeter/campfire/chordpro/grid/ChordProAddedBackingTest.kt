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

import com.pandulapeter.campfire.testing.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class ChordProAddedBackingTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private val song = text(
        "{title: Song}",
        "",
        "{start_of_verse}",
        "[G]One [C]two",
        "{end_of_verse}",
        "",
        "{start_of_chorus}",
        "[D]Sing it [G]loud",
        "{end_of_chorus}",
        "",
        "{start_of_verse}",
        "[G]Three",
        "[C]four",
        "{end_of_verse}",
        "",
        "{chorus}",
    )

    private fun written(addition: BackingAddition) = assertIs<BackingAddition.Written>(addition)

    /** What each lyric section of [text] is played over, by name, null for nothing. */
    private fun sungOver(text: String) = ChordProSungSections.sectionsOf(text).map { it.sungOver?.name }

    @Test
    fun `a section is given a hidden grid of its chords before it and every section of its chords is played over it`() {
        val added = written(ChordProAddedBacking.withBackingAdded(song, section = 2, label = "Verse 2", beatsPerBar = 4))
        assertEquals(1, added.newGrids)
        assertEquals(2, added.parts)
        val grid = ChordProGridSections.sectionsOf(added.text).single()
        assertEquals("Verse 2", grid.label)
        assertTrue(grid.isHidden)
        assertEquals(listOf("Verse 2", null, "Verse 2", null), sungOver(added.text))
        val lines = added.text.lines()
        assertTrue(lines.indexOf("{end_of_grid}") < lines.indexOf("{start_of_verse}"), added.text)
        assertTrue("x_campfire_style" !in added.text, added.text)
    }

    @Test
    fun `a grid the section’s chords match is used as it is`() {
        val text = text("{start_of_grid: Riff}", "{x_campfire_hidden}", "| G | C |", "{end_of_grid}", "", "[G]One [C]two")
        val added = written(ChordProAddedBacking.withBackingAdded(text, section = 1, label = "Section 1", beatsPerBar = 4))
        assertEquals(0, added.newGrids)
        assertEquals(1, added.parts)
        assertEquals(listOf("Riff"), sungOver(added.text))
        assertEquals(1, ChordProGridSections.sectionsOf(added.text).size)
    }

    @Test
    fun `a section saying none keeps it unless it is the one asked for`() {
        val text = text(
            "{start_of_verse}", "{x_campfire_over: none}", "[G]One [C]two", "{end_of_verse}", "",
            "{start_of_verse}", "{x_campfire_over: none}", "[G]Three [C]four", "{end_of_verse}",
        )
        val added = written(ChordProAddedBacking.withBackingAdded(text, section = 1, label = "Verse 2", beatsPerBar = 4))
        assertEquals(1, added.parts)
        val sections = ChordProSungSections.sectionsOf(added.text)
        assertEquals(listOf(true, false), sections.map { it.isNone })
        assertEquals(listOf(null, "Verse 2"), sections.map { it.sungOver?.name })
    }

    @Test
    fun `a grid is named so that no other section is bound to it by its label`() {
        val text = text(
            "{start_of_chorus}", "[D]Sing [G]loud", "{end_of_chorus}", "",
            "{start_of_chorus}", "[A]Other [E]chords", "{end_of_chorus}",
        )
        val added = written(ChordProAddedBacking.withBackingAdded(text, section = 0, label = "Chorus", beatsPerBar = 4))
        assertEquals("Chorus 2", ChordProGridSections.sectionsOf(added.text).single().label)
        assertEquals(listOf("Chorus 2", null), sungOver(added.text))
    }

    @Test
    fun `a song has a section waiting while backing added everywhere would write one`() {
        assertTrue(ChordProAddedBacking.isAnySectionWaiting(song))
        val intro = text("{start_of_grid: label=\"Intro\"}", "| C | G |", "{end_of_grid}", "")
        assertTrue(ChordProAddedBacking.isAnySectionWaiting(intro + song))
        val backed = written(ChordProAddedBacking.withBackingAddedEverywhere(song, labelOf = { "Part $it" }, beatsPerBar = 4)).text
        assertFalse(ChordProAddedBacking.isAnySectionWaiting(backed))
        assertFalse(ChordProAddedBacking.isAnySectionWaiting(text("Only words")))
        assertFalse(ChordProAddedBacking.isAnySectionWaiting(intro))
    }

    @Test
    fun `nothing is written for a section played over a grid one with no chords or a recall`() {
        val sung = written(ChordProAddedBacking.withBackingAdded(song, section = 0, label = "Verse 1", beatsPerBar = 4)).text
        val verse = ChordProSungSections.sectionsOf(sung).first().section
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.ALREADY_BACKED), ChordProAddedBacking.withBackingAdded(sung, verse, "Verse 1", 4))
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.NO_CHORDS), ChordProAddedBacking.withBackingAdded(text("Only words"), 0, "Section 1", 4))
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.NOT_A_LYRIC_SECTION), ChordProAddedBacking.withBackingAdded(song, 9, "Verse 1", 4))
    }

    @Test
    fun `a section sung over a tune or a tab keeps it and is given no other backing`() {
        val text = text(
            "{start_of_abc}",
            "X:1",
            "T:Theme",
            "M:4/4",
            "K:G",
            "\"G\"G4|\"C\"c4|]",
            "{end_of_abc}",
            "",
            "{start_of_tab: Riff}",
            "  G       C",
            "e|-3-3-3-3-|-0-0-0-0-|",
            "{end_of_tab}",
            "",
            "{start_of_verse}",
            "{x_campfire_over: Theme}",
            "[G]One [C]two",
            "{end_of_verse}",
            "",
            "{start_of_verse}",
            "{x_campfire_over: Riff}",
            "[G]Three [C]four",
            "{end_of_verse}",
            "",
            "{start_of_verse}",
            "[G]Five [C]six",
            "{end_of_verse}",
        )
        val sections = ChordProSungSections.sectionsOf(text)
        assertEquals(listOf(true, true, false), sections.map { it.isBacked })
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.ALREADY_BACKED), ChordProAddedBacking.withBackingAdded(text, sections[0].section, "Verse 1", 4))
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(text, { "Verse ${it + 1}" }, beatsPerBar = 4))
        assertEquals(1, added.parts)
        assertEquals(listOf("Theme", "Riff", "Verse 3"), sungOver(added.text))
    }

    @Test
    fun `every section is given backing at once and a recall plays what its chorus plays`() {
        val labels = listOf("Verse 1", "Chorus", "Verse 2")
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(song, labels::get, beatsPerBar = 4))
        assertEquals(2, added.newGrids)
        assertEquals(3, added.parts)
        assertEquals(listOf("Verse 1", "Chorus"), ChordProGridSections.sectionsOf(added.text).map { it.label })
        assertEquals(listOf("Verse 1", "Chorus", "Verse 1", "Chorus"), sungOver(added.text))
        assertEquals(1, added.text.lines().count { it == "{chorus}" })
        assertEquals(
            BackingAddition.Refused(BackingAddition.Reason.NOTHING_TO_BACK),
            ChordProAddedBacking.withBackingAddedEverywhere(added.text, labels::get, beatsPerBar = 4),
        )
    }

    @Test
    fun `a section is played over similar bars it picks and no grid is written`() {
        val text = text(
            "{start_of_grid: Verse}",
            "| G . | C . | D . | G . |",
            "{x_campfire_hidden}",
            "{end_of_grid}",
            "",
            "{start_of_verse: label=\"Second\"}",
            "[G]One [C]two [D]three [Em]four",
            "{end_of_verse}",
        )
        val verse = ChordProSungSections.sectionsOf(text).single()
        val added = written(ChordProAddedBacking.withBarsOf(text, verse.section, verse.similarGrids.single().environment))
        assertEquals(0, added.newGrids)
        assertEquals(listOf("Verse"), sungOver(added.text))
        assertEquals(1, ChordProGridSections.sectionsOf(added.text).size)
    }

    @Test
    fun `similar bars are refused where the grid no longer comes close`() {
        val refused = ChordProAddedBacking.withBarsOf(song, section = 0, environment = 0)
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.NOT_OFFERED), refused)
    }

    @Test
    fun `a section is played over a matching grid it picks with no times written`() {
        val text = text(
            "{start_of_grid: Intro}",
            "| G | C |",
            "{end_of_grid}",
            "",
            "{start_of_grid: Solo}",
            "|: G | C | D | G :|",
            "{end_of_grid}",
            "",
            "{start_of_verse: Verse}",
            "[G]One [C]two [D]three [G]four",
            "{end_of_verse}",
        )
        val verse = ChordProSungSections.sectionsOf(text).single()
        val added = written(ChordProAddedBacking.withBarsOf(text, verse.section, environment = 1))
        assertEquals(0, added.newGrids)
        assertEquals(listOf("Solo"), sungOver(added.text))
        assertEquals(1, added.text.lines().count { it == "{x_campfire_over: Solo}" })
    }

    @Test
    fun `a later section is played over the grid written for an earlier one its chords repeat`() {
        val text = text("[G]One [C]two", "", "[G]Three [C]four [G]five [C]six", "", "[D]Seven [A]eight")
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part ${it + 1}" }, beatsPerBar = 4))
        assertEquals(2, added.newGrids)
        assertEquals(3, added.parts)
        assertEquals(listOf("Part 1", "Part 1", "Part 3"), sungOver(added.text))
    }

    @Test
    fun `a section playing a part of an earlier one’s grid has it folded and the sections after it go on`() {
        val text = text("[G]One [C]two [G]three [C]four", "", "[G]Five [C]six", "", "[D]Seven [A]eight")
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part ${it + 1}" }, beatsPerBar = 4))
        assertEquals(listOf("Part 1", "Part 1", "Part 3"), sungOver(added.text))
        assertEquals(listOf(2, 1, 1), ChordProSungSections.sectionsOf(added.text).map { it.times })
        assertTrue("|: G | C :|" in added.text, added.text)
    }

    @Test
    fun `sections asked at once for grids of one name are each given a name of their own no other answers to`() {
        val text = text(
            "{start_of_verse: Part}", "{x_campfire_over: Part 2}", "Only words", "{end_of_verse}", "",
            "[G]One [C]two", "", "[D]Three [A]four",
        )
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part" }, beatsPerBar = 4))
        assertEquals(listOf("Part 2", "Part", "Part 3"), sungOver(added.text))
        assertEquals(listOf("Part", "Part 3"), ChordProGridSections.sectionsOf(added.text).map { it.label })
    }

    @Test
    fun `backing is added to every section in time proportional to the song`() {
        val roots = "ABCDEFG"
        assertTakesTimeInProportion(
            wholeSize = 1024,
            inputOf = { sections ->
                (0 until sections).joinToString("\n\n") { section ->
                    // Every section has chords of its own, so that each is given a grid.
                    "{start_of_verse}\n" + List(4) { digit -> "[${roots[(section shr (2 * digit)) % 4]}]words [${roots[4 + digit % 3]}m]sung" }.joinToString("\n") + "\n{end_of_verse}"
                }
            },
        ) { text -> ChordProAddedBacking.withBackingAddedEverywhere(text, { "Verse ${it + 1}" }, beatsPerBar = 4) }
    }

    private val versesAndChorus = "{title: Song}\n\n{start_of_verse}\n[G]One [C]two\n{end_of_verse}\n\n{x_campfire_over: label=\"Gone\"}\n{x_campfire_style: folk}\n" +
        "[G]Three\n[C]four\n\n{start_of_chorus}\n[D]Five\n{end_of_chorus}"

    private fun backed(text: String, section: Int, label: String) = written(ChordProAddedBacking.withBackingAdded(text, section, label, beatsPerBar = 4)).text

    private fun backedEverywhere(text: String) = written(ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part ${it + 1}" }, beatsPerBar = 4)).text

    @Test
    fun `the sections sharing a section’s chords are those with no backing whatever their line breaks`() {
        fun given(text: String, section: Int): List<Int> {
            val before = ChordProSungSections.sectionsOf(text)
            val after = (ChordProAddedBacking.withBackingAdded(text, section, "Part", beatsPerBar = 4) as? BackingAddition.Written)?.text ?: text
            return before.zip(ChordProSungSections.sectionsOf(after)).filter { (was, now) -> !was.isBacked && now.isBacked }.map { (was, _) -> was.section }
        }
        assertEquals(listOf(0, 1), given(versesAndChorus, section = 0))
        assertEquals(listOf(2), given(versesAndChorus, section = 2))
        val sung = "{start_of_grid: A}\n| G | C |\n{end_of_grid}\n\n{x_campfire_over: A}\n[G]One [C]two\n\n[G]Three [C]four"
        assertEquals(listOf(2), given(sung, section = 2))
        assertEquals(emptyList(), given("No chords", section = 0))
    }

    @Test
    fun `a hidden grid is written before the first of its sections and each of them is sung over it`() {
        val written = backed(versesAndChorus, section = 0, label = "Verse")
        val grid = ChordProGridSections.sectionsOf(written).single()
        assertEquals("Verse", grid.label)
        assertTrue(grid.isHidden, written)
        val sections = ChordProSungSections.sectionsOf(written)
        assertEquals(listOf("Verse", "Verse", null), sections.map { it.sungOver?.name })
        assertEquals(listOf(null, "folk", null), sections.map { it.sungOver?.styleName })
        assertEquals(listOf(0, 0, null), sections.map { it.grid })
        assertEquals(listOf(1, 1, 1), sections.map { it.gridsBefore })
        val lines = written.lines()
        assertTrue(lines.indexOf("{end_of_grid}") < lines.indexOf("{start_of_verse}"), written)
        assertTrue(lines.indexOf("{title: Song}") < lines.indexOfFirst { it.startsWith("{start_of_grid") }, written)
    }

    @Test
    fun `a hidden grid goes before the directive heading a paragraph and its name is made unique`() {
        val written = backed("{start_of_grid: Verse}\n| D |\n{end_of_grid}\n\n{x_campfire_over: Nothing}\n[G]One [C]two", section = 1, label = "Verse")
        assertEquals(listOf("Verse", "Verse 2"), ChordProGridSections.sectionsOf(written).map { it.label })
        val lines = written.lines()
        assertTrue(lines.lastIndexOf("{end_of_grid}") < lines.indexOfFirst { it.startsWith("{x_campfire_over") }, written)
        assertEquals(listOf(1), ChordProSungSections.sectionsOf(written).map { it.grid })
    }

    @Test
    fun `several hidden grids are written at once each before its own sections`() {
        val written = written(ChordProAddedBacking.withBackingAddedEverywhere(versesAndChorus, listOf("Verse", "Verse", "Chorus")::get, beatsPerBar = 4)).text
        assertEquals(listOf("Verse", "Chorus"), ChordProGridSections.sectionsOf(written).map { it.label })
        assertEquals(listOf(0, 0, 1), ChordProSungSections.sectionsOf(written).map { it.grid })
    }

    @Test
    fun `a grid of no name is not written and the sections that have one are given theirs`() {
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.NO_FREE_NAME), ChordProAddedBacking.withBackingAdded(versesAndChorus, 0, " ", 4))
        assertEquals(BackingAddition.Refused(BackingAddition.Reason.NOTHING_TO_BACK), ChordProAddedBacking.withBackingAddedEverywhere(versesAndChorus, { "" }, 4))
        val added = written(ChordProAddedBacking.withBackingAddedEverywhere(versesAndChorus, listOf(" ", " ", "Chorus")::get, beatsPerBar = 4))
        assertEquals(1, added.parts)
        assertEquals(listOf(null, "Chorus"), listOf(0, 2).map { ChordProSungSections.sectionsOf(added.text)[it].sungOver?.name })
    }

    @Test
    fun `a grid is written in the names the song writes its chords in and read back as the section’s chords`() {
        mapOf(
            "German" to listOf("C", "H", "Em"),
            "German minor" to listOf("C", "H7", "e"),
            "Latin" to listOf("Do", "Si", "Mim"),
            "standard" to listOf("C", "B", "Bb"),
        ).forEach { (notation, names) ->
            // Nothing else in the second file says which notation its first verse is in.
            val text = text("{start_of_verse}", "[${names[0]}]One [${names[1]}]two", "[${names[2]}]three", "{end_of_verse}", "", "{start_of_chorus}", "[${names[2]}]Four [${names[0]}]five", "{end_of_chorus}")
            listOf(backed(text, section = 0, label = "Verse 1"), backedEverywhere(text)).forEach { written ->
                assertTrue("| ${names[0]} | ${names[1]} | ${names[2]} | ${names[2]} |" in written, "$notation: $written")
                val verse = ChordProSungSections.sectionsOf(written).first()
                assertTrue(verse.isMatched, "$notation: $written")
                assertEquals(ChordProSungSections.sectionsOf(text).first().lines, verse.lines, notation)
            }
        }
    }

    @Test
    fun `sections left open each play the bars of their own chords`() {
        val text = text("{title: Song}", "", "{start_of_verse}", "[C]One [G]two", "", "{start_of_verse}", "[D]Three [A]four", "", "{start_of_chorus}", "[E]Five [F]six")
        val everywhere = ChordProSungSections.sectionsOf(backedEverywhere(text))
        assertEquals(listOf("Part 1", "Part 2", "Part 3"), everywhere.map { it.sungOver?.name })
        assertEquals(listOf(true, true, true), everywhere.map { it.isMatched })
        assertEquals(ChordProSungSections.sectionsOf(text).map { it.lines }, everywhere.map { it.lines })
        val last = ChordProSungSections.sectionsOf(backed(text, section = 2, label = "Chorus"))
        assertEquals(listOf(false, false, true), last.map { it.isMatched })
    }

    @Test
    fun `a section holding several directives is left with the one it is played by`() {
        val text = text("{start_of_verse}", "{x_campfire_over: Gone}", "{x_campfire_over: Lost}", "{x_campfire_style: folk}", "[C]One [G]two", "{end_of_verse}", "", "[D]Three [A]four")
        val written = backedEverywhere(text)
        assertEquals(listOf("Part 1", "Part 2"), sungOver(written))
        assertEquals(2, written.lines().count { it.startsWith("{x_campfire_over") }, written)
        assertEquals(listOf("folk", null), ChordProSungSections.sectionsOf(written).map { it.sungOver?.styleName })
    }

    @Test
    fun `a section matching only a grid that cannot be folded is given bars of its own`() {
        val text = text(
            "{start_of_grid: Intro}", "| G | C | G | C |", "{end_of_grid}", "",
            "{start_of_chorus}", "{x_campfire_over: label=\"Intro\" times=\"16\"}", "[D]Sing", "{end_of_chorus}", "",
            "[G]One [C]two",
        )
        listOf(backed(text, section = 2, label = "Part"), backedEverywhere(text)).forEach { written ->
            assertTrue("| G | C | G | C |" in written, written)
            val sections = ChordProSungSections.sectionsOf(written)
            assertEquals(listOf(16, 1), sections.map { it.times })
            assertTrue(sections.last().isMatched, written)
        }
    }

    @Test
    fun `one section asked for is written as all of them are where only it waits`() {
        val text = text("{start_of_grid: Riff}", "| G | C | G | C |", "{end_of_grid}", "", "{start_of_verse: First}", "[G]One [C]two", "{end_of_verse}", "", "Only words", "", "{chorus}")
        val one = ChordProAddedBacking.withBackingAdded(text, section = 1, label = "Part 1", beatsPerBar = 4)
        assertEquals(written(one), ChordProAddedBacking.withBackingAddedEverywhere(text, { "Part ${it + 1}" }, beatsPerBar = 4))
    }

    @Test
    fun `a section saying none keeps it when every section is given backing and plays a later one’s bars only when asked for`() {
        val text = text("{start_of_verse}", "{x_campfire_over: none}", "[G]One [C]two", "{end_of_verse}", "", "{start_of_verse}", "[G]Three [C]four", "{end_of_verse}")
        val everywhere = backedEverywhere(text)
        assertEquals(listOf(null, "Part 2"), sungOver(everywhere))
        assertEquals(listOf(true, false), ChordProSungSections.sectionsOf(everywhere).map { it.isNone })
        val verse = ChordProSungSections.sectionsOf(everywhere).first().section
        assertEquals(listOf("Part 2", "Part 2"), sungOver(backed(everywhere, verse, label = "Verse")))
        assertEquals(listOf("Verse", "Verse"), sungOver(backed(text, section = 0, label = "Verse")))
    }

    @Test
    fun `a new grid takes no name a tab a section plays or a hidden grid bound by its label answers to`() {
        val tab = text(
            "{start_of_tab: Part 3}", "  G       C", "e|-3-3-3-3-|-0-0-0-0-|", "{end_of_tab}", "",
            "{start_of_verse}", "{x_campfire_over: Part 3}", "[G]One [C]two", "{end_of_verse}", "",
            "[A]Three [E]four", "", "[D]Five [A]six",
        )
        val written = backedEverywhere(tab)
        assertEquals(listOf("Part 3", "Part 2", "Part 3 2"), sungOver(written))
        assertTrue(ChordProSungSections.sectionsOf(written).all { it.isMatched }, written)
        val bound = text(
            "[A]Three [E]four", "", "{start_of_grid: Pre-Chorus}", "{x_campfire_hidden}", "| G | C |", "{end_of_grid}", "",
            "{start_of_verse: Prechorus}", "[G]One [C]two", "{end_of_verse}",
        )
        val sections = ChordProSungSections.sectionsOf(backed(bound, section = 0, label = "Prechorus"))
        assertEquals(listOf(true, true), sections.map { it.isMatched })
    }

    private val riff = text(
        "{start_of_grid: Riff}", "| G | C |", "{end_of_grid}", "",
        "{start_of_verse}", "{x_campfire_over: Riff times=\"2\"}", "{x_campfire_style: Pad}", "[G]One [C]two", "{end_of_verse}", "",
        "{start_of_verse}", "{x_campfire_over: Riff}", "[G]Three [C]four", "{end_of_verse}",
    )

    @Test
    fun `new bars give a section played over another grid a hidden grid of its own chords and leave the rest as they were`() {
        val added = written(ChordProAddedBacking.withNewBars(riff, section = 1, label = "Verse 1", beatsPerBar = 4))
        assertEquals(1, added.newGrids)
        assertEquals(1, added.parts)
        assertEquals(listOf(false to "Riff", true to "Verse 1"), ChordProGridSections.sectionsOf(added.text).map { it.isHidden to it.label }.sortedBy { it.first })
        assertEquals(listOf("Verse 1", "Riff"), sungOver(added.text))
        val lines = added.text.lines()
        val grid = lines.indexOf("{start_of_grid: label=\"Verse 1\"}").takeIf { it >= 0 } ?: lines.indexOfFirst { "Verse 1" in it && "grid" in it }
        assertTrue(grid in lines.indexOf("{end_of_grid}") until lines.indexOf("{start_of_verse}"), added.text)
        assertTrue("| G | C |" in lines.subList(grid, lines.indexOf("{start_of_verse}")), added.text)
    }

    @Test
    fun `new bars keep the style a section names and drop the passes of the grid it played`() {
        val added = written(ChordProAddedBacking.withNewBars(riff, section = 1, label = "Verse 1", beatsPerBar = 4))
        val verse = ChordProSungSections.sectionsOf(added.text).first()
        assertEquals("Pad", verse.sungOver?.styleName)
        assertEquals(null, verse.sungOver?.times)
    }

    @Test
    fun `new bars are numbered apart from a grid of their name and each press makes its own`() {
        val first = written(ChordProAddedBacking.withNewBars(riff, section = 1, label = "Riff", beatsPerBar = 4)).text
        assertEquals("Riff 2", sungOver(first).first())
        // The grid written before the first verse is a section of its own, so the second verse now stands one further on.
        val second = written(ChordProAddedBacking.withNewBars(first, section = 3, label = "Riff", beatsPerBar = 4)).text
        assertEquals(listOf("Riff 2", "Riff 3"), sungOver(second))
        assertEquals(3, ChordProGridSections.sectionsOf(second).size)
    }

    @Test
    fun `new bars are refused to a section without chords`() {
        val plain = text("{start_of_verse}", "Only words", "{end_of_verse}")
        assertEquals(BackingAddition.Reason.NO_CHORDS, assertIs<BackingAddition.Refused>(ChordProAddedBacking.withNewBars(plain, section = 0, label = "Verse", beatsPerBar = 4)).reason)
    }
}
