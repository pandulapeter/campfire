/*
 * This file is part of Campfire.
 * Copyright (c) Pandula Péter 2017-2026.
 * https://github.com/pandulapeter/campfire
 *
 * This Source Code Form is subject to the terms of the Mozilla Public License, v. 2.0.
 * If a copy of the MPL was not distributed with this file, You can obtain one at
 * https://mozilla.org/MPL/2.0/.
 */
package com.pandulapeter.campfire.chordpro.syntax

import com.pandulapeter.campfire.chordpro.ChordProParser
import com.pandulapeter.campfire.chordpro.backing.ChordProBacking
import com.pandulapeter.campfire.chordpro.grid.ChordProSungSections
import com.pandulapeter.campfire.chordpro.model.ChordProBlock
import com.pandulapeter.campfire.chordpro.model.SungOver
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PreReleaseNamesTest {

    private val oldGroove = "{x_campfire_style: name=\"Old\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}"

    @Test
    fun `a groove written with the pre-release name is read as a groove`() {
        assertEquals(listOf("Old"), ChordProBacking.stylesIn(oldGroove).map { it.name })
        assertTrue(ChordProBacking.mayDefineStyles(oldGroove))
        assertFalse(ChordProBacking.mayDefineStyles("{x_campfire_track: kick: x}"))
    }

    @Test
    fun `an unchanged groove of the pre-release name is kept byte for byte`() {
        val style = ChordProBacking.stylesIn(oldGroove).single()
        assertEquals(oldGroove, ChordProBacking.withStyle(oldGroove, style))
    }

    @Test
    fun `a rewritten line of the pre-release name takes the released one`() {
        val style = ChordProBacking.stylesIn(oldGroove).single()
        val written = ChordProBacking.withStyle(oldGroove, style.copy(beats = 3))
        assertEquals("{x_campfire_groove: name=\"Old\" time=\"3/4\"}\n{x_campfire_track: kick: x . x .}", written)
        assertEquals("{x_campfire_groove: name=\"New\" time=\"4/4\"}\n{x_campfire_track: kick: x . x .}", ChordProBacking.withStyleRenamed(oldGroove, "Old", "New"))
    }

    @Test
    fun `a section sung over a grid with the pre-release name is read and rewritten with the released one`() {
        val text = "{start_of_verse}\n{x_campfire_bars: name=\"Intro\" backing=\"folk\"}\n[D]Words\n{end_of_verse}"
        val section = ChordProParser.parse(text).blocks.filterIsInstance<ChordProBlock.Section>().single()
        assertEquals(SungOver("Intro", groove = "folk", ordinal = 0), section.sungOver)
        assertEquals(listOf("folk"), ChordProSungSections.groovesOf(text))
        assertEquals(
            "{start_of_verse}\n{x_campfire_over: name=\"Intro\" backing=\"rock\"}\n[D]Words\n{end_of_verse}",
            ChordProSungSections.withSungGroove(text, ordinal = 0, groove = "rock"),
        )
    }

    @Test
    fun `the pre-release names are never written`() {
        assertEquals("x_campfire_groove", ChordProVocabulary.preReleaseAliases.getValue("x_campfire_style"))
        assertEquals("x_campfire_over", ChordProVocabulary.preReleaseAliases.getValue("x_campfire_bars"))
        assertTrue(ChordProBacking.linesOf(ChordProBacking.stylesIn(oldGroove).single()).first().startsWith("{x_campfire_groove:"))
    }
}
