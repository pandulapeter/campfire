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

import com.pandulapeter.campfire.chordpro.assertTakesTimeInProportion
import kotlin.test.Test
import kotlin.test.assertEquals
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
}
