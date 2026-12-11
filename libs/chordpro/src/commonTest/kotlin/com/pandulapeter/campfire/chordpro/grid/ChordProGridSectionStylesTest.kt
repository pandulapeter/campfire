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

class ChordProGridSectionStylesTest {

    private fun text(vararg lines: String) = lines.joinToString("\n", postfix = "\n")

    private fun styles(text: String) = ChordProGridSections.sectionsOf(text).map { it.styleName }

    private fun labels(text: String) = ChordProGrids.gridsOf(ChordProParser.parse(text)).map { it.label }

    private fun style(name: String) = BackingStyle(
        name = name,
        tracks = listOf(BackingTrack(name = null, instrument = "kick", pattern = BackingPattern.Steps(listOf(listOf(BackingStep.Hit(isAccent = false)))))),
        beats = 4,
        unit = 4,
    )

    private val chart = text(
        "{x_campfire_style: Folk}",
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
    fun `a style is written as the line after the section’s start line - which is never rewritten`() {
        val verse = ChordProGridSections.withSectionStyle(chart, 0, "Funk")
        val chorus = ChordProGridSections.withSectionStyle(verse, 1, "Rock [live]")
        val bare = ChordProGridSections.withSectionStyle(chorus, 2, "folk")
        assertEquals(listOf("Funk", "Rock live", "folk"), styles(bare))
        assertEquals(listOf("Verse", "Chorus", null), labels(bare))
        assertEquals(
            listOf(
                "{x_campfire_style: Folk}",
                "{start_of_grid: Verse}", "{x_campfire_style: Funk}",
                "{start_of_grid: 2 Chorus}", "{x_campfire_style: Rock live}",
                "{start_of_grid}", "{x_campfire_style: folk}",
            ),
            bare.lines().filter { it.startsWith("{start_of_grid") || it.startsWith("{x_campfire_style") },
        )
        assertEquals(bare, ChordProGridSections.withSectionStyle(bare, 0, " Funk "), "Writing the same style again changed the text.")
    }

    @Test
    fun `a style taken off leaves every other attribute and a label renamed keeps the style`() {
        val text = text("{start_of_grid: label='Intro' shape=\"1+4\"}", "{x_campfire_style: Funk}", "| G | C | D |", "{end_of_grid}")
        val without = ChordProGridSections.withSectionStyle(text, 0, null)
        assertEquals("{start_of_grid: label='Intro' shape=\"1+4\"}", without.lines().first())
        assertEquals(without, ChordProGridSections.withSectionStyle(without, 0, null))
        val relabelled = ChordProGridSections.withLabel(text, 0, "Outro")
        assertEquals(listOf("Funk"), styles(relabelled))
        assertEquals(listOf("Outro"), ChordProGridSections.sectionsOf(relabelled).map { it.label })
        assertEquals(text, ChordProGridSections.withSectionStyle(text, 0, "Funk"))
    }

    @Test
    fun `a section’s style is its first line naming one - and a write leaves it that line alone`() {
        val text = text("{start_of_grid: Verse}", "{x_campfire_style}", "| G . . . |", "{x_campfire_style: Funk}", "| C . . . |", "{x_campfire_style: Soul}", "{end_of_grid}")
        assertEquals(listOf("Funk"), styles(text))
        assertEquals(
            text("{start_of_grid: Verse}", "| G . . . |", "{x_campfire_style: Disco}", "| C . . . |", "{end_of_grid}"),
            ChordProGridSections.withSectionStyle(text, 0, "Disco"),
        )
        assertEquals(text("{start_of_grid: Verse}", "| G . . . |", "| C . . . |", "{end_of_grid}"), ChordProGridSections.withSectionStyle(text, 0, null))
    }

    @Test
    fun `a style line is no bar - wherever in the grid it stands`() {
        listOf(
            text("{start_of_grid: Verse}", "{x_campfire_style: Funk}", "| G . . . | C . . . |", "{end_of_grid}"),
            text("{start_of_grid: Verse}", "| G . . . |", "{x_campfire_style: Funk}", "| C . . . |", "{end_of_grid}"),
            text("{start_of_grid: Verse}", "| G . . . |", "| C . . . |", "{x_campfire_style: Funk}", "{end_of_grid}"),
        ).forEach { text ->
            assertEquals(listOf("Funk"), styles(text), text)
            assertEquals(2, ChordProGridSections.sectionsOf(text).single().bars.size, text)
            assertNull(ChordProBacking.styleNameOf(ChordProParser.parse(text)), text)
        }
    }

    @Test
    fun `the start line’s attribute names no style`() {
        assertEquals(listOf(null), styles(text("{start_of_grid: label=\"Verse\" x_campfire_backing=\"Funk\"}", "| G . . . |", "{end_of_grid}")))
    }

    @Test
    fun `a section moved duplicated or removed carries its style and the others keep theirs`() {
        val text = ChordProGridSections.withSectionStyle(chart, 1, "Funk")
        val moved = ChordProGridSections.withSectionMoved(text, 1, -1)
        assertEquals(listOf("Funk", null, null), styles(moved))
        assertEquals(listOf("Chorus", "Verse", null), labels(moved))
        val duplicated = ChordProGridSections.withSectionDuplicated(text, 1)
        assertEquals(listOf(null, "Funk", "Funk", null), styles(duplicated))
        val removed = ChordProGridSections.withSectionRemoved(text, 0)
        assertEquals(listOf("Funk", null), styles(removed))
        assertEquals(listOf(null, "Funk", null), ChordProGridSections.stylesOf(text))
    }

    @Test
    fun `a style renamed renames the sections naming it and a style removed takes them off`() {
        val folk = ChordProBacking.withStyle(chart, style("Folk"))
        val funk = ChordProBacking.withStyle(folk, style("Funk"))
        val text = ChordProGridSections.withSectionStyle(ChordProGridSections.withSectionStyle(funk, 0, "Funk"), 2, "Folk")
        val renamed = ChordProBacking.withStyleRenamed(text, "Funk", "Disco")
        assertEquals(listOf("Disco", null, "Folk"), styles(renamed))
        assertEquals("Folk", ChordProBacking.styleNameOf(ChordProParser.parse(renamed)))
        assertEquals(text, ChordProBacking.withStyleRenamed(text, "Funk", "Folk"), "A rename onto a style the text has changed it.")
        val removed = ChordProBacking.withoutStyle(text, "Folk")
        assertEquals(listOf("Funk", null, null), styles(removed))
        assertNull(ChordProBacking.styleNameOf(ChordProParser.parse(removed)))
    }

    @Test
    fun `a style replaced is replaced for the song and every section playing it`() {
        val folk = ChordProBacking.withStyle(chart, style("Folk"))
        val text = ChordProGridSections.withSectionStyle(folk, 1, "Folk")
        val replaced = ChordProBacking.withStyleReplaced(text, "Folk", style("Waltz"))
        assertEquals(listOf(null, "Waltz", null), styles(replaced))
        assertEquals("Waltz", ChordProBacking.styleNameOf(ChordProParser.parse(replaced)))
        assertEquals(listOf("Waltz"), ChordProBacking.stylesIn(replaced).map { it.name })
        val referenced = ChordProBacking.withStyleReferenced(replaced, "Waltz", "waltz")
        assertEquals(listOf(null, "waltz", null), styles(referenced))
        assertEquals(emptyList(), ChordProBacking.stylesIn(referenced))
    }

    @Test
    fun `a grid inside a chorus is a section whose style is written and renamed`() {
        val text = text(
            "{start_of_chorus}",
            "Sing [G]along",
            "{start_of_grid: Solo}",
            "| G . . . | C . . . |",
            "{end_of_grid}",
            "{end_of_chorus}",
        )
        val styled = ChordProGridSections.withSectionStyle(text, 0, "Funk")
        assertEquals(listOf("{start_of_grid: Solo}", "{x_campfire_style: Funk}"), styled.lines().subList(2, 4))
        assertEquals(listOf("Funk"), styles(styled))
        assertEquals(listOf("Solo"), labels(styled))
        val renamed = ChordProBacking.withStyleRenamed(ChordProBacking.withStyle(styled, style("Funk")), "Funk", "Soul")
        assertEquals(listOf("Soul"), styles(renamed))
    }
}
