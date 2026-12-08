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
import com.pandulapeter.campfire.chordpro.backing.BackingPattern
import com.pandulapeter.campfire.chordpro.backing.BackingStep
import com.pandulapeter.campfire.chordpro.backing.BackingStyle
import com.pandulapeter.campfire.chordpro.backing.BackingTrack
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProGridSectionGroovesTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun grooves(text: String) = ChordProGridSections.sectionsOf(text).map { it.groove }

    private fun labels(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { it.label }

    private fun style(name: String) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))),
        beats = 4,
        unit = 4,
    )

    private val chart = text(
        "{x_campfire_backing: Folk}",
        "{start_of_grid: Verse}",
        "| G . . . |",
        "{end_of_grid}",
        "",
        "{start_of_grid: 2 Chorus}",
        "| C . . . |",
        "{end_of_grid}",
        "",
        "{start_of_grid}",
        "| D . . . |",
        "{end_of_grid}",
    )

    @Test
    fun `a groove is written on the section’s start line and read back with its label and shape kept`() {
        val verse = ChordProGridSections.withGroove(chart, 0, "Funk")
        val chorus = ChordProGridSections.withGroove(verse, 1, "Rock [live]")
        val bare = ChordProGridSections.withGroove(chorus, 2, "folk")
        assertEquals(listOf("Funk", "Rock live", "folk"), grooves(bare))
        assertEquals(listOf("Verse", "Chorus", null), labels(bare))
        assertEquals(
            listOf(
                "{start_of_grid: label=\"Verse\" x_campfire_backing=\"Funk\"}",
                "{start_of_grid: shape=\"2\" label=\"Chorus\" x_campfire_backing=\"Rock live\"}",
                "{start_of_grid: x_campfire_backing=\"folk\"}",
            ),
            bare.lines().filter { it.startsWith("{start_of_grid") },
        )
        assertEquals(bare, ChordProGridSections.withGroove(bare, 0, " Funk "), "Writing the same groove again changed the text.")
    }

    @Test
    fun `a groove taken off leaves every other attribute and a label renamed keeps the groove`() {
        val text = text("{start_of_grid: label='Intro' x_campfire_backing=\"Funk\" shape=\"1+4\"}", "| G | C | D |", "{end_of_grid}")
        val without = ChordProGridSections.withGroove(text, 0, null)
        assertEquals("{start_of_grid: label='Intro' shape=\"1+4\"}", without.lines().first())
        assertEquals(without, ChordProGridSections.withGroove(without, 0, null))
        val relabelled = ChordProGridSections.withLabel(text, 0, "Outro")
        assertEquals(listOf("Funk"), grooves(relabelled))
        assertEquals(listOf("Outro"), ChordProGridSections.sectionsOf(relabelled).map { it.label })
        assertEquals(text, ChordProGridSections.withGroove(text, 0, "Funk"))
    }

    @Test
    fun `a section moved duplicated or removed carries its groove and the others keep theirs`() {
        val text = ChordProGridSections.withGroove(chart, 1, "Funk")
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1)
        assertEquals(listOf("Funk", null, null), grooves(moved))
        assertEquals(listOf("Chorus", "Verse", null), labels(moved))
        val duplicated = ChordProGridSections.withSectionDuplicated(text, 1)
        assertEquals(listOf(null, "Funk", "Funk", null), grooves(duplicated))
        val removed = ChordProGridSections.withSectionRemoved(text, 0)
        assertEquals(listOf("Funk", null), grooves(removed))
        assertEquals(listOf(null, "Funk", null), ChordProGridSections.groovesOf(text))
    }

    @Test
    fun `a style renamed renames the sections naming it and a style removed takes them off`() {
        val folk = ChordProBacking.withStyle(chart, style("Folk"))
        val funk = ChordProBacking.withStyle(folk, style("Funk"))
        val text = ChordProGridSections.withGroove(ChordProGridSections.withGroove(funk, 0, "Funk"), 2, "Folk")
        val renamed = ChordProBacking.withStyleRenamed(text, "Funk", "Disco")
        assertEquals(listOf("Disco", null, "Folk"), grooves(renamed))
        assertEquals("Folk", ChordProBacking.styleNameOf(ChordProParser.parse(renamed).metadata))
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "Funk", "Folk"), "A rename onto a style the text has changed it.")
        val removed = ChordProBacking.withoutStyle(text, "Folk")
        assertEquals(listOf("Funk", null, null), grooves(removed))
        assertNull(ChordProBacking.styleNameOf(ChordProParser.parse(removed).metadata))
    }

    @Test
    fun `a style replaced is replaced for the song and every section playing it`() {
        val folk = ChordProBacking.withStyle(chart, style("Folk"))
        val text = ChordProGridSections.withGroove(folk, 1, "Folk")
        val replaced = ChordProBacking.withStyleReplaced(text, "Folk", style("Waltz"))
        assertEquals(listOf(null, "Waltz", null), grooves(replaced))
        assertEquals("Waltz", ChordProBacking.styleNameOf(ChordProParser.parse(replaced).metadata))
        assertEquals(listOf("Waltz"), ChordProBacking.stylesIn(replaced).map { it.name })
        val referenced = ChordProBacking.withStyleReferenced(replaced, "Waltz", "waltz")
        assertEquals(listOf(null, "waltz", null), grooves(referenced))
        assertEquals(emptyList(), ChordProBacking.stylesIn(referenced))
    }

    @Test
    fun `a grid inside a chorus is a section whose groove is written and renamed`() {
        val text = text(
            "{start_of_chorus}",
            "Sing [G]along",
            "{start_of_grid: Solo}",
            "| G . . . | C . . . |",
            "{end_of_grid}",
            "{end_of_chorus}",
        )
        val grooved = ChordProGridSections.withGroove(text, 0, "Funk")
        assertEquals("{start_of_grid: label=\"Solo\" x_campfire_backing=\"Funk\"}", grooved.lines()[2])
        assertEquals(listOf("Funk"), grooves(grooved))
        assertEquals(listOf("Solo"), labels(grooved))
        val renamed = ChordProBacking.withStyleRenamed(ChordProBacking.withStyle(grooved, style("Funk")), "Funk", "Soul")
        assertEquals(listOf("Soul"), grooves(renamed))
    }
}
