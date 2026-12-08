/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.edit

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SectionType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChordProSectionStartsTest {

    @Test
    fun `a section with no name opens with its kind alone`() {
        assertEquals("{start_of_verse}", ChordProSectionStarts.startOf("verse", null))
        assertEquals("{start_of_verse}", ChordProSectionStarts.startOf("verse", "  "))
    }

    @Test
    fun `a named section is read back with its kind and its name`() {
        listOf("Verse 2, quiet", "Kate’s \"loud\" verse", "Its 'soft' end").forEach { name ->
            val section = sectionOf(ChordProSectionStarts.startOf("verse", name), "verse")

            assertEquals(SectionType.Verse, section.type)
            assertEquals(name, section.label)
        }
    }

    @Test
    fun `a name keeps to one line and holds no braces`() {
        val section = sectionOf(ChordProSectionStarts.startOf("pre-chorus", "Quiet {soft}\nend"), "pre-chorus")

        assertEquals("Quiet soft end", section.label)
    }

    @Test
    fun `an unnamed section is read back without a label`() {
        assertNull(sectionOf(ChordProSectionStarts.startOf("chorus", null), "chorus").label)
    }

    private fun sectionOf(start: String, environment: String) =
        ChordProParser.parse("$start\n[Am]La\n{end_of_$environment}").blocks.single() as ChordProBlock.Section
}
